package com.mujinjigi.domain.analysis.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.mujinjigi.domain.analysis.dto.ShelfCheckResponse;
import com.mujinjigi.domain.analysis.entity.FrameJudgment;
import com.mujinjigi.domain.analysis.entity.JevCallLog;
import com.mujinjigi.domain.analysis.entity.ShelfCheck;
import com.mujinjigi.domain.analysis.entity.ShelfCheckStatus;
import com.mujinjigi.domain.analysis.entity.Visit;
import com.mujinjigi.domain.analysis.jev.FrameQuestions;
import com.mujinjigi.domain.analysis.jev.JevCallAttempt;
import com.mujinjigi.domain.analysis.jev.JevCallException;
import com.mujinjigi.domain.analysis.jev.JevClient;
import com.mujinjigi.domain.analysis.jev.JevResponse;
import com.mujinjigi.domain.analysis.jev.JevResult;
import com.mujinjigi.domain.analysis.jev.ShelfQuestions;
import com.mujinjigi.domain.analysis.repository.FrameJudgmentRepository;
import com.mujinjigi.domain.analysis.repository.JevCallLogRepository;
import com.mujinjigi.domain.analysis.repository.ShelfCheckRepository;
import com.mujinjigi.domain.analysis.repository.VisitRepository;
import com.mujinjigi.domain.video.entity.VideoFrame;
import com.mujinjigi.domain.video.repository.VideoRepository;
import com.mujinjigi.domain.video.service.FrameService;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 영상의 방문마다 직전·직후 빈 화면을 골라 칸별로 Jev에 "사라진 상품이 있나"를 묻고, 결과를 shelf_checks 테이블에 저장하는 클래스
 * 흐름: 방문·판단 읽기 → 방문마다 before·after 고르기 → 칸 자르기 → Jev 호출 → 이전 결과 지우고 새로 저장
 * 예: 방문 11~19초, before 10초, after 20초, 칸 1개 → Jev 1번 호출 → missing 0.94 한 줄
 */
@Service
public class ShelfCheckService {

    private final VideoRepository videoRepository;
    private final VisitRepository visitRepository;
    private final FrameJudgmentRepository frameJudgmentRepository;
    private final ShelfCheckRepository shelfCheckRepository;
    private final JevCallLogRepository jevCallLogRepository;
    private final FrameService frameService;
    private final JevClient jevClient;
    private final ShelfFramePicker framePicker;
    private final ShelfImageCropper imageCropper;
    private final ShelfProperties shelfProperties;
    private final TransactionTemplate transactionTemplate;

    public ShelfCheckService(VideoRepository videoRepository,
                             VisitRepository visitRepository,
                             FrameJudgmentRepository frameJudgmentRepository,
                             ShelfCheckRepository shelfCheckRepository,
                             JevCallLogRepository jevCallLogRepository,
                             FrameService frameService,
                             JevClient jevClient,
                             ShelfFramePicker framePicker,
                             ShelfImageCropper imageCropper,
                             ShelfProperties shelfProperties,
                             TransactionTemplate transactionTemplate) {
        this.videoRepository = videoRepository;
        this.visitRepository = visitRepository;
        this.frameJudgmentRepository = frameJudgmentRepository;
        this.shelfCheckRepository = shelfCheckRepository;
        this.jevCallLogRepository = jevCallLogRepository;
        this.frameService = frameService;
        this.jevClient = jevClient;
        this.framePicker = framePicker;
        this.imageCropper = imageCropper;
        this.shelfProperties = shelfProperties;
        this.transactionTemplate = transactionTemplate;
    }

    // 메서드 전체에 @Transactional을 붙이지 않음. Jev 호출(방문 × 칸 수만큼)을 하는 동안 DB 연결을 붙잡지 않으려고 (판단과 같은 이유)
    // 대신 "이전 결과 지우기 + 새 결과 저장"만 transactionTemplate으로 한 트랜잭션에 묶음
    // Jev가 중간에 실패하면 아무것도 지우지 않아서 이전 결과가 그대로 남음
    public List<ShelfCheckResponse> check(Long videoId) {
        findVideo(videoId);
        List<Visit> visits = visitRepository.findByVideoIdOrderByStartSecAsc(videoId);
        if (visits.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "방문을 먼저 나눠야 함: " + videoId);
        }

        // 판단 결과에서 (시각, person 확률)을 뽑고, 고른 시각으로 프레임을 다시 찾을 수 있게 시각 → 프레임 지도를 만듦
        List<FrameJudgment> judgments = frameJudgmentRepository.findAllWithFrame(videoId, FrameQuestions.VERSION);
        List<PersonFrame> personFrames = judgments.stream()
                .map(judgment -> new PersonFrame(
                        judgment.getFrame().getTimeSec(),
                        judgment.getAnswers().getOrDefault("person", 0.0)))
                .toList();
        Map<Double, VideoFrame> framesByTime = judgments.stream()
                .map(FrameJudgment::getFrame)
                .collect(Collectors.toMap(VideoFrame::getTimeSec, Function.identity()));

