package com.findebate.pipeline;

import com.findebate.agent.ParsedReport;
import com.findebate.agent.SupervisorOutputParser;
import com.findebate.common.enums.Conclusion;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.Stage;
import com.findebate.common.enums.SseEventType;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.knowledge.KnowledgeService;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TokenBudgetGuard;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.sse.DebateArgsEvent;
import com.findebate.model.sse.DebateStartEvent;
import com.findebate.model.sse.DeltaEvent;
import com.findebate.model.sse.DoneEvent;
import com.findebate.model.sse.ErrorEvent;
import com.findebate.model.sse.PerspectiveDoneEvent;
import com.findebate.model.sse.StageEvent;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.PriceRange;
import com.findebate.model.vo.ReportVO;
import com.findebate.properties.BudgetProperties;
import com.findebate.sse.SseSession;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 编排：四视角研究、分歧辩论、主管研判。
 */
@Slf4j
@Component
public class PipelineOrchestrator {

    /**
     * 允许触发流水线的任务状态。
     */
    private static final List<TaskStatus> RUNNABLE_STATUSES = List.of(TaskStatus.CREATED,
            TaskStatus.FAILED, TaskStatus.RESEARCHED, TaskStatus.DEBATED);

    /**
     * 失败原因最大字符数。
     */
    private static final int ERROR_MAX_LENGTH = 120;

    /**
     * 免责声明。
     */
    private static final String DISCLAIMER = "本报告由 AI 生成，仅用于技术演示，不构成任何投资建议。";

    /**
     * 时间格式。
     */
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 单次 delta 推送的最小字符数，避免逐 token 刷屏。
     */
    private static final int DELTA_BATCH_CHARS = 60;

    /**
     * 数值校验失败的降级原因。
     */
    private static final String REASON_NUMERIC_MISMATCH = "NUMERIC_MISMATCH";

    /**
     * 预算不足的降级原因。
     */
    private static final String REASON_BUDGET_EXCEEDED = "BUDGET_EXCEEDED";

    /**
     * 主管研判失败的降级原因。
     */
    private static final String REASON_SUPERVISOR_FAILED = "SUPERVISOR_FAILED";

    /**
     * 视角缺失的降级原因。
     */
    private static final String REASON_PARTIAL_PERSPECTIVE = "PARTIAL_PERSPECTIVE";

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private CompanyRepository companyRepository;
    @Resource
    private PerspectiveExecutor perspectiveExecutor;
    @Resource
    private DivergenceDetector divergenceDetector;
    @Resource
    private DebateExecutor debateExecutor;
    @Resource
    private SupervisorExecutor supervisorExecutor;
    @Resource
    private SupervisorOutputParser supervisorOutputParser;
    @Resource
    private PriceRangeCalculator priceRangeCalculator;
    @Resource
    private ReportValidator reportValidator;
    @Resource
    private DegradeAssembler degradeAssembler;
    @Resource
    private KnowledgeService knowledgeService;
    @Resource
    private BudgetProperties budgetProperties;
    @Resource
    private TokenBudgetGuard budgetGuard;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private ExecutorService pipelineExecutor;

