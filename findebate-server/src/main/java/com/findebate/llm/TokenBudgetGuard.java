package com.findebate.llm;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.Stage;
import com.findebate.common.exception.BizException;
import com.findebate.properties.BudgetProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 调用前预算预检，总池超限直接熔断，阶段与单视角超限则跳过该次调用。
 */
@Slf4j
@Component
public class TokenBudgetGuard {

    /**
     * 工具定义占用的固定 Token 估算值，视角调用需要带上。
     */
    private static final int TOOL_SCHEMA_TOKENS = 800;

    @Resource
    private TokenEstimator tokenEstimator;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 估算不含工具的调用输入量。
     *
     * @param prompt 系统提示词与用户输入
     * @return 估算 Token 数
     */
    public int estimateInput(String prompt) {
        return tokenEstimator.estimate(prompt);
    }

    /**
     * 估算带工具的调用输入量。
     *
     * @param prompt 系统提示词与用户输入
     * @return 估算 Token 数
     */
    public int estimateWithTools(String prompt) {
        return tokenEstimator.estimate(prompt) + TOOL_SCHEMA_TOKENS;
    }

    /**
     * 判断总池是否还够一次调用，不够时抛出业务异常。
     *
     * @param budget    任务预算
     * @param input     本次输入估算
     * @param expected  预期输出
     */
    public void ensureTotalAvailable(TaskBudget budget, int input, int expected) {
        //已熔断时不再发起调用
        if (budget.isExhausted()) {
            throw exceeded("任务预算已熔断，停止调用");
        }
        //按熔断阈值判断剩余额度
        int threshold = budget.fuseThreshold();
        if (budget.used() + input + expected > threshold) {
            budget.markExhausted();
            throw exceeded("任务预算不足以发起本次调用，已熔断");
        }
    }

    /**
     * 判断阶段池是否够一次调用。
     *
     * @param budget       任务预算
     * @param stage        调用阶段
     * @param stageLimit   阶段池上限
     * @param input        本次输入估算
     * @param expected     预期输出
     * @return 允许调用时为 true
     */
    public boolean allowStage(TaskBudget budget, Stage stage, int stageLimit, int input, int expected) {
        //先判断总池
        ensureTotalAvailable(budget, input, expected);
        //再判断阶段池，留出余量吸收估算偏差
        int usable = (int) Math.floor(stageLimit * budgetProperties.getStageReserveRatio());
        int used = budget.stageUsed(stage);
        boolean allowed = used + input + expected <= usable;
        if (!allowed) {
            log.warn("阶段预算不足，stage={}，used={}，input={}，expected={}，usable={}",
                    stage, used, input, expected, usable);
        }
        return allowed;
    }

    /**
     * 判断单视角额度是否够一次调用。
     *
     * @param budget   任务预算
     * @param input    本次输入估算
     * @param expected 预期输出
     * @return 允许调用时为 true
     */
    public boolean allowPerspective(TaskBudget budget, int input, int expected) {
        //先判断总池
        ensureTotalAvailable(budget, input, expected);
        //单视角额度按配置比例留余量
        int usable = (int) Math.floor(
                budget.limit(budgetProperties.getResearchPerPerspective()) * budgetProperties.getPerspectiveReserveRatio());
        boolean allowed = input + expected <= usable;
        if (!allowed) {
            log.warn("单视角预算不足，input={}，expected={}，usable={}", input, expected, usable);
        }
        return allowed;
    }

    /**
     * 构造预算异常。
     *
     * @param message 说明
     * @return 业务异常
     */
    private BizException exceeded(String message) {
        return new BizException(ErrorCode.BUDGET_EXCEEDED, message);
    }
}
