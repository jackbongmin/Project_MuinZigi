package com.mujinjigi.domain.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * ShelfFramePicker가 방문 직전·직후의 빈 프레임을 제대로 고르는지 확인하는 테스트. Spring·DB 없이 바로 실행됨
 * 기준값 바로 위·아래(확률 0.49 / 0.5, 거리 10초 / 11초)에서 결과가 맞는지 봄
 */
class ShelfFramePickerTest {

    // 판정 기준 0.5, 최대 거리 10초 (application.properties와 같은 값)
    private final ShelfFramePicker picker = new ShelfFramePicker(0.5, 10);

    // 방문 11~19초인 영상. 9·10초는 빈 화면, 11~19초는 사람, 20·21초는 빈 화면
    private final List<PersonFrame> frames = List.of(
            new PersonFrame(9, 0.08),
            new PersonFrame(10, 0.30),
            new PersonFrame(11, 0.98),
            new PersonFrame(15, 0.99),
            new PersonFrame(19, 0.97),
            new PersonFrame(20, 0.10),
            new PersonFrame(21, 0.05));

    @Test
    void before는_시작_전_빈_프레임_중_가장_가까운_것이다() {
        assertThat(picker.pickBefore(frames, 11)).contains(new PersonFrame(10, 0.30));
    }

    @Test
    void after는_끝난_뒤_빈_프레임_중_가장_가까운_것이다() {
        assertThat(picker.pickAfter(frames, 19)).contains(new PersonFrame(20, 0.10));
    }

    @Test
    void 사람이_보이는_프레임은_건너뛴다() {
        // 10초는 0.5(판정 기준과 같음) → 사람으로 봄 → 9초를 고름 (0.49면 빈 프레임)
        List<PersonFrame> before = List.of(
                new PersonFrame(8, 0.49),
                new PersonFrame(9, 0.6),
                new PersonFrame(10, 0.5),
                new PersonFrame(11, 0.9));

        assertThat(picker.pickBefore(before, 11)).contains(new PersonFrame(8, 0.49));

        // 방문이 19초에 끝났지만 20초에 아직 몸 일부가 보임(0.6) → 21초를 고름
        List<PersonFrame> after = List.of(
                new PersonFrame(19, 0.9),
                new PersonFrame(20, 0.6),
                new PersonFrame(21, 0.2));

        assertThat(picker.pickAfter(after, 19)).contains(new PersonFrame(21, 0.2));
    }

    @Test
    void 방문_안의_빈_프레임은_고르지_않는다() {
        // 15초는 방문 중 잠깐 안 보인 프레임. before·after 어디에도 쓰면 안 됨
        List<PersonFrame> inside = List.of(
                new PersonFrame(11, 0.9),
                new PersonFrame(15, 0.1),
                new PersonFrame(19, 0.9));

        assertThat(picker.pickBefore(inside, 11)).isEmpty();
        assertThat(picker.pickAfter(inside, 19)).isEmpty();
    }

    @Test
    void 거리가_10초면_고르고_11초면_고르지_않는다() {
        List<PersonFrame> far = List.of(
                new PersonFrame(0, 0.1),
                new PersonFrame(20, 0.9),
                new PersonFrame(31, 0.1));

        // before: 20 - 10 = 10초 → 고름 / after: 31 - 20 = 11초 → 너무 멂
        assertThat(picker.pickBefore(List.of(new PersonFrame(10, 0.1)), 20)).isPresent();
        assertThat(picker.pickBefore(far, 20)).isEmpty();
        assertThat(picker.pickAfter(far, 20)).isEmpty();
    }

    @Test
    void 영상이_방문으로_끝나면_after가_없다() {
        // P1처럼 마지막 프레임(19초)까지 사람이 보임
        List<PersonFrame> endsWithVisit = List.of(
                new PersonFrame(10, 0.3),
                new PersonFrame(19, 0.97));

        assertThat(picker.pickAfter(endsWithVisit, 19)).isEmpty();
    }
}
