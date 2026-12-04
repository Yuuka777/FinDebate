package com.findebate.common.enums;

import lombok.Getter;

/**
 * 分析任务状态，同时携带中文名称与进度值。
 */
@Getter
public enum TaskStatus {

    /**
     * 已创建，尚未执行
     */
    CREATED("已创建", 0),

    /**
     * 四视角并行研究中
     */
    RESEARCHING("研究中", 10),

    /**
     * 四视角已完成，等待辩论与综合
     */
    RESEARCHED("研究完成", 40),

    /**
     * 多空辩论中
     */
    DEBATING("辩论中", 50),

    /**
     * 辩论结束，等待综合研判
     */
    DEBATED("辩论完成", 65),

    /**
     * 主管综合研判中
     */
    SYNTHESIZING("综合中", 70),

    /**
     * 已完成
     */
    COMPLETED("已完成", 100),

    /**
     * 已失败
     */
    FAILED("已失败", 0);

    /**
     * 中文名称
     */
    private final String displayName;

    /**
     * 对应的进度值
     */
    private final int progress;

    /**
     * 构造任务状态。
     *
     * @param displayName 中文名称
     * @param progress    进度值
     */
    TaskStatus(String displayName, int progress) {
        this.displayName = displayName;
        this.progress = progress;
    }
}
