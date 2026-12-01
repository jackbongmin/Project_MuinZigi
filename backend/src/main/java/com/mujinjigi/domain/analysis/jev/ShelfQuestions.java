package com.mujinjigi.domain.analysis.jev;

import java.util.Map;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 칸의 before·after 사진 두 장을 Jev에 보낼 때 같이 보내는 질문을 모아 둔 클래스
 * 예: "missing" → before와 비교해 after에서 사라진 상품이 있나
 * 개수는 묻지 않음. 개수 세기는 Jev가 약해서 "사라졌나"만 묻고 개수 비교는 Java에서 함 (결정 001)
 * 질문 문구를 바꾸면 VERSION(지금 s1)도 올림. 프레임 질문 세트(v2)와 구분하려고 s를 붙임
 */
public final class ShelfQuestions {

    public static final String VERSION = "s1";

    // 0단계 실험(JevShelfLiveTest)에서 쓴 문장 그대로. P2·P3 사라짐 0.93~0.97, 사람이 가리지 않은 사라짐 없음 장면 0.08~0.26
    // Map.of로 만든 Map은 처음부터 읽기전용임
    public static final Map<String, String> QUESTIONS = Map.of(
            "missing", "Compared with the shelf in image `before`, is any product missing from the shelf in image `after`?");

    private ShelfQuestions() {
    }
}
