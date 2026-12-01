package com.mujinjigi.domain.suspicion.service;

import java.time.LocalDateTime;

/**
 * 2단계 · 10 (판정 로직)
 * 판정에 넣는 결제 한 줄. 결제 기록(PaymentRecord)에서 대조에 필요한 칸만 뽑은 것
 * 예: (2026-11-09 14:05:02, "P-COLA", 1) → 키오스크 시계로 14:05:02에 콜라 1개 결제
 *
 * @param paidAt      키오스크 시계 기준 결제 시각
 * @param productCode 상품 코드 (진열대 칸의 상품 코드와 맞춰 봄)
 * @param quantity    결제한 개수
 */
public record PaymentItem(LocalDateTime paidAt, String productCode, long quantity) {
}
