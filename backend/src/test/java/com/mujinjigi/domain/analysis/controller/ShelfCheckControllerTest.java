package com.mujinjigi.domain.analysis.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.mujinjigi.domain.analysis.jev.FrameQuestions;
import com.mujinjigi.domain.analysis.jev.JevCallAttempt;
import com.mujinjigi.domain.analysis.jev.JevCallException;
import com.mujinjigi.domain.analysis.jev.JevClient;
import com.mujinjigi.domain.analysis.jev.JevResponse;
import com.mujinjigi.domain.analysis.jev.JevResult;
import com.mujinjigi.domain.analysis.jev.ShelfQuestions;
import com.mujinjigi.domain.analysis.repository.JevCallLogRepository;
import com.mujinjigi.domain.video.TestVideos;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 비교 API를 실제 순서(업로드 → 추출 → 가짜 Jev 판단 → 방문 나누기 → 진열대 비교)대로 불러 보는 테스트
 * 테스트 영상은 프레임 5장(1~5초). 판단 결과를 바꿔 가며 "비교함"과 "비교 못 함"을 모두 확인함
 * before·after를 고르는 규칙 자체는 ShelfFramePickerTest에서 확인함
 */
@SpringBootTest(properties = {
        "app.storage.video-dir=build/test-uploads",
        "app.storage.frame-dir=build/test-frames"})
