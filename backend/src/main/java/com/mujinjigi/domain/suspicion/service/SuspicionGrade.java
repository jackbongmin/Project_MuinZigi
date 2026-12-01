package com.mujinjigi.domain.suspicion.service;

/**
 * 2단계 · 10 (판정 로직)
 * 방문 하나의 의심 등급 (결정 006)
 * 예: 의심도 0.91 → HIGH, 0.25 → MEDIUM, 0.12 → LOW, 0.05 → NONE (의심 장면으로 저장하지 않음)
 */
public enum SuspicionGrade {

    HIGH,       // 높음: 결제보다 많이 사라짐
    MEDIUM,     // 중간: 진열대 근거 없이 넣는 동작이 강하게 보임
    LOW,        // 낮음: 넣는 동작이 약하게 보임, 또는 진열대를 확인 못 했는데 결제도 없음 (결정 009)
    NONE        // 정상 방문
}
