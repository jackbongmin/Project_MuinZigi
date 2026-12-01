package com.mujinjigi.domain.suspicion.service;

import java.util.Map;

/**
 * 2단계 · 10 (판정 로직)
 * 방문 하나를 판정한 결과: 의심도, 등급, 판정 근거
 * 예: (0.91, HIGH, {"P-COLA": 1}, false) → 콜라 1개가 결제보다 많이 사라짐, 진열대는 모두 비교함
 *     (0.05, LOW, {}, true) → 진열대를 확인 못 했고 결제도 없어서 낮음으로 올림 (결정 009)
 *
 * @param score          의심도 = 진열대 근거 + 행동 근거 (0~1). 결정 009로 등급만 올려도 점수는 그대로 둠
 * @param grade          의심 등급
 * @param unpaidProducts 결제보다 많이 사라진 상품 코드 → 남는 개수. 없으면 빈 Map
 * @param shelfUnchecked 비교 불가인 칸이 하나라도 있었는지. 화면에 "진열대 확인 못 함"으로 보여 줌
 */
public record SuspicionResult(double score, SuspicionGrade grade, Map<String, Long> unpaidProducts,
                              boolean shelfUnchecked) {
}
