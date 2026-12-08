package com.findebate.pipeline;

import com.findebate.agent.PerspectiveAgent;
import com.findebate.agent.PerspectiveAgentFactory;
import com.findebate.agent.PerspectiveParser;
import com.findebate.agent.PromptLoader;
import com.findebate.agent.PerspectivePayload;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TokenBudgetGuard;
import com.findebate.llm.TaskChatModelFactory;
import com.findebate.mapper.PerspectiveResultMapper;
import com.findebate.model.entity.PerspectiveResult;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.tool.FinancialTools;
import com.findebate.tool.PerspectiveToolSession;
import com.findebate.tool.ToolSupport;
import dev.langchain4j.model.chat.ChatModel;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 单视角执行器，负责装配、调用、解析与落库。
 */
@Slf4j
@Component
public class PerspectiveExecutor {

    /**
     * 摘要最大字符数。
     */
    private static final int HEADLINE_MAX_LENGTH = 60;

    /**
     * 用户简报内容。
     */
    private static final String BRIEF = "请按系统要求完成分析，只输出 JSON。";

    /**
     * 解析失败后追加的纠正提示。
     */
    private static final String RETRY_HINT = "\n上一次输出无法解析，请只输出一个合法的 JSON 对象，"
            + "字段为 score、claim、arguments、blindSpot。";

    @Resource
    private CompanyRepository companyRepository;
    @Resource
    private ToolSupport toolSupport;
    @Resource
    private TaskChatModelFactory chatModelFactory;
    @Resource
    private PerspectiveAgentFactory agentFactory;
    @Resource
    private PerspectiveParser perspectiveParser;
    @Resource
    private PerspectiveResultMapper perspectiveResultMapper;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private PromptLoader promptLoader;
    @Resource
    private TokenBudgetGuard budgetGuard;

    /**
     * 执行一个视角并落库。
     *
     * @param taskId      任务主键
     * @param company     公司数据
     * @param perspective 分析视角
     * @param budget      任务预算
     * @return 视角结果
     */
    public PerspectiveVO execute(Long taskId, CompanyData company, PerspectiveType perspective, TaskBudget budget) {
        //调用前预算预检
        String systemPrompt = promptLoader.perspectivePrompt(perspective, company.getName(), company.getCode(), company.getIndustry());
        int inputTokens = budgetGuard.estimateWithTools(systemPrompt + BRIEF);
        if (!budgetGuard.allowPerspective(budget, inputTokens,
                budget.options().researchTokens())) {
            throw new BizException(ErrorCode.BUDGET_EXCEEDED, "视角预算不足，跳过：" + perspective.getDisplayName());
        }
        //准备工具会话与工具集
        PerspectiveToolSession session = new PerspectiveToolSession(perspective);
        FinancialTools tools = new FinancialTools(companyRepository, toolSupport, session);
        //装配模型与 Agent
        ChatModel model = chatModelFactory.researchModel(budget, perspective, budget.options());
        PerspectiveAgent agent = agentFactory.create(perspective, model, tools,
                company.getName(), company.getCode(), company.getIndustry());
        //调用模型并计时
        long start = System.currentTimeMillis();
        String raw;
        try {
            raw = agent.analyze(BRIEF);
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "模型调用失败：" + e.getMessage());
        }
        long elapsedMs = System.currentTimeMillis() - start;
        //解析输出，模型偶发格式异常时补一次调用
        PerspectivePayload payload = parseWithRetry(agent, raw, perspective);
        //落库
        save(taskId, perspective, payload, raw, budget.used());
        //记录结果
        log.info("视角分析完成，taskId={}，perspective={}，score={}，tokens={}，elapsedMs={}",
                taskId, perspective, payload.score(), budget.used(), elapsedMs);
        //组装出参
        return new PerspectiveVO(perspective.name(), perspective.getDisplayName(), payload.score(),
                payload.claim(), payload.arguments(), payload.blindSpot(), budget.used(), elapsedMs);
    }

    /**
     * 解析模型输出，格式异常时追加一次纠正调用。
     *
     * @param agent       视角 Agent
     * @param raw         首次输出
     * @param perspective 分析视角
     * @return 解析后的结果
     */
    private PerspectivePayload parseWithRetry(PerspectiveAgent agent, String raw, PerspectiveType perspective) {
        try {
            return perspectiveParser.parse(raw);
        } catch (BizException first) {
            log.warn("视角输出解析失败，重试一次，perspective={}，reason={}", perspective, first.getMessage());
        }
        //补一次调用，提示模型只输出合法结构
        String retryRaw = agent.analyze(BRIEF + RETRY_HINT);
        return perspectiveParser.parse(retryRaw);
    }

    /**
     * 写入视角结果，重复写入时覆盖。
     *
     * @param taskId      任务主键
     * @param perspective 分析视角
     * @param payload     视角结果
     * @param raw         模型原始输出
     * @param tokenUsed   本次消耗 Token
     */
    private void save(Long taskId, PerspectiveType perspective, PerspectivePayload payload,
                      String raw, int tokenUsed) {
        //组装实体，摘要列存主张
        PerspectiveResult result = new PerspectiveResult();
        result.setTaskId(taskId);
        result.setPerspective(perspective);
        result.setScore(payload.score());
        result.setHeadline(StringUtils.abbreviate(payload.claim(), HEADLINE_MAX_LENGTH));
        result.setArguments(jsonCodec.toJson(payload.arguments()));
        result.setBlindSpot(payload.blindSpot());
        result.setRawOutput(raw);
        result.setTokenUsed(tokenUsed);
        //按唯一键覆盖写入
        perspectiveResultMapper.upsert(result);
    }
}