    /**
     * 执行完整流水线。
     *
     * @param taskId  任务主键
     * @param session SSE 会话
     * @param options 生成参数
     */
    public void run(Long taskId, SseSession session, GenerationOptions options) {
        long start = System.currentTimeMillis();
        //查任务
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            session.send(SseEventType.ERROR, new ErrorEvent(taskId, ErrorCode.TASK_NOT_FOUND.name(),
                    "任务不存在：" + taskId));
            session.complete();
            return;
        }
        //抢占状态
        int updated = analysisTaskMapper.updateStatusIfMatch(taskId, TaskStatus.RESEARCHING.name(),
                RUNNABLE_STATUSES.stream().map(Enum::name).toList());
        if (updated == 0) {
            session.send(SseEventType.ERROR, new ErrorEvent(taskId, ErrorCode.TASK_ALREADY_RUNNING.name(),
                    "任务正在执行或已完成"));
            session.complete();
            return;
        }
        //进入研究阶段
        session.send(SseEventType.STAGE, stageEvent(taskId, TaskStatus.RESEARCHING));
        //查公司数据
        CompanyData company = companyRepository.find(task.getCompanyCode());
        if (company == null) {
            fail(taskId, session, ErrorCode.DATA_SOURCE_MISSING, "财报数据缺失：" + task.getCompanyCode(), null);
            return;
        }
        //四个视角共享同一预算
        TaskBudget budget = new TaskBudget(taskId, budgetProperties, options);
        Map<PerspectiveType, PerspectiveVO> collected = runResearch(taskId, session, company, budget);
        if (collected.isEmpty()) {
            boolean budgetShort = budget.isExhausted();
            fail(taskId, session, budgetShort ? ErrorCode.BUDGET_EXCEEDED : ErrorCode.LLM_CALL_FAILED,
                    budgetShort ? "预算不足，四个视角均未产出结果" : "四个视角均未产出结果", budget);
            return;
        }
        //按枚举顺序整理视角，保证输入稳定
        List<PerspectiveVO> views = Arrays.stream(PerspectiveType.values())
                .map(collected::get)
                .filter(Objects::nonNull)
                .toList();
        //判定是否需要辩论
        DebateFocus focus = divergenceDetector.detect(views);
        DebateVO debate = focus.triggered() ? runDebate(taskId, session, company, focus, budget) : null;
        //主管研判
        synthesize(taskId, session, company, views, debate, budget);
        //记录耗时
        log.info("流水线结束，taskId={}，tokens={}，elapsedMs={}",
                taskId, budget.used(), System.currentTimeMillis() - start);
    }

    /**
     * 并行执行四个视角。
     *
     * @param taskId  任务主键
     * @param session SSE 会话
     * @param company 公司数据
     * @param budget  任务预算
     * @return 成功的视角结果
     */
    private Map<PerspectiveType, PerspectiveVO> runResearch(Long taskId, SseSession session,
                                                            CompanyData company, TaskBudget budget) {
        Map<PerspectiveType, PerspectiveVO> collected = new ConcurrentHashMap<>();
        Map<PerspectiveType, CompletableFuture<PerspectiveVO>> futures =
                new java.util.EnumMap<>(PerspectiveType.class);
        for (PerspectiveType perspective : PerspectiveType.values()) {
            CompletableFuture<PerspectiveVO> future = CompletableFuture.supplyAsync(
                    () -> perspectiveExecutor.execute(taskId, company, perspective, budget), pipelineExecutor);
            future.whenComplete((result, error) -> {
                if (result != null) {
                    collected.put(perspective, result);
                }
                pushPerspective(session, taskId, perspective, result, error);
            });
            futures.put(perspective, future);
        }
        try {
            CompletableFuture.allOf(futures.values().toArray(CompletableFuture[]::new)).join();
        } catch (CompletionException e) {
            log.error("视角并行执行异常，taskId={}", taskId, e);
        }
        return collected;
    }

    /**
     * 执行辩论阶段。
     *
     * @param taskId  任务主键
     * @param session SSE 会话
     * @param company 公司数据
     * @param focus   分歧判定结果
     * @param budget  任务预算
     * @return 辩论结果
     */
    private DebateVO runDebate(Long taskId, SseSession session, CompanyData company, DebateFocus focus,
                               TaskBudget budget) {
        //辩论前预算预检，不足则跳过辩论
        int inputTokens = budgetGuard.estimateInput(focus.focus()
                + String.join(" ", focus.highView().arguments())
                + String.join(" ", focus.lowView().arguments()));
        if (!budgetGuard.allowStage(budget, Stage.DEBATE,
                budget.limit(budgetProperties.getDebateTotalTokens()),
                inputTokens, budget.options().debateTokens())) {
            log.warn("辩论预算不足，跳过辩论，taskId={}", taskId);
            return null;
        }
        //切换任务状态
        updateStatus(taskId, TaskStatus.DEBATING);
        //推送阶段与焦点
        session.send(SseEventType.STAGE, stageEvent(taskId, TaskStatus.DEBATING));
        session.send(SseEventType.DEBATE_START, new DebateStartEvent(taskId, focus.focus(),
                focus.highView().name(), focus.highView().score(),
                focus.lowView().name(), focus.lowView().score()));
        //多空并行，完成一方推送一方
        DebateVO debate = debateExecutor.execute(taskId, company.getName(), focus, budget, side ->
                session.send(SseEventType.DEBATE_ARGS,
                        new DebateArgsEvent(taskId, side.side().name(), side.name(), side.args())));
        //标记辩论完成
        updateStatus(taskId, TaskStatus.DEBATED);
        session.send(SseEventType.STAGE, stageEvent(taskId, TaskStatus.DEBATED));
        return debate;
    }

    /**
     * 执行主管研判并落库。
     *
     * @param taskId  任务主键
     * @param session SSE 会话
     * @param company 公司数据
     * @param views   四个视角结果
     * @param debate  辩论结果，未触发时为空
     * @param budget  任务预算
     */
    private void synthesize(Long taskId, SseSession session, CompanyData company, List<PerspectiveVO> views,
                            DebateVO debate, TaskBudget budget) {
        //进入综合阶段
        updateStatus(taskId, TaskStatus.SYNTHESIZING);
        session.send(SseEventType.STAGE, stageEvent(taskId, TaskStatus.SYNTHESIZING));
        //服务端先算价格区间
        PriceRange priceRange = priceRangeCalculator.calculate(company);
        //收集降级原因
        List<String> degradeReasons = new ArrayList<>();
        //视角不全时先标记，报告仍可生成
        if (views.size() < PerspectiveType.values().length) {
            degradeReasons.add(REASON_PARTIAL_PERSPECTIVE);
        }
        //流式生成报告，失败转为降级
        ParsedReport parsed;
        StringBuilder deltaBuffer = new StringBuilder();
        try {
            String knowledgeBlock = buildKnowledgeBlock(company, views);
            String raw = supervisorExecutor.synthesize(company, views, debate, priceRange, budget, text -> {
                //按字符数合批推送，减少帧数
                deltaBuffer.append(text);
                if (deltaBuffer.length() >= DELTA_BATCH_CHARS) {
                    session.send(SseEventType.DELTA, new DeltaEvent(taskId, deltaBuffer.toString()));
                    deltaBuffer.setLength(0);
                }
            }, knowledgeBlock);
            //推送剩余不足一批的内容
            if (deltaBuffer.length() > 0) {
                session.send(SseEventType.DELTA, new DeltaEvent(taskId, deltaBuffer.toString()));
                deltaBuffer.setLength(0);
            }
            parsed = supervisorOutputParser.parse(raw);
            //数值校验，不通过时修正一次
            ValidationResult validation = reportValidator.validate(parsed.markdown(), company, views, debate,
                    priceRange);
            if (!validation.passed()) {
                parsed = repairReport(taskId, company, views, debate, priceRange, budget, parsed, validation,
                        degradeReasons);
            }
        } catch (BizException e) {
            //主管不可用时拼降级报告，不中断任务
            log.warn("主管研判失败，转入降级，taskId={}，reason={}", taskId, e.getMessage());
            degradeReasons.add(e.getErrorCode() == ErrorCode.BUDGET_EXCEEDED
                    ? REASON_BUDGET_EXCEEDED : REASON_SUPERVISOR_FAILED);
            parsed = degradeAssembler.assemble(company, views, debate, priceRange, degradeReasons);
        }
        //降级时结论固定为待定
        boolean degraded = !degradeReasons.isEmpty();
        if (degraded && parsed.conclusion() != Conclusion.GRAY) {
            parsed = new ParsedReport(parsed.markdown(), Conclusion.GRAY, parsed.mirrorTest(), parsed.keyTension());
        }
        //落库并推送
        completeTask(taskId, session, company, parsed, priceRange, views, debate, budget, degraded,
                degradeReasons);
    }


    /**
     * 拼装历史参考与错误提醒，作为主管的附加输入。
     *
     * @param company 公司数据
     * @param views   四个视角结果
     * @return 附加文本，没有参考时返回 null
     */
    private String buildKnowledgeBlock(CompanyData company, List<PerspectiveVO> views) {
        try {
            String query = company.getName() + " " + company.getIndustry() + " "
                    + views.stream().map(PerspectiveVO::claim).collect(java.util.stream.Collectors.joining(" "));
            BigDecimal price = company.getQuote() == null ? null : company.getQuote().getPrice();
            List<String> references = knowledgeService.recallReferences(company.getIndustry(),
                    company.getCode(), null, price, query);
            List<String> errors = knowledgeService.recallErrorHints(company.getIndustry());
            if (references.isEmpty() && errors.isEmpty()) {
                return null;
            }
            StringBuilder builder = new StringBuilder();
            if (!references.isEmpty()) {
                builder.append("历史参考（同行业过往结论，仅供对照，不得直接引用，也不得作为评分依据）：\n");
                references.forEach(item -> builder.append("- ").append(item).append("\n"));
            }
            if (!errors.isEmpty()) {
                builder.append("\n错误提醒（同行业曾出现的数值问题，不要重复）：\n");
                errors.forEach(item -> builder.append("- ").append(item).append("\n"));
            }
            return builder.toString();
        } catch (RuntimeException e) {
            log.warn("知识召回失败，taskId 未知，reason={}", e.getMessage());
            return null;
        }
    }

    /**
     * 报告落库并推送终态。
     *
     * @param taskId        任务主键
     * @param session       SSE 会话
     * @param parsed        解析后的报告
     * @param priceRange    价格区间
     * @param views         视角结果
     * @param debate        辩论结果
     * @param budget        任务预算
     * @param degraded      是否降级
     * @param degradeReasons 降级原因
     */
    private void completeTask(Long taskId, SseSession session, CompanyData company, ParsedReport parsed,
                              PriceRange priceRange, List<PerspectiveVO> views, DebateVO debate,
                              TaskBudget budget, boolean degraded, List<String> degradeReasons) {
        //组装报告
        int tokenUsed = currentTokenUsed(taskId) + budget.used();
        ReportVO report = new ReportVO(parsed.conclusion(), parsed.conclusion().getDisplayName(),
                parsed.markdown(), parsed.mirrorTest(), parsed.keyTension(), priceRange, views, debate,
                tokenUsed, degraded, List.copyOf(degradeReasons), DISCLAIMER,
                LocalDateTime.now().format(TIME_FORMATTER));
        //落库
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        task.setReportJson(jsonCodec.toJson(report));
        task.setReportMd(parsed.markdown());
        task.setFinalConclusion(parsed.conclusion());
        task.setStatus(TaskStatus.COMPLETED);
        task.setTokenUsed(tokenUsed);
        task.setDegraded(degraded);
        task.setDegradeReasons(degraded ? String.join(",", degradeReasons) : null);
        task.setFinishTime(LocalDateTime.now());
        task.setErrorCode(null);
        task.setErrorMsg(null);
        analysisTaskMapper.updateById(task);
        //写入知识库，失败不影响主流程
        if (!degraded) {
            knowledgeService.rememberReport(taskId, company, report, parsed.markdown());
        }
        //推送报告与终态
        session.send(SseEventType.REPORT, report);
        session.send(SseEventType.STAGE, stageEvent(taskId, TaskStatus.COMPLETED));
        session.send(SseEventType.DONE, new DoneEvent(taskId, TaskStatus.COMPLETED.name(),
                TaskStatus.COMPLETED.getDisplayName(), tokenUsed,
                java.time.Duration.between(task.getCreateTime(), LocalDateTime.now()).toMillis()));
        session.complete();
        log.info("报告生成完成，taskId={}，conclusion={}，degraded={}，reasons={}，tokens={}",
                taskId, parsed.conclusion(), degraded, degradeReasons, tokenUsed);
    }

    /**
     * 数值校验未通过时要求主管重写一次。
     *
     * @param taskId     任务主键
     * @param company    公司数据
     * @param views      四个视角结果
     * @param debate     辩论结果
     * @param priceRange 价格区间
     * @param budget     任务预算
     * @param parsed     首次解析结果
     * @param validation 首次校验结果
     * @param reasons    降级原因收集
     * @return 修正后的解析结果
     */
    private ParsedReport repairReport(Long taskId, CompanyData company, List<PerspectiveVO> views,
                                      DebateVO debate, PriceRange priceRange, TaskBudget budget,
                                      ParsedReport parsed, ValidationResult validation, List<String> reasons) {
        //拼接修正指令，只带前三条无来源数字
        String hint = "修正要求：报告中以下数字在给定数据里找不到来源，请删除或改用给定数值："
                + String.join("；", validation.violations().stream().limit(3).toList());
        try {
            String repaired = supervisorExecutor.synthesize(company, views, debate, priceRange, budget,
                    text -> { }, hint);
            ParsedReport candidate = supervisorOutputParser.parse(repaired);
            ValidationResult recheck = reportValidator.validate(candidate.markdown(), company, views, debate, priceRange);
            if (!recheck.passed()) {
                reasons.add(REASON_NUMERIC_MISMATCH);
                knowledgeService.rememberNumericError(taskId, company, recheck.violations());
            }
            return candidate;
        } catch (BizException e) {
            log.warn("报告修正失败，taskId={}，reason={}", taskId, e.getMessage());
            reasons.add(REASON_NUMERIC_MISMATCH);
            return parsed;
        }
    }

    /**
     * 读取任务已记账的用量。
     *
     * @param taskId 任务主键
     * @return 已用量
     */
    private int currentTokenUsed(Long taskId) {
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        return task == null || task.getTokenUsed() == null ? 0 : task.getTokenUsed();
    }

    /**
     * 更新任务状态。
     *
     * @param taskId 任务主键
     * @param status 目标状态
     */
    private void updateStatus(Long taskId, TaskStatus status) {
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task != null) {
            task.setStatus(status);
            analysisTaskMapper.updateById(task);
        }
    }

    /**
     * 推送单个视角的完成事件。
     *
     * @param session     SSE 会话
     * @param taskId      任务主键
     * @param perspective 分析视角
     * @param result      视角结果
     * @param error       异常
     */
    private void pushPerspective(SseSession session, Long taskId, PerspectiveType perspective,
                                 PerspectiveVO result, Throwable error) {
        //失败视角推送带原因的占位事件
        if (error != null) {
            String reason = error.getCause() == null ? error.getMessage() : error.getCause().getMessage();
            log.warn("视角执行失败，taskId={}，perspective={}，reason={}", taskId, perspective, reason);
            session.send(SseEventType.PERSPECTIVE_DONE, new PerspectiveDoneEvent(taskId, perspective.name(),
                    perspective.getDisplayName(), null, null, List.of(), null, 0, 0, true,
                    StringUtils.abbreviate(StringUtils.defaultString(reason), ERROR_MAX_LENGTH)));
            return;
        }
        //成功视角推送完整结果
        session.send(SseEventType.PERSPECTIVE_DONE, new PerspectiveDoneEvent(taskId, result.perspective(),
                result.name(), result.score(), result.claim(), result.arguments(), result.blindSpot(),
                result.tokenUsed(), result.elapsedMs(), false, null));
    }

    /**
     * 任务失败处理。
     *
     * @param taskId  任务主键
     * @param session SSE 会话
     * @param code    错误码
     * @param message 错误说明
     * @param budget  任务预算，失败前已发生的调用
     */
    private void fail(Long taskId, SseSession session, ErrorCode code, String message, TaskBudget budget) {
        //落库失败状态，已发生的调用照实记账
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task != null) {
            int consumed = budget == null ? 0 : budget.used();
            task.setStatus(TaskStatus.FAILED);
            task.setTokenUsed((task.getTokenUsed() == null ? 0 : task.getTokenUsed()) + consumed);
            task.setErrorCode(code.name());
            task.setErrorMsg(message);
            task.setFinishTime(LocalDateTime.now());
            analysisTaskMapper.updateById(task);
        }
        //推送错误并结束
        session.send(SseEventType.ERROR, new ErrorEvent(taskId, code.name(), message));
        session.complete();
        log.error("流水线失败，taskId={}，code={}，message={}", taskId, code, message);
    }

    /**
     * 构造阶段事件。
     *
     * @param taskId 任务主键
     * @param status 任务状态
     * @return 阶段事件
     */
    private StageEvent stageEvent(Long taskId, TaskStatus status) {
        return new StageEvent(taskId, status.name(), status.getDisplayName(), status.getProgress());
    }
}
