package com.findebate.common.enums;

import lombok.Getter;

/**
 * 分析视角，四个视角各自独立研究。
 */
@Getter
public enum PerspectiveType {

    /**
     * 商业模式：生意本身是否成立
     */
    BUSINESS("商业模式"),

    /**
     * 估值财务：价格与回报是否匹配
     */
    VALUATION("估值财务"),

    /**
     * 逆向风险：最可能以何种方式失败
     */
    RISK("逆向风险"),

    /**
     * 长期确定性：十年后是否仍在牌桌上
     */
    LONG_TERM("长期确定性");

    /**
     * 中文名称，用于报告与事件推送
     */
    private final String displayName;

    /**
     * 构造视角枚举。
     *
     * @param displayName 中文名称
     */
    PerspectiveType(String displayName) {
        this.displayName = displayName;
    }
}
