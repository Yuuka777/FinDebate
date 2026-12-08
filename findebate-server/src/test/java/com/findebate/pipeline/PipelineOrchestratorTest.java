package com.findebate.pipeline;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.exception.BizException;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.Stage;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.json.JsonCodec;
import com.findebate.llm.TaskBudget;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.knowledge.KnowledgeService;
import com.findebate.pipeline.SupervisorExecutor;
import com.findebate.sse.SseSession;
import dev.langchain4j.model.output.TokenUsage;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 研究阶段编排测试，视角执行用替身，不产生真实调用。
 */
@SpringBootTest
@Transactional
class PipelineOrchestratorTest {

    private static final String SUPERVISOR_RAW = "## 判断\n证据充分。\n\n```json\n"
            + "{\"conclusion\":\"PASS\",\"mirrorTest\":\"若需求提前见顶\",\"keyTension\":\"确定性已被价格反映\"}\n```";

    @Resource
    private PipelineOrchestrator pipelineOrchestrator;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private JsonCodec jsonCodec;

    @MockitoBean
    private PerspectiveExecutor perspectiveExecutor;
    @MockitoBean
    private DebateExecutor debateExecutor;
    @MockitoBean
    private SupervisorExecutor supervisorExecutor;
    @MockitoBean
    private KnowledgeService knowledgeService;