@AutoConfigureMockMvc
@Transactional
class ShelfCheckControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JevCallLogRepository jevCallLogRepository;

    @MockitoBean
    JevClient jevClient;

    @TempDir
    Path tempDir;

    @Test
    void 방문_전후_빈_프레임으로_비교해_저장하고_돌려준다() throws Exception {
        // 1초 빈 화면 → 2~4초 사람 → 5초 빈 화면 → 방문 2~4초, before 1초, after 5초
        long videoId = prepareVisits(0.1, 0.9, 0.9, 0.9, 0.1);
        when(jevClient.askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS)))
                .thenReturn(result(Map.of("missing", 0.94), 1398));

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].visitStartSec").value(2.0))
                .andExpect(jsonPath("$[0].visitEndSec").value(4.0))
                .andExpect(jsonPath("$[0].slotName").value("whole"))
                .andExpect(jsonPath("$[0].status").value("COMPARED"))
                .andExpect(jsonPath("$[0].beforeSec").value(1.0))
                .andExpect(jsonPath("$[0].afterSec").value(5.0))
                .andExpect(jsonPath("$[0].answers.missing").value(0.94));
        // 방문 1개 × 칸 1개 → Jev 1번
        verify(jevClient, times(1)).askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS));

        mockMvc.perform(get("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        // 판단 5번 + 진열대 비교 1번의 시도 기록
        assertThat(jevCallLogRepository.countByFrameVideoId(videoId)).isEqualTo(6);
    }

    @Test
    void 방문_전_빈_프레임이_없으면_비교하지_않고_Jev도_부르지_않는다() throws Exception {
        // 처음부터 사람이 보임 → 방문 1~4초, before 없음
        long videoId = prepareVisits(0.9, 0.9, 0.9, 0.9, 0.1);

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].status").value("NO_BEFORE_FRAME"))
                .andExpect(jsonPath("$[0].beforeSec").doesNotExist())
                .andExpect(jsonPath("$[0].afterSec").value(5.0))
                .andExpect(jsonPath("$[0].answers").doesNotExist());
        verify(jevClient, never()).askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS));
    }

    @Test
    void 방문_뒤_빈_프레임이_없으면_NO_AFTER_FRAME으로_남긴다() throws Exception {
        // P1처럼 영상이 방문 중에 끝남 → 방문 2~5초, after 없음
        long videoId = prepareVisits(0.1, 0.9, 0.9, 0.9, 0.9);

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].status").value("NO_AFTER_FRAME"))
                .andExpect(jsonPath("$[0].beforeSec").value(1.0))
                .andExpect(jsonPath("$[0].afterSec").doesNotExist());
    }

    @Test
    void 다시_비교하면_이전_결과를_지우고_새로_저장한다() throws Exception {
        long videoId = prepareVisits(0.1, 0.9, 0.9, 0.9, 0.1);
        when(jevClient.askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS)))
                .thenReturn(result(Map.of("missing", 0.94), 1398));
        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId)).andExpect(status().isCreated());

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 방문을_다시_나누면_비교_결과도_같이_지워진다() throws Exception {
        long videoId = prepareVisits(0.1, 0.9, 0.9, 0.9, 0.1);
        when(jevClient.askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS)))
                .thenReturn(result(Map.of("missing", 0.94), 1398));
        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId)).andExpect(status().isCreated());

        // 방문이 지워지면 DB가 그 방문의 비교 결과도 지움 (on delete cascade). 오류 없이 다시 나눠져야 함
        mockMvc.perform(post("/api/videos/{id}/visits", videoId)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void Jev가_재시도까지_실패하면_502를_돌려주고_시도_기록을_남긴다() throws Exception {
        long videoId = prepareVisits(0.1, 0.9, 0.9, 0.9, 0.1);
        List<JevCallAttempt> failed = List.of(
                new JevCallAttempt(1, LocalDateTime.now(), 529, "overloaded", null, 100),
                new JevCallAttempt(2, LocalDateTime.now(), 529, "overloaded", null, 100),
                new JevCallAttempt(3, LocalDateTime.now(), 529, "overloaded", null, 100));
        when(jevClient.askYesNo(anyMap(), eq("jpg"), eq(ShelfQuestions.QUESTIONS)))
                .thenThrow(new JevCallException("Jev 호출 실패: 상태 코드 529, 3번 시도", "{}", failed, null));

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isBadGateway());

        // 판단 5번 + 실패한 비교 시도 3번
        assertThat(jevCallLogRepository.countByFrameVideoId(videoId)).isEqualTo(8);
        mockMvc.perform(get("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 방문을_나누지_않은_영상은_409를_돌려준다() throws Exception {
        long videoId = upload();

        mockMvc.perform(post("/api/videos/{id}/shelf-checks", videoId))
                .andExpect(status().isConflict());
    }

    @Test
    void 없는_영상은_404를_돌려준다() throws Exception {
        mockMvc.perform(post("/api/videos/{id}/shelf-checks", 999_999))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/videos/{id}/shelf-checks", 999_999))
                .andExpect(status().isNotFound());
    }

    // 프레임 1~5초의 person 확률을 차례로 정해 판단한 뒤 방문까지 나누고 영상 id를 돌려줌
    // 판단은 프레임 시각 순서로 Jev를 부르므로, thenReturn에 넣은 순서대로 1초, 2초, ... 의 답이 됨
    private long prepareVisits(double... personByFrame) throws Exception {
        JevResult first = result(Map.of("person", personByFrame[0]), 2803);
        JevResult[] rest = new JevResult[personByFrame.length - 1];
        for (int i = 1; i < personByFrame.length; i++) {
            rest[i - 1] = result(Map.of("person", personByFrame[i]), 2803);
        }
        when(jevClient.askYesNo(any(byte[].class), eq("jpg"), eq(FrameQuestions.QUESTIONS)))
                .thenReturn(first, rest);

        long videoId = upload();
        mockMvc.perform(post("/api/videos/{id}/frames", videoId)).andExpect(status().isCreated());
        mockMvc.perform(post("/api/videos/{id}/judgments", videoId)).andExpect(status().isCreated());
        mockMvc.perform(post("/api/videos/{id}/visits", videoId)).andExpect(status().isCreated());
        return videoId;
    }

    // 한 번에 성공한 가짜 Jev 결과
    private JevResult result(Map<String, Double> probabilities, int inputTokens) {
        Map<String, JevResponse.Answer> answers = new LinkedHashMap<>();
        probabilities.forEach((name, probability) -> answers.put(name, new JevResponse.Answer("noul", probability)));
        JevResponse response = new JevResponse("jev-1.14.0", answers, new JevResponse.Usage(inputTokens, 0));
        return new JevResult(response, "{}",
                List.of(new JevCallAttempt(1, LocalDateTime.now(), 200, "{}", null, 300)));
    }

    private long upload() throws Exception {
        Path video = TestVideos.blackThenWhite(tempDir);
        MockMultipartFile file = new MockMultipartFile("file", "test.mp4", "video/mp4", Files.readAllBytes(video));

        String body = mockMvc.perform(multipart("/api/videos").file(file))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        return id.longValue();
    }
}
