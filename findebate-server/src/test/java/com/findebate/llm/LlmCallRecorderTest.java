package com.findebate.llm;

import com.findebate.common.enums.Stage;
import com.findebate.common.enums.TaskStatus;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.LlmCallLogMapper;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.LlmCallLog;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.model.output.TokenUsage;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 调用台账写入测试。
 */
@SpringBootTest
@Transactional
class LlmCallRecorderTest {

    @Resource
    private LlmCallRecorder llmCallRecorder;
    @Resource
    private LlmCallLogMapper llmCallLogMapper;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 验证一次调用写入一行台账。
     */
    @Test
    void shouldRecordOneCall() {
        //准备任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("台账测试");
        task.setStatus(TaskStatus.COMPLETED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        //写入台账
        TaskBudget budget = new TaskBudget(task.getId(), budgetProperties);
        llmCallRecorder.record(budget, Stage.RESEARCH, "VALUATION", new TokenUsage(120, 30), 1200L);

        //校验内容
        List<LlmCallLog> logs = llmCallLogMapper.selectByTaskId(task.getId());
        assertEquals(1, logs.size());
        assertEquals(Stage.RESEARCH, logs.getFirst().getStage());
        assertEquals(120, logs.getFirst().getInputTokens());
        assertEquals(30, logs.getFirst().getOutputTokens());
        assertEquals(150, logs.getFirst().getTotalTokens());
    }
}
