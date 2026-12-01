package com.mujinjigi.domain.suspicion.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 2단계 · 10 (판정 로직)
 * 방문 시각(영상 안의 초)을 키오스크 시계로 바꾸고, 그 앞뒤 허용 범위 안에 있는 결제만 골라 주는 클래스 (시각 맞추기 + 대조)
 * 예: 녹화 시작 14:00:00, 방문 11~19초, 시계 차이 +3초, 허용 60초 → 14:00:14 - 60초 ~ 14:00:22 + 60초 사이 결제
 * CCTV와 키오스크 시계는 실제로 몇 초~몇 분씩 어긋나서, 차이와 허용 범위를 설정으로 둠. 계산에 Spring·DB가 필요 없음
 */
public class PaymentMatcher {

    private final SuspicionSettings settings;

    public PaymentMatcher(SuspicionSettings settings) {
        this.settings = settings;
    }

    /**
     * @param recordingStart 녹화가 시작된 시각 (CCTV 시계)
     * @param visitStartSec  방문 시작 (영상 안의 초)
     * @param visitEndSec    방문 끝 (영상 안의 초)
     * @param payments       결제 목록 (키오스크 시계)
     * @return 허용 범위 안의 결제. 범위 끝과 같은 시각도 포함함
     */
    public List<PaymentItem> match(LocalDateTime recordingStart, double visitStartSec, double visitEndSec,
                                   List<PaymentItem> payments) {
        Duration tolerance = seconds(settings.paymentToleranceSeconds());
        LocalDateTime from = toKioskTime(recordingStart, visitStartSec).minus(tolerance);
        LocalDateTime to = toKioskTime(recordingStart, visitEndSec).plus(tolerance);

        return payments.stream()
                .filter(payment -> !payment.paidAt().isBefore(from) && !payment.paidAt().isAfter(to))
                .toList();
    }

    /**
     * 영상 안의 시각 → 키오스크 시계 시각
     * 예: 녹화 시작 14:00:00, 11.5초, 시계 차이 +3초 → 14:00:14.5
     */
    public LocalDateTime toKioskTime(LocalDateTime recordingStart, double videoSec) {
        return recordingStart.plus(seconds(videoSec + settings.clockOffsetSeconds()));
    }

    // Duration은 소수 초를 바로 받지 못해서 밀리초로 바꿈 (11.5초 → 11,500ms)
    private static Duration seconds(double seconds) {
        return Duration.ofMillis(Math.round(seconds * 1000));
    }
}
