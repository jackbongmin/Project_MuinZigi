package com.mujinjigi.domain.suspicion.service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 2단계 · 10 (판정 로직)
 * 방문 하나의 진열대 비교 결과·대조된 결제·넣음 확률로 의심도와 등급을 계산하는 클래스
 * 예: 콜라 칸 사라짐(0.94) + 결제 없음 + 넣음 최대 0.7 → 0.7 + 0.21 = 0.91, 높음, 근거 {"P-COLA": 1}
 *     콜라 칸 사라짐 + 콜라 1개 결제 + 넣음 0.1 → 0.03, 정상
 * 결정 006(점수 합 + 3단계 등급), 결정 009(비교 불가 + 결제 없음 → 최소 낮음). 계산에 Spring·DB·Jev가 필요 없음
 */
public class SuspicionJudge {

    private final SuspicionSettings settings;

    public SuspicionJudge(SuspicionSettings settings) {
        this.settings = settings;
    }

    /**
     * @param slots           방문의 칸별 진열대 비교 결과
     * @param payments        PaymentMatcher로 고른, 이 방문 시간대의 결제
     * @param maxPuttingInBag 방문 안 프레임의 putting_in_bag 확률 최대값 (0~1)
     */
    public SuspicionResult judge(List<SlotEvidence> slots, List<PaymentItem> payments, double maxPuttingInBag) {
        // 1) 사라진 칸을 상품 코드별로 셈. 개수 실험 전이라 사라진 칸 하나를 1개로 봄
        Map<String, Long> missing = new LinkedHashMap<>();
        boolean shelfUnchecked = false;
        for (SlotEvidence slot : slots) {
            if (!slot.compared()) {
                shelfUnchecked = true;  // 비교 불가는 "사라짐 없음"이 아님. 따로 표시함 (결정 008)
                continue;
            }
            if (slot.missingProbability() >= settings.missingThreshold()) {
                missing.merge(slot.productCode(), 1L, Long::sum);
            }
        }

        // 2) 결제를 상품 코드별 개수로 합침
        Map<String, Long> paid = new HashMap<>();
        for (PaymentItem payment : payments) {
            paid.merge(payment.productCode(), payment.quantity(), Long::sum);
        }

        // 3) 사라진 개수가 결제 개수보다 많은 상품만 남김. 다른 상품의 결제는 덮어 주지 않음
        Map<String, Long> unpaid = new LinkedHashMap<>();
        missing.forEach((productCode, count) -> {
            long left = count - paid.getOrDefault(productCode, 0L);
            if (left > 0) {
                unpaid.put(productCode, left);
            }
        });

        // 4) 의심도 = 진열대 근거 + 행동 근거 (결정 006)
        double shelfScore = unpaid.isEmpty() ? 0 : settings.shelfWeight();
        double behaviorScore = maxPuttingInBag * settings.behaviorWeight();
        double score = shelfScore + behaviorScore;
        SuspicionGrade grade = gradeOf(score);

        // 5) 결정 009: 진열대를 확인 못 했는데 이 시간대에 결제도 없으면, 점수가 낮아도 낮음으로 남김
        //    P2처럼 가려진 실제 도난을 놓치지 않으려고 함. 결제가 있으면 행동 근거만으로 판정함 (결정 006)
        if (grade == SuspicionGrade.NONE && shelfUnchecked && payments.isEmpty()) {
            grade = SuspicionGrade.LOW;
        }
        return new SuspicionResult(score, grade, unpaid, shelfUnchecked);
    }

    // 기준값과 같으면 위 등급으로 봄 (0.7이면 높음)
    public SuspicionGrade gradeOf(double score) {
        if (score >= settings.highThreshold()) {
            return SuspicionGrade.HIGH;
        }
        if (score >= settings.mediumThreshold()) {
            return SuspicionGrade.MEDIUM;
        }
        if (score >= settings.lowThreshold()) {
            return SuspicionGrade.LOW;
        }
        return SuspicionGrade.NONE;
    }
}
