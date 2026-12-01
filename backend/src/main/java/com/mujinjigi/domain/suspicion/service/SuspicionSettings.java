package com.mujinjigi.domain.suspicion.service;

/**
 * 2단계 · 10 (판정 로직)
 * 판정에 쓰는 기준값을 한데 모은 클래스. 시각 맞추기·대조 허용 범위·사라짐 기준·가중치·등급 기준이 들어 있음
 * 예: (0, 60, 0.5, 0.7, 0.3, 0.7, 0.2, 0.1) → 시계 차이 0초, 방문 앞뒤 60초 안의 결제를 찾음, missing 0.5 이상이면 사라짐,
 *     진열대 근거 0.7 + 행동 근거 최대 0.3, 높음 0.7 · 중간 0.2 · 낮음 0.1 이상 (결정 006)
 * 값은 3단계 정확도 측정에서 바꿔 가며 잼. 의심 장면 저장(다음 항목)에서 application.properties와 연결함
 *
 * @param clockOffsetSeconds      키오스크 시계가 CCTV 시계보다 몇 초 빠른가 (느리면 음수)
 * @param paymentToleranceSeconds 방문 시작 전·끝난 뒤 몇 초까지의 결제를 그 방문의 결제로 볼지
 * @param missingThreshold        진열대 비교 missing 확률이 이 값 이상이면 "사라짐" (판정 기준)
 * @param shelfWeight             진열대 근거 점수: 결제보다 많이 사라졌을 때 더함
 * @param behaviorWeight          행동 근거 최대 점수: 넣음 확률 최대값에 곱함
 * @param highThreshold           의심도가 이 값 이상이면 높음
 * @param mediumThreshold         이 값 이상이면 중간
 * @param lowThreshold            이 값 이상이면 낮음. 미만이면 의심 장면이 아님
 */
public record SuspicionSettings(double clockOffsetSeconds, double paymentToleranceSeconds,
                                double missingThreshold, double shelfWeight, double behaviorWeight,
                                double highThreshold, double mediumThreshold, double lowThreshold) {

    // 기준값을 잘못 넣으면 등급이 뒤섞이므로 만들 때 바로 막음
    public SuspicionSettings {
        if (paymentToleranceSeconds < 0) {
            throw new IllegalArgumentException("대조 허용 범위는 0초 이상이어야 함");
        }
        if (lowThreshold <= 0 || mediumThreshold <= lowThreshold || highThreshold <= mediumThreshold) {
            throw new IllegalArgumentException("등급 기준은 0 < 낮음 < 중간 < 높음 순서여야 함");
        }
    }
}
