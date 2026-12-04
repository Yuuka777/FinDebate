package com.findebate.common.enums;

import lombok.Getter;

/**
 * 最终结论，只允许三选一。
 */
@Getter
public enum Conclusion {

    /**
     * 价值明确高于价格
     */
    PASS("通过"),

    /**
     * 价格明确高于价值
     */
    REJECT("否决"),

    /**
     * 现有数据无法支撑明确判断
     */
    GRAY("待定");

    /**
     * 中文名称
     */
    private final String displayName;

    /**
     * 构造结论枚举。
     *
     * @param displayName 中文名称
     */
    Conclusion(String displayName) {
        this.displayName = displayName;
    }
}
