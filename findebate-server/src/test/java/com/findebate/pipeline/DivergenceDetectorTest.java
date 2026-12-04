package com.findebate.pipeline;

import com.findebate.model.vo.PerspectiveVO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分歧判定测试。
 */
class DivergenceDetectorTest {

    private final DivergenceDetector detector = new DivergenceDetector();

    /**
     * 验证方向相反触发辩论，焦点包含双方主张。
     */
    @Test
    void shouldTriggerWhenDirectionOpposite() {
        DebateFocus focus = detector.detect(List.of(
                view("商业模式", "4.5", "护城河三年内难以替代"),
                view("估值财务", "2.0", "18.6 倍市盈率已透支增长"),
                view("逆向风险", "4.0", "未发现明显脆弱点"),
                view("长期确定性", "4.2", "十年需求确定")));

        assertTrue(focus.triggered());
        assertEquals("OPPOSITE_DIRECTION", focus.triggerReason());
        assertTrue(focus.focus().contains("商业模式 4.5"), focus.focus());
        assertTrue(focus.focus().contains("估值财务 2.0"), focus.focus());
        assertFalse(focus.focus().contains("。。"), focus.focus());
        assertEquals("商业模式", focus.highView().name());
        assertEquals("估值财务", focus.lowView().name());
    }

    /**
     * 验证四视角都看好时不触发。
     */
    @Test
    void shouldNotTriggerWhenAllPositive() {
        DebateFocus focus = detector.detect(List.of(
                view("商业模式", "4.8", "a"),
                view("估值财务", "4.0", "b"),
                view("逆向风险", "4.0", "c"),
                view("长期确定性", "4.5", "d")));

        assertFalse(focus.triggered());
    }

    /**
     * 验证分差不足且无方向相反时不触发。
     */
    @Test
    void shouldNotTriggerWhenGapSmall() {
        DebateFocus focus = detector.detect(List.of(
                view("商业模式", "4.5", "a"),
                view("估值财务", "3.0", "b"),
                view("逆向风险", "3.2", "c")));

        assertFalse(focus.triggered());
    }

    /**
     * 验证分差达到阈值时以分差原因触发。
     */
    @Test
    void shouldTriggerByScoreGap() {
        DebateFocus focus = detector.detect(List.of(
                view("商业模式", "5.0", "a"),
                view("估值财务", "2.9", "b")));

        assertTrue(focus.triggered());
        assertEquals("SCORE_GAP", focus.triggerReason());
    }

    /**
     * 构造视角结果。
     *
     * @param name  视角名称
     * @param score 评分
     * @param claim 主张
     * @return 视角结果
     */
    private PerspectiveVO view(String name, String score, String claim) {
        return new PerspectiveVO(name, name, new BigDecimal(score), claim,
                List.of("论据"), "盲点", 1000, 1000);
    }
}