        List<ShelfCheck> checks = new ArrayList<>();
        for (Visit visit : visits) {
            checks.addAll(checkVisit(videoId, visit, personFrames, framesByTime));
        }

        transactionTemplate.executeWithoutResult(status -> {
            shelfCheckRepository.deleteByVisitVideoId(videoId);
            shelfCheckRepository.saveAll(checks);
        });
        return findAll(videoId);
    }

    public List<ShelfCheckResponse> findAll(Long videoId) {
        findVideo(videoId);
        return shelfCheckRepository.findAllWithFrames(videoId).stream()
                .map(ShelfCheckResponse::from)
                .toList();
    }

    // 방문 하나 → 칸 수만큼 결과
    private List<ShelfCheck> checkVisit(Long videoId, Visit visit, List<PersonFrame> personFrames,
                                        Map<Double, VideoFrame> framesByTime) {
        VideoFrame before = framePicker.pickBefore(personFrames, visit.getStartSec())
                .map(frame -> framesByTime.get(frame.timeSec()))
                .orElse(null);
        VideoFrame after = framePicker.pickAfter(personFrames, visit.getEndSec())
                .map(frame -> framesByTime.get(frame.timeSec()))
                .orElse(null);

        List<ShelfCheck> checks = new ArrayList<>();
        if (before == null || after == null) {
            // 사람이 가린 사진으로 비교하면 오탐이 나므로(0단계 N5) Jev를 부르지 않고 "비교 못 함"으로 남김
            ShelfCheckStatus status = before == null ? ShelfCheckStatus.NO_BEFORE_FRAME : ShelfCheckStatus.NO_AFTER_FRAME;
            for (ShelfSlot slot : shelfProperties.slots()) {
                checks.add(ShelfCheck.notCompared(visit, slot.name(), status, before, after));
            }
            return checks;
        }

        // 사진은 방문마다 한 번만 읽고, 칸마다 잘라서 씀
        byte[] beforeImage = readImage(videoId, before);
        byte[] afterImage = readImage(videoId, after);
        for (ShelfSlot slot : shelfProperties.slots()) {
            checks.add(compareSlot(visit, slot, before, after, beforeImage, afterImage));
        }
        return checks;
    }

    private ShelfCheck compareSlot(Visit visit, ShelfSlot slot, VideoFrame before, VideoFrame after,
                                   byte[] beforeImage, byte[] afterImage) {
        // 질문 문장에서 `before`, `after`라는 이름으로 두 사진을 가리킴. 순서를 지키려고 LinkedHashMap을 씀
        Map<String, byte[]> images = new LinkedHashMap<>();
        images.put("before", imageCropper.crop(beforeImage, slot));
        images.put("after", imageCropper.crop(afterImage, slot));

        JevResult result;
        try {
            result = jevClient.askYesNo(images, "jpg", ShelfQuestions.QUESTIONS);
        } catch (JevCallException e) {
            // 재시도까지 실패함. 시도 기록은 남기고 502를 돌려줌 (판단과 같은 방식)
            saveCallLogs(after, e.getRequestBody(), e.getAttempts());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    e.getMessage() + " (방문 " + visit.getStartSec() + "~" + visit.getEndSec() + "초, 칸 " + slot.name() + ")", e);
        }
        saveCallLogs(after, result.requestBody(), result.attempts());

        JevResponse response = result.response();
        Map<String, Double> answers = new LinkedHashMap<>();
        response.answers().forEach((name, answer) -> answers.put(name, answer.noul()));

        return ShelfCheck.compared(visit, slot.name(), before, after, ShelfQuestions.VERSION, response.model(),
                response.usage().inputTokens(), answers);
    }

    // 시도 기록은 프레임에 연결되는 구조라 after 프레임에 연결함 (요청 원문에 질문 문장이 있어서 판단 기록과 구분됨)
    private void saveCallLogs(VideoFrame frame, String requestBody, List<JevCallAttempt> attempts) {
        jevCallLogRepository.saveAll(attempts.stream()
                .map(attempt -> new JevCallLog(frame, requestBody, attempt))
                .toList());
    }

    private byte[] readImage(Long videoId, VideoFrame frame) {
        try {
            return Files.readAllBytes(frameService.imagePath(videoId, frame.getFileName()));
        } catch (IOException e) {
            throw new UncheckedIOException("프레임 이미지를 읽지 못함: " + frame.getFileName(), e);
        }
    }

    private void findVideo(Long videoId) {
        if (!videoRepository.existsById(videoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "영상이 없음: " + videoId);
        }
    }
}
