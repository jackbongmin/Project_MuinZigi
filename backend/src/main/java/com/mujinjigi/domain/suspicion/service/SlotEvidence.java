package com.mujinjigi.domain.suspicion.service;

/**
 * 2단계 · 10 (판정 로직)
 * 판정에 넣는 진열대 칸 하나의 비교 결과 (가이드 09의 진열대 비교 한 줄에서 필요한 칸만 뽑은 것)
 * 예: ("P-COLA", true, 0.94) → 콜라 칸을 비교했고 사라졌을 확률 0.94
 *     ("P-COLA", false, 0.0) → 콜라 칸은 빈 프레임이 없어 비교하지 못함 (비교 불가, 결정 008)
 *
 * @param productCode        이 칸에 놓인 상품 코드
 * @param compared           진열대 비교를 했는지. false면 비교 불가
 * @param missingProbability Jev가 답한 missing 확률 (비교 불가면 쓰지 않음)
 */
public record SlotEvidence(String productCode, boolean compared, double missingProbability) {
}
