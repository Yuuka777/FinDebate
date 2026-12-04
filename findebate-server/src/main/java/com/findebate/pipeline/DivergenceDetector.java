package com.findebate.pipeline;

import com.findebate.model.vo.PerspectiveVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * 分歧判定，用两条阈值挑出最矛盾的一对视角并生成焦点。
 */
@Component
public class DivergenceDetector {

    /**
     * 高分阈值。
     */
    private static final BigDecimal HIGH_SCORE = new BigDecimal("3.5");

    /**
     * 低分阈值。
     */
    private static final BigDecimal LOW_SCORE = new BigDecimal("2.5");

    /**
     * 分差阈值。
     */
    private static final BigDecimal SCORE_GAP = new BigDecimal("2.0");

    /**
     * 触发原因：方向相反。
     */
    private static final String REASON_OPPOSITE = "OPPOSITE_DIRECTION";

    /**
     * 触发原因：分差过大。
     */
    private static final String REASON_SCORE_GAP = "SCORE_GAP";

    /**
     * 主张缺失时的兜底长度。
     */
    private static final int FALLBACK_CLAIM_LENGTH = 40;

    /**
     * 判定是否需要辩论。
     *
     * @param results 四个视角结果
     * @return 判定结果
     */
    public DebateFocus detect(List<PerspectiveVO> results) {
        //结果不足两个时不触发
        if (results == null || results.size() < 2) {
            return DebateFocus.notTriggered();
        }
        //取最高分与最低分
        PerspectiveVO high = results.stream()
                .max(Comparator.comparing(PerspectiveVO::score))
                .orElseThrow();
        PerspectiveVO low = results.stream()
                .min(Comparator.comparing(PerspectiveVO::score))
                .orElseThrow();
        BigDecimal gap = high.score().subtract(low.score());
        //方向相反优先，其次看分差
        boolean opposite = high.score().compareTo(HIGH_SCORE) >= 0 && low.score().compareTo(LOW_SCORE) <= 0;
        boolean wideGap = gap.compareTo(SCORE_GAP) >= 0;
        if (!opposite && !wideGap) {
            return DebateFocus.notTriggered();
        }
        //生成焦点文本
        String reason = opposite ? REASON_OPPOSITE : REASON_SCORE_GAP;
        String focus = buildFocus(high, low);
        return new DebateFocus(true, reason, focus, high, low);
    }

    /**
     * 用双方主张拼接焦点。
     *
     * @param high 高分视角
     * @param low  低分视角
     * @return 焦点文本
     */
    private String buildFocus(PerspectiveVO high, PerspectiveVO low) {
        return "「" + high.name() + " " + high.score() + "」" + trimEnd(claimOf(high))
                + "；「" + low.name() + " " + low.score() + "」" + trimEnd(claimOf(low)) + "。";
    }

    /**
     * 去掉主张末尾的句号与分号，避免拼接后出现重复标点。
     *
     * @param text 主张文本
     * @return 处理后的文本
     */
    private String trimEnd(String text) {
        return StringUtils.removeEnd(StringUtils.removeEnd(text, "。"), "；");
    }

    /**
     * 读取视角主张，缺失时用首条论据兜底。
     *
     * @param view 视角结果
     * @return 主张文本
     */
    private String claimOf(PerspectiveVO view) {
        if (StringUtils.isNotBlank(view.claim())) {
            return view.claim();
        }
        if (view.arguments() == null || view.arguments().isEmpty()) {
            return "未给出主张";
        }
        return StringUtils.abbreviate(view.arguments().getFirst(), FALLBACK_CLAIM_LENGTH);
    }
}
