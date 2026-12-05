package com.findebate.service;

import com.findebate.common.enums.Stage;
import com.findebate.common.enums.TaskStatus;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.LlmCallLogMapper;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.LlmCallLog;
import com.findebate.model.vo.UsageSummaryVO;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 跨任务用量汇总测试。
 */
@SpringBootTest
@Transactional
class UsageServiceTest {

    @Resource
    private UsageService usageService;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private LlmCallLogMapper llmCallLogMapper;

    /**
     * 验证总量、阶段与按天汇总。
     */
    @Test
    void shouldAggregateUsage() {
        //准备任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("用量汇总测试");
        task.setStatus(TaskStatus.COMPLETED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        //写入两条不同阶段的调用
        llmCallLogMapper.insert(log(task.getId(), Stage.RESEARCH, 100, 40, 140));
        llmCallLogMapper.insert(log(task.getId(), Stage.SYNTHESIZE, 200, 60, 260));

        UsageSummaryVO summary = usageService.summary(7);

        assertTrue(summary.callCount() >= 2);
        assertTrue(summary.totalTokens() >= 400);
        assertTrue(summary.taskCount() >= 1);
        assertFalse(summary.stages().isEmpty());
        assertTrue(summary.stages().stream().anyMatch(item -> "研究".equals(item.name())));
        assertFalse(summary.daily().isEmpty());
        assertFalse(summary.topTasks().isEmpty());
        assertTrue(summary.topTasks().getFirst().totalTokens() > 0);
    }

    /**
     * 构造调用日志。
     *
     * @param taskId  任务主键
     * @param stage   阶段
     * @param input   输入
     * @param output  输出
     * @param total   合计
     * @return 日志实体
     */
    private LlmCallLog log(Long taskId, Stage stage, int input, int output, int total) {
        LlmCallLog log = new LlmCallLog();
        log.setTaskId(taskId);
        log.setStage(stage);
        log.setAgent("TEST");
        log.setModel("test-model");
        log.setInputTokens(input);
        log.setOutputTokens(output);
        log.setTotalTokens(total);
        log.setEstimated(false);
        log.setSuccess(true);
        log.setDurationMs(100);
        return log;
    }
}
