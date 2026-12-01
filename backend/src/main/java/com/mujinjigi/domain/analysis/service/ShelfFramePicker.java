package com.mujinjigi.domain.analysis.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 방문 하나의 직전·직후에서 사람이 안 보이는 프레임을 골라, 진열대 비교에 쓸 before·after 사진을 정하는 클래스
 * 예: 방문 11~19초, 10초 프레임 person 0.30 → before는 10초. 20초 이후 프레임이 없으면 after는 없음(비교 불가)
 * 사람이 진열대를 가린 사진으로 비교하면 가려진 상품을 "사라짐"으로 봄 (0단계 N5 오탐). 계산에 Spring·DB가 필요 없음
 */
@Component
public class ShelfFramePicker {

    private final double personThreshold;
    private final double maxDistanceSeconds;

    public ShelfFramePicker(@Value("${app.visit.person-threshold}") double personThreshold,
                            @Value("${app.shelf.max-distance-seconds}") double maxDistanceSeconds) {
        this.personThreshold = personThreshold;
        this.maxDistanceSeconds = maxDistanceSeconds;
    }

    /**
     * 방문 시작 전 프레임 중, 사람이 안 보이고 시작 시각에 가장 가까운 것
     *
     * @param frames       판단을 마친 프레임 (시간 순서)
     * @param visitStartSec 방문 시작 시각(초)
     * @return 없거나 시작 시각과 maxDistanceSeconds보다 멀면 빈 값
     */
    public Optional<PersonFrame> pickBefore(List<PersonFrame> frames, double visitStartSec) {
        PersonFrame picked = null;
        for (PersonFrame frame : frames) {
            if (frame.timeSec() >= visitStartSec) {
                break;  // 시간 순서라 여기부터는 모두 방문 안이나 뒤임
            }
            if (isEmpty(frame) && visitStartSec - frame.timeSec() <= maxDistanceSeconds) {
                picked = frame;     // 뒤로 갈수록 시작 시각에 가까우므로 계속 덮어씀
            }
        }
        return Optional.ofNullable(picked);
    }

    /**
     * 방문이 끝난 뒤 프레임 중, 사람이 안 보이고 끝 시각에 가장 가까운 것
     *
     * @param frames     판단을 마친 프레임 (시간 순서)
     * @param visitEndSec 방문 끝 시각(초)
     * @return 없거나 끝 시각과 maxDistanceSeconds보다 멀면 빈 값
     */
    public Optional<PersonFrame> pickAfter(List<PersonFrame> frames, double visitEndSec) {
        for (PersonFrame frame : frames) {
            if (frame.timeSec() <= visitEndSec) {
                continue;   // 방문 안이나 앞의 프레임
            }
            if (frame.timeSec() - visitEndSec > maxDistanceSeconds) {
                break;      // 여기부터는 모두 너무 멂
            }
            if (isEmpty(frame)) {
                return Optional.of(frame);  // 끝 시각에 가장 가까운 첫 빈 프레임
            }
        }
        return Optional.empty();
    }

    // 방문 나누기와 같은 판정 기준을 씀. 기준 미만이면 사람이 안 보이는 것으로 봄
    private boolean isEmpty(PersonFrame frame) {
        return frame.personProbability() < personThreshold;
    }
}
