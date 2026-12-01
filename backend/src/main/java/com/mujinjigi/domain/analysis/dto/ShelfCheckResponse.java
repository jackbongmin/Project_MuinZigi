package com.mujinjigi.domain.analysis.dto;

import java.util.Map;

import com.mujinjigi.domain.analysis.entity.ShelfCheck;
import com.mujinjigi.domain.analysis.entity.ShelfCheckStatus;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 비교 API가 돌려주는 JSON 한 칸의 모양
 * 예: {"visitId": 4, "visitStartSec": 11.0, "visitEndSec": 19.0, "slotName": "whole", "status": "COMPARED",
 *      "beforeSec": 10.0, "afterSec": 20.0, "answers": {"missing": 0.94}}
 * 비교하지 못했으면 status가 NO_BEFORE_FRAME·NO_AFTER_FRAME이고, 못 찾은 프레임 시각과 answers는 null임
 */
public record ShelfCheckResponse(Long id, Long visitId, double visitStartSec, double visitEndSec, String slotName,
                                 ShelfCheckStatus status, Double beforeSec, Double afterSec,
                                 Map<String, Double> answers) {

    public static ShelfCheckResponse from(ShelfCheck check) {
        return new ShelfCheckResponse(
                check.getId(),
                check.getVisit().getId(),
                check.getVisit().getStartSec(),
                check.getVisit().getEndSec(),
                check.getSlotName(),
                check.getStatus(),
                check.getBeforeFrame() == null ? null : check.getBeforeFrame().getTimeSec(),
                check.getAfterFrame() == null ? null : check.getAfterFrame().getTimeSec(),
                check.getAnswers());
    }
}
