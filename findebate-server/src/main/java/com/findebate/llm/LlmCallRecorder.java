package com.findebate.llm;

import com.findebate.common.enums.Stage;
import com.findebate.mapper.LlmCallLogMapper;
import com.findebate.model.entity.LlmCallLog;
import com.findebate.properties.LlmProperties;
import dev.langchain4j.model.output.TokenUsage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 模型调用台账写入，单节点同步写入，失败不影响主流程。
 */
@Slf4j
@Component
public class LlmCallRecorder {

    @Resource
    private LlmCallLogMapper llmCallLogMapper;
    @Resource
    private LlmProperties llmProperties;

    /**
     * 记录一次模型调用。
     *
     * @param budget     任务预算
     * @param stage      调用阶段
     * @param agent      Agent 标识
     * @param usage      用量，缺失时记 0
     * @param durationMs 调用耗时
     */
    public void record(TaskBudget budget, Stage stage, String agent, TokenUsage usage, long durationMs) {
        //缺少任务主键时不写台账
        if (budget.getTaskId() == null) {
            return;
        }
        //组装台账
        LlmCallLog record = new LlmCallLog();
        record.setTaskId(budget.getTaskId());
        record.setStage(stage);
        record.setAgent(agent);
        record.setModel(llmProperties.getModelName());
        record.setInputTokens(countOf(usage, true));
        record.setOutputTokens(countOf(usage, false));
        record.setTotalTokens(countOf(usage, null));
        record.setEstimated(false);
        record.setSuccess(true);
        record.setDurationMs((int) durationMs);
        //写入失败只记录日志
        try {
            llmCallLogMapper.insert(record);
        } catch (RuntimeException e) {
            log.warn("调用台账写入失败，taskId={}，agent={}，reason={}",
                    budget.getTaskId(), agent, e.getMessage());
        }
    }

    /**
     * 读取用量字段。
     *
     * @param usage       用量
     * @param inputOrNull 为 true 取输入，false 取输出，null 取合计
     * @return Token 数
     */
    private int countOf(TokenUsage usage, Boolean inputOrNull) {
        if (usage == null) {
            return 0;
        }
        Integer value = inputOrNull == null ? usage.totalTokenCount()
                : inputOrNull ? usage.inputTokenCount() : usage.outputTokenCount();
        return value == null ? 0 : value;
    }
}
