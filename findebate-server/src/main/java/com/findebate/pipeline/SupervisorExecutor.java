package com.findebate.pipeline;

import com.findebate.agent.PromptLoader;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.Stage;
import com.findebate.common.exception.BizException;
import com.findebate.datasource.CompanyData;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TokenBudgetGuard;
import com.findebate.llm.LlmCallRecorder;
import com.findebate.llm.TaskChatModelFactory;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.PriceRange;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * 主管研判执行器，逐块推送正文。
 */
@Slf4j
@Component
public class SupervisorExecutor {

    /**
     * 等待流结束的最长时间（秒）。
     */
    private static final long WAIT_TIMEOUT_SECONDS = 180L;

    /**
     * 主管预期输出 Token。
     */
    private static final int SUPERVISOR_OUTPUT_TOKENS = 1500;

    @Resource
    private TaskChatModelFactory chatModelFactory;
    @Resource
    private PromptLoader promptLoader;
    @Resource
    private TokenBudgetGuard budgetGuard;
    @Resource
    private BudgetProperties budgetProperties;
    @Resource
    private LlmCallRecorder llmCallRecorder;

    /**
     * 执行主管研判。
     *
     * @param company    公司数据
     * @param views      四个视角结果
     * @param debate     辩论结果，未触发时为空
     * @param priceRange 服务端价格区间
     * @param budget     任务预算
     * @param onDelta    正文增量回调
     * @return 完整输出文本
     */
    public String synthesize(CompanyData company, List<PerspectiveVO> views, DebateVO debate,
                             PriceRange priceRange, TaskBudget budget, Consumer<String> onDelta) {
        return synthesize(company, views, debate, priceRange, budget, onDelta, null);
    }

    /**
     * 执行主管研判，支持附加修正指令。
     *
     * @param company          公司数据
     * @param views            四个视角结果
     * @param debate           辩论结果
     * @param priceRange       价格区间
     * @param budget           任务预算
     * @param onDelta          正文增量回调
     * @param extraInstruction 追加指令，为空时不追加
     * @return 完整输出文本
     */
    public String synthesize(CompanyData company, List<PerspectiveVO> views, DebateVO debate,
                             PriceRange priceRange, TaskBudget budget, Consumer<String> onDelta,
                             String extraInstruction) {
        //组装输入
        String input = buildInput(company, views, debate, priceRange, extraInstruction);
        //调用前预算预检
        int inputTokens = budgetGuard.estimateInput(promptLoader.supervisorPrompt() + input);
        if (!budgetGuard.allowStage(budget, Stage.SYNTHESIZE,
                budgetProperties.getSynthesizeTotalTokens(), inputTokens, SUPERVISOR_OUTPUT_TOKENS)) {
            throw new BizException(ErrorCode.BUDGET_EXCEEDED, "综合阶段预算不足");
        }
        //创建流式模型与等待句柄
        StreamingChatModel model = chatModelFactory.supervisorStreamModel();
        CompletableFuture<String> completion = new CompletableFuture<>();
        StringBuilder collected = new StringBuilder();
        long startedAt = System.currentTimeMillis();
        //发起流式调用
        model.chat(ChatRequest.builder()
                .messages(List.of(SystemMessage.from(promptLoader.supervisorPrompt()), UserMessage.from(input)))
                .build(), new StreamingChatResponseHandler() {
            @Override
            public void onPartialResponse(String partial) {
                //累积并推送增量
                collected.append(partial);
                onDelta.accept(partial);
            }

            @Override
            public void onCompleteResponse(ChatResponse response) {
                //流结束时记账并交付完整文本
                if (response != null && response.tokenUsage() != null) {
                    budget.add(Stage.SYNTHESIZE, response.tokenUsage());
                    llmCallRecorder.record(budget, Stage.SYNTHESIZE, "SUPERVISOR",
                            response.tokenUsage(), System.currentTimeMillis() - startedAt);
                }
                completion.complete(collected.toString());
            }

            @Override
            public void onError(Throwable error) {
                completion.completeExceptionally(error);
            }
        });
        //等待流结束
        try {
            return completion.get(WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "主管研判被中断");
        } catch (TimeoutException | ExecutionException e) {
            log.error("主管研判失败，reason={}", e.getMessage());
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "主管研判失败");
        }
    }

    /**
     * 组装主管输入。
     *
     * @param company    公司数据
     * @param views      四个视角结果
     * @param debate     辩论结果
     * @param priceRange 价格区间
     * @return 输入文本
     */
    private String buildInput(CompanyData company, List<PerspectiveVO> views, DebateVO debate,
                              PriceRange priceRange, String extraInstruction) {
        StringBuilder builder = new StringBuilder();
        //公司与视角结论
        builder.append("目标公司：").append(company.getName())
                .append("（").append(company.getCode()).append("）\n\n四个视角：\n");
        for (PerspectiveVO view : views) {
            builder.append("- ").append(view.name()).append(" ").append(view.score())
                    .append("：").append(view.claim()).append("\n");
            for (String argument : view.arguments()) {
                builder.append("  · ").append(argument).append("\n");
            }
        }
        //辩论材料
        builder.append("\n辩论：");
        if (debate == null || !debate.triggered()) {
            builder.append("未触发（各视角没有方向性分歧）\n");
        } else {
            builder.append("\n焦点：").append(debate.focus()).append("\n多方：\n");
            for (String argument : debate.bullArgs()) {
                builder.append("  · ").append(argument).append("\n");
            }
            builder.append("空方：\n");
            for (String argument : debate.bearArgs()) {
                builder.append("  · ").append(argument).append("\n");
            }
        }
        //服务端价格区间
        builder.append("\n服务端价格区间（只能引用，不得改写）：保守 ")
                .append(priceRange.conservative()).append(" 元，稳健 ")
                .append(priceRange.balanced()).append(" 元，激进 ")
                .append(priceRange.aggressive()).append(" 元；依据：")
                .append(priceRange.basis()).append("\n");
        builder.append("\n请按系统要求输出报告。");
        //追加修正指令
        if (extraInstruction != null && !extraInstruction.isBlank()) {
            builder.append("\n\n").append(extraInstruction);
        }
        return builder.toString();
    }
}
