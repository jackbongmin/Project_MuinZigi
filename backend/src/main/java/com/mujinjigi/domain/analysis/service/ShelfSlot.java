package com.mujinjigi.domain.analysis.service;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 사진에서 잘라낼 칸 하나의 이름과 위치. 위치는 프레임 크기에 대한 비율(0~1)로 적음
 * 예: ("top", 0.1, 0.3, 0.5, 0.2) → 1280x720 프레임이면 x 128px, y 216px부터 가로 640px, 세로 144px
 * 비율로 적어서 프레임 해상도가 바뀌어도 설정을 고치지 않아도 됨
 *
 * @param name   칸 이름 (결과에 그대로 남음)
 * @param x      왼쪽 위 모서리의 가로 위치
 * @param y      왼쪽 위 모서리의 세로 위치
 * @param width  가로 크기
 * @param height 세로 크기
 */
public record ShelfSlot(String name, double x, double y, double width, double height) {

    // 설정 파일에 잘못 적은 칸은 서버가 뜰 때 바로 알 수 있게 막음
    public ShelfSlot {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("칸 이름이 비어 있음");
        }
        if (x < 0 || y < 0 || width <= 0 || height <= 0 || x + width > 1 || y + height > 1) {
            throw new IllegalArgumentException("칸 위치는 0~1 비율이고 사진 밖으로 나가면 안 됨: " + name);
        }
    }

    // 화면 전체를 칸 하나로 쓰는 경우. 자르지 않고 원본을 그대로 보냄
    public boolean isWholeImage() {
        return x == 0 && y == 0 && width == 1 && height == 1;
    }
}
