package com.findebate.llm;

import com.findebate.common.enums.Stage;
import com.findebate.common.exception.BizException;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 预算预检测试，用小额度构造边界。
 */
class TokenBudgetGuardTest {

    private TokenBudgetGuard guard;
    private TaskBudget budget;

    /**
     * 构造总额 1000、研究池 600、单视角 300 的预算。
     */
    @BeforeEach
    void setUp() {
        BudgetProperties properties = new BudgetProperties();
        properties.setTotalTokens(1000);
        properties.setFuseRatio(0.85);
        properties.setEstimateRatio(0.85);
        properties.setStageReserveRatio(0.9);
        properties.setPerspectiveReserveRatio(0.9);
        properties.setResearchTotalTokens(600);
        properties.setResearchPerPerspective(300);
        properties.setDebateTotalTokens(200);
        properties.setSynthesizeTotalTokens(200);

        TokenEstimator estimator = new TokenEstimator();
        ReflectionTestUtils.setField(estimator, "budgetProperties", properties);

        guard = new TokenBudgetGuard();
        ReflectionTestUtils.setField(guard, "tokenEstimator", estimator);
        ReflectionTestUtils.setField(guard, "budgetProperties", properties);

        budget = new TaskBudget(properties);
    }

    /**
     * 验证总量接近熔断阈值时抛异常。
     */
    @Test
    void shouldThrowWhenTotalNearlyExhausted() {
        budget.add(Stage.RESEARCH, new TokenUsage(800, 0));
        assertThrows(BizException.class, () -> guard.ensureTotalAvailable(budget, 100, 100));
        assertTrue(budget.isExhausted());
    }

    /**
     * 验证阶段池不足时返回 false。
     */
    @Test
    void shouldRejectStageWhenPoolLow() {
        budget.add(Stage.DEBATE, new TokenUsage(150, 0));
        assertFalse(guard.allowStage(budget, Stage.DEBATE, 200, 50, 50));
    }

    /**
     * 验证额度充足时允许调用。
     */
    @Test
    void shouldAllowWhenBudgetEnough() {
        assertTrue(guard.allowPerspective(budget, 100, 100));
        assertTrue(guard.allowStage(budget, Stage.RESEARCH, 600, 100, 100));
    }

    /**
     * 验证字符估算按系数取整。
     */
    @Test
    void shouldEstimateByCharacterRatio() {
        assertEquals(85, guard.estimateInput("a".repeat(100)));
        assertEquals(0, guard.estimateInput(""));
    }
}
