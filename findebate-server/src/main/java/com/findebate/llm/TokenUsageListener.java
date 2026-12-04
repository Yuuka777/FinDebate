package com.findebate.llm;

import com.findebate.common.enums.Stage;
import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelRequestContext;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * 模型调用监听器，把每次响应的 Token 用量记入任务预算。
 */
@Slf4j
public class TokenUsageListener implements ChatModelListener {

    /**
     * 所属任务预算。
     */
    private final TaskBudget budget;

    /**
     * 本次调用所属阶段。
     */
    private final Stage stage;

    /**
     * Agent 标识，用于日志。
     */
    private final String agent;

    /**
     * 台账写入组件。
     */
    private final LlmCallRecorder recorder;

    /**
     * 本次调用开始时间。
     */
    private volatile long startedAt = System.currentTimeMillis();

    /**
     * 构造监听器。
     *
     * @param budget 任务预算
     * @param stage  调用阶段
     * @param agent    Agent 标识
     * @param recorder 台账写入组件
     */
    public TokenUsageListener(TaskBudget budget, Stage stage, String agent, LlmCallRecorder recorder) {
        this.budget = budget;
        this.stage = stage;
        this.agent = agent;
        this.recorder = recorder;
    }

    /**
     * 请求开始时记录起点。
     *
     * @param context 请求上下文
     */
    @Override
    public void onRequest(ChatModelRequestContext context) {
        startedAt = System.currentTimeMillis();
    }

    /**
     * 响应返回后累计用量。
     *
     * @param context 响应上下文
     */
    @Override
    public void onResponse(ChatModelResponseContext context) {
        //取出响应中的用量记入预算
        ChatResponse response = context.chatResponse();
        if (response == null) {
            return;
        }
        budget.add(stage, response.tokenUsage());
        //写调用台账
        recorder.record(budget, stage, agent, response.tokenUsage(), System.currentTimeMillis() - startedAt);
        //记录本次调用消耗
        log.debug("模型调用完成，agent={}，stage={}，totalUsed={}", agent, stage, budget.used());
    }

    /**
     * 调用失败时记录原因。
     *
     * @param context 错误上下文
     */
    @Override
    public void onError(ChatModelErrorContext context) {
        Throwable error = context.error();
        log.warn("模型调用失败，agent={}，stage={}，reason={}", agent, stage,
                error == null ? "unknown" : error.getMessage());
    }
}
