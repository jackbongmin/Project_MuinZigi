package com.mujinjigi.domain.suspicion.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * 2단계 · 10 (판정 로직)
 * PaymentMatcher가 시계 차이를 반영해 방문 앞뒤 허용 범위 안의 결제만 고르는지 확인하는 테스트. Spring·DB 없이 바로 실행됨
 * 경계값: 허용 범위 끝과 같은 시각(포함), 1초 넘음(제외)
 */
class PaymentMatcherTest {

    private static final LocalDateTime RECORDING_START = LocalDateTime.of(2026, 11, 9, 14, 0, 0);

    // 시계 차이 0초, 허용 60초
    private final PaymentMatcher matcher = new PaymentMatcher(settings(0));

    @Test
    void 방문_안의_결제를_고른다() {
        // 방문 11~19초 → 14:00:11 ~ 14:00:19
        PaymentItem inside = pay(14, 0, 15);

        assertThat(matcher.match(RECORDING_START, 11, 19, List.of(inside))).containsExactly(inside);
    }

    @Test
    void 허용_범위_끝과_같은_시각은_고르고_1초_넘으면_뺀다() {
        // 고르는 범위: 14:00:11 - 60초 = 13:59:11 ~ 14:00:19 + 60초 = 14:01:19
        PaymentItem startEdge = pay(13, 59, 11);
        PaymentItem beforeStart = pay(13, 59, 10);
        PaymentItem endEdge = pay(14, 1, 19);
        PaymentItem afterEnd = pay(14, 1, 20);

        assertThat(matcher.match(RECORDING_START, 11, 19, List.of(beforeStart, startEdge, endEdge, afterEnd)))
                .containsExactly(startEdge, endEdge);
    }

    @Test
    void 키오스크_시계가_빠르면_그만큼_늦은_결제를_고른다() {
        // 키오스크가 5분 빠름 → 방문 11~19초는 키오스크 시계로 14:05:11 ~ 14:05:19
        PaymentMatcher fastKiosk = new PaymentMatcher(settings(300));
        PaymentItem kioskTime = pay(14, 5, 15);
        PaymentItem cctvTime = pay(14, 0, 15);

        assertThat(fastKiosk.match(RECORDING_START, 11, 19, List.of(kioskTime, cctvTime)))
                .containsExactly(kioskTime);
    }

    @Test
    void 소수_초도_밀리초로_바꾼다() {
        // 11.5초 + 시계 차이 3초 → 14:00:14.5
        assertThat(new PaymentMatcher(settings(3)).toKioskTime(RECORDING_START, 11.5))
                .isEqualTo(LocalDateTime.of(2026, 11, 9, 14, 0, 14, 500_000_000));
    }

    private static SuspicionSettings settings(double clockOffsetSeconds) {
        return new SuspicionSettings(clockOffsetSeconds, 60, 0.5, 0.7, 0.3, 0.7, 0.2, 0.1);
    }

    private static PaymentItem pay(int hour, int minute, int second) {
        return new PaymentItem(LocalDateTime.of(2026, 11, 9, hour, minute, second), "P-COLA", 1);
    }
}