    /**
     * 验证四个视角并行完成、事件数量与终态。
     */
    @Test
    void shouldRunFourPerspectives() throws Exception {
        //准备一个待执行任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("测试任务");
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        //视角执行返回固定结果，并把用量记入共享预算
        when(perspectiveExecutor.execute(anyLong(), any(), any(), any())).thenAnswer(invocation -> {
            PerspectiveType type = invocation.getArgument(2);
            TaskBudget budget = invocation.getArgument(3);
            budget.add(Stage.RESEARCH, new TokenUsage(1000, 0));
            return new PerspectiveVO(type.name(), type.getDisplayName(), new BigDecimal("4.0"), "主张",
                    List.of("论据"), "盲点", 1000, 500);
        });

        //主管返回固定文本
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any())).thenReturn(SUPERVISOR_RAW);
        //执行编排
        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        //研究 4 条 + 阶段 3 条 + 报告 1 条 + 结束 1 条
        verify(emitter, times(9)).send(any(SseEmitter.SseEventBuilder.class));
        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertEquals(TaskStatus.COMPLETED, saved.getStatus());
        assertEquals(4000, saved.getTokenUsed());
    }


    /**
     * 验证视角分歧时进入辩论阶段。
     */
    @Test
    void shouldEnterDebateWhenDivergence() throws Exception {
        //准备任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("测试任务");
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        //估值视角给低分，其余给高分
        when(perspectiveExecutor.execute(anyLong(), any(), any(), any())).thenAnswer(invocation -> {
            PerspectiveType type = invocation.getArgument(2);
            TaskBudget budget = invocation.getArgument(3);
            budget.add(Stage.RESEARCH, new TokenUsage(1000, 0));
            String score = type == PerspectiveType.VALUATION ? "2.0" : "4.5";
            return new PerspectiveVO(type.name(), type.getDisplayName(), new BigDecimal(score), "主张",
                    List.of("论据"), "盲点", 1000, 500);
        });
        when(debateExecutor.execute(anyLong(), any(), any(), any(), any())).thenReturn(
                new DebateVO(true, "OPPOSITE_DIRECTION", "焦点", "商业模式", new BigDecimal("4.5"),
                        List.of("多方论据"), "估值财务", new BigDecimal("2.0"), List.of("空方论据"), 900));

        //主管返回固定文本
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any())).thenReturn(SUPERVISOR_RAW);
        //执行编排
        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        //研究 4 条 + 阶段 4 条 + 辩论开始 1 条 + 报告 1 条 + 结束 1 条
        verify(emitter, times(12)).send(any(SseEmitter.SseEventBuilder.class));
        assertEquals(TaskStatus.COMPLETED, analysisTaskMapper.selectById(task.getId()).getStatus());
    }


    /**
     * 验证数值校验持续失败时降级为待定。
     */
    @Test
    void shouldDegradeWhenNumbersInvalid() throws Exception {
        //准备任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("校验降级");
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        //视角给固定结果
        when(perspectiveExecutor.execute(anyLong(), any(), any(), any())).thenAnswer(invocation -> {
            PerspectiveType type = invocation.getArgument(2);
            return new PerspectiveVO(type.name(), type.getDisplayName(), new BigDecimal("4.0"), "主张",
                    List.of("毛利率 91.93%"), "盲点", 1000, 500);
        });

        //主管两次都返回编造数字
        String badReport = "毛利率 12345.67%，PE 98765.43 倍，目标价 4444.44 元，增速 7777.77%，负债率 3333.33%。\n\n```json\n"
                + "{\"conclusion\":\"PASS\",\"mirrorTest\":\"若需求见顶\",\"keyTension\":\"价格与质量背离\"}\n```";
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any())).thenReturn(badReport);
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any())).thenReturn(badReport);

        //执行编排
        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        //校验失败后降级
        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertEquals(TaskStatus.COMPLETED, saved.getStatus());
        assertTrue(saved.getDegraded());
        assertEquals("NUMERIC_MISMATCH", saved.getDegradeReasons());
        assertEquals("GRAY", saved.getFinalConclusion().name());
        verify(supervisorExecutor, times(2)).synthesize(any(), any(), any(), any(), any(), any(), any());
    }


    /**
     * 验证主管预算不足时产出降级报告而非失败。
     */
    @Test
    void shouldDegradeWhenSupervisorBudgetExceeded() throws Exception {
        AnalysisTask task = newTask("降级-预算");
        stubPerspectives("4.2");
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new BizException(ErrorCode.BUDGET_EXCEEDED, "综合阶段预算不足"));

        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertEquals(TaskStatus.COMPLETED, saved.getStatus());
        assertTrue(saved.getDegraded());
        assertEquals("BUDGET_EXCEEDED", saved.getDegradeReasons());
        assertEquals("GRAY", saved.getFinalConclusion().name());
        assertTrue(saved.getReportMd().contains("降级报告"));
        assertTrue(saved.getTokenUsed() > 0);
    }

    /**
     * 验证主管异常时按主管失败降级。
     */
    @Test
    void shouldDegradeWhenSupervisorFails() throws Exception {
        AnalysisTask task = newTask("降级-主管");
        stubPerspectives("4.0");
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new BizException(ErrorCode.LLM_CALL_FAILED, "模型调用失败"));

        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertEquals("SUPERVISOR_FAILED", saved.getDegradeReasons());
        assertTrue(saved.getDegraded());
    }

    /**
     * 验证视角缺失时标记部分视角降级。
     */
    @Test
    void shouldDegradeWhenPerspectiveMissing() throws Exception {
        AnalysisTask task = newTask("降级-视角");
        when(perspectiveExecutor.execute(anyLong(), any(), any(), any())).thenAnswer(invocation -> {
            PerspectiveType type = invocation.getArgument(2);
            if (type == PerspectiveType.VALUATION) {
                throw new BizException(ErrorCode.LLM_CALL_FAILED, "视角失败");
            }
            TaskBudget budget = invocation.getArgument(3);
            budget.add(Stage.RESEARCH, new TokenUsage(1000, 0));
            return new PerspectiveVO(type.name(), type.getDisplayName(), new BigDecimal("4.2"), "主张",
                    List.of("毛利率 91.93%"), "盲点", 1000, 500);
        });
        when(supervisorExecutor.synthesize(any(), any(), any(), any(), any(), any(), any())).thenReturn(SUPERVISOR_RAW);

        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertTrue(saved.getDegraded());
        assertEquals("PARTIAL_PERSPECTIVE", saved.getDegradeReasons());
    }

    /**
     * 构造并插入一条待执行任务。
     *
     * @param name 任务名
     * @return 任务
     */
    private AnalysisTask newTask(String name) {
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName(name);
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);
        return task;
    }

    /**
     * 让四个视角返回同一定价。
     *
     * @param score 评分
     */
    private void stubPerspectives(String score) {
        when(perspectiveExecutor.execute(anyLong(), any(), any(), any())).thenAnswer(invocation -> {
            PerspectiveType type = invocation.getArgument(2);
            TaskBudget budget = invocation.getArgument(3);
            budget.add(Stage.RESEARCH, new TokenUsage(1000, 0));
            return new PerspectiveVO(type.name(), type.getDisplayName(), new BigDecimal(score), "主张",
                    List.of("论据"), "盲点", 1000, 500);
        });
    }

    /**
     * 验证已完成任务不会被重复执行。
     */
    @Test
    void shouldRejectCompletedTask() throws Exception {
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("测试任务");
        task.setStatus(TaskStatus.COMPLETED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        SseEmitter emitter = mock(SseEmitter.class);
        pipelineOrchestrator.run(task.getId(), new SseSession(emitter, jsonCodec), GenerationOptions.defaults());

        //只推送一条 error 并结束
        verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter, times(1)).complete();
        assertEquals(TaskStatus.COMPLETED, analysisTaskMapper.selectById(task.getId()).getStatus());
    }
}
