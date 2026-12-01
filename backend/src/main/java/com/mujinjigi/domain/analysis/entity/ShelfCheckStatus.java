package com.mujinjigi.domain.analysis.entity;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 전후 비교를 실제로 했는지, 못 했다면 왜 못 했는지를 나타내는 값
 * 예: 영상이 방문 중에 끝나서 방문 뒤 빈 화면이 없음 → NO_AFTER_FRAME (Jev를 부르지 않음)
 */
public enum ShelfCheckStatus {

    COMPARED,           // before·after를 Jev로 비교함
    NO_BEFORE_FRAME,    // 방문 전에 사람이 안 보이는 프레임이 없음 (앞 손님과 붙어 있음, 영상이 방문으로 시작함)
    NO_AFTER_FRAME      // 방문 뒤에 사람이 안 보이는 프레임이 없음 (뒤 손님과 붙어 있음, 영상이 방문으로 끝남)
}
