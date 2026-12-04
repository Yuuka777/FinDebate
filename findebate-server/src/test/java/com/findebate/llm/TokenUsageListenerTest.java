package com.findebate.llm;

import com.findebate.common.enums.Stage;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.ModelProvider;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * 预算监听器测试。
 */
class TokenUsageListenerTest {

    /**
     * 验证响应用量被累加到任务预算。
     */
    @Test
    void shouldRecordUsage() {
        TaskBudget budget = budget();
        ChatModelResponseContext context = context(new TokenUsage(100, 50));
        new TokenUsageListener(budget, Stage.DEBATE, "BULL", mock(LlmCallRecorder.class)).onResponse(context);
        assertEquals(150, budget.used());
        assertEquals(150, budget.stageUsed(Stage.DEBATE));
    }

    /**
     * 验证响应缺少用量时不累加。
     */
    @Test
    void shouldIgnoreMissingUsage() {
        TaskBudget budget = budget();
        ChatModelResponseContext context = context(null);
        new TokenUsageListener(budget, Stage.SYNTHESIZE, "SUPERVISOR", mock(LlmCallRecorder.class)).onResponse(context);
        assertEquals(0, budget.used());
    }

    /**
     * 构造测试用任务预算。
     *
     * @return 任务预算
     */
    private TaskBudget budget() {
        BudgetProperties properties = new BudgetProperties();
        properties.setTotalTokens(15000);
        properties.setFuseRatio(0.85);
        return new TaskBudget(properties);
    }

    /**
     * 构造响应上下文。
     *
     * @param usage Token 用量
     * @return 响应上下文
     */
    private ChatModelResponseContext context(TokenUsage usage) {
        ChatResponse response = ChatResponse.builder()
                .aiMessage(AiMessage.from("ok"))
                .tokenUsage(usage)
                .build();
        return ChatModelResponseContext.builder()
                .chatResponse(response)
                .chatRequest(ChatRequest.builder().messages(List.of(UserMessage.from("hi"))).build())
                .modelProvider(ModelProvider.OTHER)
                .attributes(new HashMap<>())
                .build();
    }
}
