package com.mujinjigi.domain.suspicion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * 2단계 · 10 (판정 로직)
 * SuspicionJudge가 결정 006·009대로 의심도와 등급을 내는지 확인하는 테스트. Spring·DB·Jev 없이 바로 실행됨
 * 경계값: missing 0.49 / 0.5, 개수 같음 / 1개 차이, 등급 기준 바로 위·아래, 비교 불가 + 결제 있음 / 없음
 */
class SuspicionJudgeTest {

    // 시계 차이 0초, 허용 60초, 사라짐 0.5, 진열대 0.7, 행동 0.3, 높음 0.7, 중간 0.2, 낮음 0.1 (결정 006)
    private static final SuspicionSettings SETTINGS = new SuspicionSettings(0, 60, 0.5, 0.7, 0.3, 0.7, 0.2, 0.1);

    private final SuspicionJudge judge = new SuspicionJudge(SETTINGS);

    @Test
    void 사라졌는데_결제가_없으면_높음이다() {
        SuspicionResult result = judge.judge(List.of(compared("P-COLA", 0.94)), List.of(), 0.7);

        // 0.7 + 0.7 × 0.3 = 0.91
        assertThat(result.score()).isCloseTo(0.91, within(1e-9));
        assertThat(result.grade()).isEqualTo(SuspicionGrade.HIGH);
        assertThat(result.unpaidProducts()).containsExactly(Map.entry("P-COLA", 1L));
        assertThat(result.shelfUnchecked()).isFalse();
    }

    @Test
    void 사라진_상품이_결제됐으면_진열대_근거가_없다() {
        // N2처럼 들고 가서 결제함
        SuspicionResult result = judge.judge(List.of(compared("P-COLA", 0.86)), List.of(pay("P-COLA", 1)), 0.1);

        assertThat(result.score()).isCloseTo(0.03, within(1e-9));
        assertThat(result.grade()).isEqualTo(SuspicionGrade.NONE);
        assertThat(result.unpaidProducts()).isEmpty();
    }

    @Test
    void missing이_판정_기준과_같으면_사라진_것으로_본다() {
        assertThat(judge.judge(List.of(compared("P-COLA", 0.5)), List.of(), 0).grade())
                .isEqualTo(SuspicionGrade.HIGH);
        assertThat(judge.judge(List.of(compared("P-COLA", 0.49)), List.of(), 0).grade())
                .isEqualTo(SuspicionGrade.NONE);
    }

    @Test
    void 사라진_개수와_결제_개수가_같으면_정상이고_1개_차이면_높음이다() {
        // 콜라 칸 두 곳에서 사라짐 = 2개
        List<SlotEvidence> twoColas = List.of(compared("P-COLA", 0.9), compared("P-COLA", 0.8));

        assertThat(judge.judge(twoColas, List.of(pay("P-COLA", 2)), 0).grade()).isEqualTo(SuspicionGrade.NONE);

        SuspicionResult oneShort = judge.judge(twoColas, List.of(pay("P-COLA", 1)), 0);
        assertThat(oneShort.grade()).isEqualTo(SuspicionGrade.HIGH);
        assertThat(oneShort.unpaidProducts()).containsExactly(Map.entry("P-COLA", 1L));
    }

    @Test
    void 결제가_사라진_개수보다_많아도_남는_개수는_음수가_되지_않는다() {
        SuspicionResult result = judge.judge(List.of(compared("P-COLA", 0.9)), List.of(pay("P-COLA", 3)), 0);

        assertThat(result.unpaidProducts()).isEmpty();
    }

    @Test
    void 다른_상품의_결제는_사라진_상품을_덮지_않는다() {
        // 콜라가 사라졌는데 감자칩을 결제함
        SuspicionResult result = judge.judge(List.of(compared("P-COLA", 0.9)), List.of(pay("P-CHIPS", 1)), 0);

        assertThat(result.grade()).isEqualTo(SuspicionGrade.HIGH);
        assertThat(result.unpaidProducts()).containsOnlyKeys("P-COLA");
    }

