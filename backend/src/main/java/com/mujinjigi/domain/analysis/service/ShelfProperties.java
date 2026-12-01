package com.mujinjigi.domain.analysis.service;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * application.properties의 app.shelf.slots[0].name 같은 줄들을 칸 목록으로 읽어 오는 클래스
 * 예: slots[0] = (whole, 0, 0, 1, 1) → 화면 전체를 칸 하나로 비교함
 * 칸 좌표 설정 화면은 3단계에서 만듦. 그 전까지는 설정 파일로 대신함
 *
 * @param slots 비교할 칸 목록. 하나 이상 있어야 함
 */
@ConfigurationProperties("app.shelf")
public record ShelfProperties(List<ShelfSlot> slots) {

    public ShelfProperties {
        if (slots == null || slots.isEmpty()) {
            throw new IllegalArgumentException("app.shelf.slots에 칸을 하나 이상 적어야 함");
        }
    }
}
