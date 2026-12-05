package com.findebate.common.enums;

import lombok.Getter;

/**
 * Token 台账中的调用阶段。
 */
@Getter
public enum Stage {

    /**
     * 视角研究
     */
    RESEARCH("研究"),

    /**
     * 多空辩论
     */
    DEBATE("辩论"),

    /**
     * 主管综合研判
     */
    SYNTHESIZE("综合"),

    /**
     * 数值校验失败后的修复重写
     */
    REPAIR("修复"),

    /**
     * 报告对话问答
     */
    CHAT("对话");

    /**
     * 中文名称
     */
    private final String displayName;

    /**
     * 构造阶段枚举。
     *
     * @param displayName 中文名称
     */
    Stage(String displayName) {
        this.displayName = displayName;
    }
}