    @Test
    void 사라진_것이_없으면_행동_근거만으로_중간이나_낮음이_된다() {
        List<SlotEvidence> nothingMissing = List.of(compared("P-COLA", 0.1));

        // 넣음 0.7 → 0.21 중간 / 0.4 → 0.12 낮음 / 0.2 → 0.06 정상
        assertThat(judge.judge(nothingMissing, List.of(), 0.7).grade()).isEqualTo(SuspicionGrade.MEDIUM);
        assertThat(judge.judge(nothingMissing, List.of(), 0.4).grade()).isEqualTo(SuspicionGrade.LOW);
        assertThat(judge.judge(nothingMissing, List.of(), 0.2).grade()).isEqualTo(SuspicionGrade.NONE);
    }

    @Test
    void 등급은_기준값과_같으면_위_등급이다() {
        assertThat(judge.gradeOf(0.7)).isEqualTo(SuspicionGrade.HIGH);
        assertThat(judge.gradeOf(0.6999)).isEqualTo(SuspicionGrade.MEDIUM);
        assertThat(judge.gradeOf(0.2)).isEqualTo(SuspicionGrade.MEDIUM);
        assertThat(judge.gradeOf(0.1999)).isEqualTo(SuspicionGrade.LOW);
        assertThat(judge.gradeOf(0.1)).isEqualTo(SuspicionGrade.LOW);
        assertThat(judge.gradeOf(0.0999)).isEqualTo(SuspicionGrade.NONE);
    }

    @Test
    void 비교_불가인데_결제가_없으면_낮음으로_올린다() {
        // P2처럼 가려진 도난. 넣음 확률도 낮아 점수는 0.03이지만 낮음으로 남김 (결정 009)
        SuspicionResult result = judge.judge(List.of(notCompared("P-COLA")), List.of(), 0.1);

        assertThat(result.score()).isCloseTo(0.03, within(1e-9));
        assertThat(result.grade()).isEqualTo(SuspicionGrade.LOW);
        assertThat(result.shelfUnchecked()).isTrue();
        assertThat(result.unpaidProducts()).isEmpty();
    }

    @Test
    void 비교_불가라도_결제가_있으면_행동_근거만으로_판정한다() {
        SuspicionResult result = judge.judge(List.of(notCompared("P-COLA")), List.of(pay("P-CHIPS", 1)), 0.1);

        assertThat(result.grade()).isEqualTo(SuspicionGrade.NONE);
        assertThat(result.shelfUnchecked()).isTrue();
    }

    @Test
    void 비교_불가라도_점수가_더_높으면_등급을_내리지_않는다() {
        // 넣음 0.7 → 0.21 중간. 결정 009는 "최소 낮음"이라 중간은 그대로
        assertThat(judge.judge(List.of(notCompared("P-COLA")), List.of(), 0.7).grade())
                .isEqualTo(SuspicionGrade.MEDIUM);
    }

    @Test
    void 비교한_칸이_모두_정상이고_결제가_없으면_정상이다() {
        // N1처럼 집었다가 다시 놓음. 비교 불가가 아니므로 결정 009가 적용되지 않음
        SuspicionResult result = judge.judge(List.of(compared("P-COLA", 0.1)), List.of(), 0);

        assertThat(result.grade()).isEqualTo(SuspicionGrade.NONE);
        assertThat(result.shelfUnchecked()).isFalse();
    }

    @Test
    void 기준값_순서가_틀리면_설정을_만들_수_없다() {
        // 낮음 0 / 중간 ≤ 낮음 / 높음 ≤ 중간 / 허용 범위 음수
        assertThatThrownBy(() -> new SuspicionSettings(0, 60, 0.5, 0.7, 0.3, 0.7, 0.2, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SuspicionSettings(0, 60, 0.5, 0.7, 0.3, 0.7, 0.1, 0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SuspicionSettings(0, 60, 0.5, 0.7, 0.3, 0.2, 0.2, 0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SuspicionSettings(0, -1, 0.5, 0.7, 0.3, 0.7, 0.2, 0.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static SlotEvidence compared(String productCode, double missing) {
        return new SlotEvidence(productCode, true, missing);
    }

    private static SlotEvidence notCompared(String productCode) {
        return new SlotEvidence(productCode, false, 0);
    }

    private static PaymentItem pay(String productCode, long quantity) {
        return new PaymentItem(LocalDateTime.of(2026, 11, 9, 14, 0, 15), productCode, quantity);
    }
}
