package com.findebate.service.impl;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.SseEventType;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.common.enums.Stage;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.mapper.LlmCallLogMapper;
import com.findebate.model.entity.LlmCallLog;
import com.findebate.properties.BudgetProperties;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.sse.ErrorEvent;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.ReportVO;
import com.findebate.model.vo.StageUsageVO;
import com.findebate.model.vo.UsageVO;
import com.findebate.pipeline.DebateExecutor;
import com.findebate.pipeline.PipelineOrchestrator;
import com.findebate.properties.TaskProperties;
import com.findebate.service.AnalysisRunService;
import com.findebate.sse.SseSession;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 分析任务执行业务实现。
 */
@Slf4j
@Service
public class AnalysisRunServiceImpl implements AnalysisRunService {

    /**
     * SSE 连接超时时间（毫秒）。
     */
    private static final long SSE_TIMEOUT_MILLIS = 180_000L;

    /**
     * 允许触发的任务状态。
     */
    private static final List<TaskStatus> RUNNABLE_STATUSES = List.of(TaskStatus.CREATED,
            TaskStatus.FAILED, TaskStatus.RESEARCHED);

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private PipelineOrchestrator pipelineOrchestrator;
    @Resource
    private DebateExecutor debateExecutor;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private LlmCallLogMapper llmCallLogMapper;
    @Resource
    private BudgetProperties budgetProperties;
    @Resource
    private TaskProperties taskProperties;
    @Resource
    private ExecutorService pipelineExecutor;

    /**
     * 并发任务名额。
     */
    private Semaphore taskSlots;

    /**
     * 初始化并发名额。
     */
    @PostConstruct
    public void init() {
        taskSlots = new Semaphore(taskProperties.getMaxConcurrentTasks());
        log.info("任务并发名额初始化完成，slots={}", taskProperties.getMaxConcurrentTasks());
    }

    /**
     * 启动任务并以 SSE 推送进度。
     *
     * @param taskId  任务主键
     * @param options 生成参数
     * @return SSE 连接
     */
    @Override
    public SseEmitter run(Long taskId, GenerationOptions options) {
        //校验任务存在与状态可执行
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        if (!RUNNABLE_STATUSES.contains(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_ALREADY_COMPLETED, "任务已执行过或正在执行");
        }
        //校验生成参数
        options.validate();
        //申请并发名额
        if (!taskSlots.tryAcquire()) {
            throw new BizException(ErrorCode.TASK_REJECTED, "当前执行中的任务过多，稍后再试");
        }
        //建立连接与回调
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        SseSession session = new SseSession(emitter, jsonCodec);
        AtomicBoolean released = new AtomicBoolean();
        Runnable release = () -> {
            if (released.compareAndSet(false, true)) {
                taskSlots.release();
            }
        };
        emitter.onCompletion(release);
        emitter.onTimeout(() -> {
            log.warn("SSE 连接超时，taskId={}", taskId);
            session.complete();
            release.run();
        });
        emitter.onError(error -> {
            log.warn("SSE 连接异常，taskId={}，reason={}", taskId, error.getMessage());
            release.run();
        });
        //异步执行流水线
        pipelineExecutor.execute(() -> {
            try {
                pipelineOrchestrator.run(taskId, session, options);
            } catch (RuntimeException e) {
                log.error("任务执行异常，taskId={}", taskId, e);
                session.send(SseEventType.ERROR, new ErrorEvent(taskId, ErrorCode.INTERNAL_ERROR.name(),
                        "任务执行异常"));
                session.complete();
            }
        });
        //记录触发
        log.info("任务执行已启动，taskId={}", taskId);
        return emitter;
    }

    /**
     * 查询任务已保存的辩论记录。
     *
     * @param taskId 任务主键
     * @return 辩论结果，未触发时 triggered 为 false
     */
    @Override
    public DebateVO getDebate(Long taskId) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //没有记录时返回未触发
        DebateVO debate = debateExecutor.find(taskId);
        if (debate == null) {
            return new DebateVO(false, null, null, null, null, List.of(), null, null, List.of(), 0);
        }
        return debate;
    }

    /**
     * 查询任务报告。
     *
     * @param taskId 任务主键
     * @return 结构化报告
     */
    @Override
    public ReportVO getReport(Long taskId) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //报告未生成时按未完成返回
        if (StringUtils.isBlank(task.getReportJson())) {
            throw new BizException(ErrorCode.TASK_NOT_COMPLETED, "报告尚未生成");
        }
        //解析报告 JSON
        return jsonCodec.parse(task.getReportJson(), ReportVO.class);
    }

    /**
     * 查询任务用量汇总。
     *
     * @param taskId 任务主键
     * @return 用量汇总
     */
    @Override
    public UsageVO getUsage(Long taskId) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //读取调用明细并按阶段汇总
        List<LlmCallLog> logs = llmCallLogMapper.selectByTaskId(taskId);
        Map<Stage, List<LlmCallLog>> grouped = logs.stream()
                .filter(item -> item.getStage() != null)
                .collect(Collectors.groupingBy(LlmCallLog::getStage));
        List<StageUsageVO> stages = Arrays.stream(Stage.values())
                .map(stage -> toStageUsage(stage, grouped.getOrDefault(stage, List.of())))
                .filter(item -> item.calls() > 0)
                .toList();
        //汇总总量
        int inputTokens = logs.stream().mapToInt(item -> count(item.getInputTokens())).sum();
        int outputTokens = logs.stream().mapToInt(item -> count(item.getOutputTokens())).sum();
        int totalTokens = logs.stream().mapToInt(item -> count(item.getTotalTokens())).sum();
        return new UsageVO(taskId, logs.size(), inputTokens, outputTokens, totalTokens,
                budgetProperties.getTotalTokens(), stages);
    }

    /**
     * 汇总单个阶段用量。
     *
     * @param stage 阶段
     * @param logs  该阶段调用明细
     * @return 阶段用量
     */
    private StageUsageVO toStageUsage(Stage stage, List<LlmCallLog> logs) {
        int input = logs.stream().mapToInt(item -> count(item.getInputTokens())).sum();
        int output = logs.stream().mapToInt(item -> count(item.getOutputTokens())).sum();
        int total = logs.stream().mapToInt(item -> count(item.getTotalTokens())).sum();
        return new StageUsageVO(stage.name(), stage.getDisplayName(), logs.size(), input, output, total);
    }

    /**
     * 空值转零。
     *
     * @param value 数值
     * @return 非空数值
     */
    private int count(Integer value) {
        return value == null ? 0 : value;
    }
}
