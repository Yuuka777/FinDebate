package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Token 预算参数，对应 findebate.budget。
 */
@Data
@ConfigurationProperties(prefix = "findebate.budget")
public class BudgetProperties {

    /**
     * 单任务 Token 硬上限
     */
    private int totalTokens;

    /**
     * 达到该比例后停止新的模型调用
     */
    private double fuseRatio;

    /**
     * 字符数换算 Token 的估算系数
     */
    private double estimateRatio;

    /**
     * 阶段预算池的可用比例
     */
    private double stageReserveRatio;

    /**
     * 单视角预算池的可用比例
     */
    private double perspectiveReserveRatio;

    /**
     * 研究阶段总预算
     */
    private int researchTotalTokens;

    /**
     * 单视角预算
     */
    private int researchPerPerspective;

    /**
     * 辩论阶段总预算
     */
    private int debateTotalTokens;

    /**
     * 单方辩论预算
     */
    private int debatePerSide;

    /**
     * 综合阶段总预算
     */
    private int synthesizeTotalTokens;

    /**
     * 前序超支后综合阶段的压缩预算
     */
    private int synthesizeCompressedTokens;

    /**
     * 触发综合阶段压缩的已用 Token
     */
    private int compressTriggerUsed;

    /**
     * 数值修复重试次数
     */
    private int maxRepairTimes;

    /**
     * 单次工具结果的最大字符数
     */
    private int toolResultMaxChars;
}
