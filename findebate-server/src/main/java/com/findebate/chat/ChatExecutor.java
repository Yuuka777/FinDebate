package com.findebate.chat;

import com.findebate.agent.PromptLoader;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.Stage;
import com.findebate.common.exception.BizException;
import com.findebate.llm.LlmCallRecorder;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TaskChatModelFactory;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 对话执行器：组装系统提示、历史与材料，流式输出。
 */
@Slf4j
@Component
public class ChatExecutor {

    /**
     * 等待模型结束的最长时间。
     */
    private static final long WAIT_TIMEOUT_SECONDS = 180L;

    @Resource
    private PromptLoader promptLoader;
    @Resource
    private TaskChatModelFactory chatModelFactory;
    @Resource
    private LlmCallRecorder llmCallRecorder;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 执行一轮问答。
     *
     * @param history      最近的历史消息，按时间升序
     * @param material     报告材料
     * @param question     用户问题
     * @param ledgerTaskId 台账关联的任务主键，取第一份引用报告
     * @param onDelta      正文增量回调
     * @return 完整回答
     */
    public String chat(List<com.findebate.model.entity.ChatMessage> history, String material, String question,
                       Long ledgerTaskId, Consumer<String> onDelta) {
        StreamingChatModel model = chatModelFactory.chatStreamModel();
        ChatRequest request = ChatRequest.builder()
                .messages(buildMessages(history, material, question))
                .build();
        CompletableFuture<String> completion = new CompletableFuture<>();
        StringBuilder collected = new StringBuilder();
        long startedAt = System.currentTimeMillis();
        model.chat(request, new StreamingChatResponseHandler() {
            @Override
            public void onPartialResponse(String partial) {
                collected.append(partial);
                if (onDelta != null) {
                    onDelta.accept(partial);
                }
            }

            @Override
            public void onCompleteResponse(ChatResponse response) {
                //记录台账，失败只打日志
                try {
                    if (response != null && response.tokenUsage() != null) {
                        llmCallRecorder.record(new TaskBudget(ledgerTaskId, budgetProperties), Stage.CHAT,
                                "CHAT", response.tokenUsage(), System.currentTimeMillis() - startedAt);
                    }
                } catch (RuntimeException e) {
                    log.warn("对话台账写入失败，reason={}", e.getMessage());
                }
                completion.complete(collected.toString());
            }

            @Override
            public void onError(Throwable error) {
                log.warn("对话模型调用失败，reason={}", error.getMessage());
                completion.completeExceptionally(error);
            }
        });
        try {
            return completion.get(WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "对话生成失败：" + e.getMessage());
        }
    }

    /**
     * 组装消息列表：系统提示 + 历史 + 当前材料与问题。
     *
     * @param history  历史消息
     * @param material 报告材料
     * @param question 当前问题
     * @return 消息列表
     */
    private List<ChatMessage> buildMessages(List<com.findebate.model.entity.ChatMessage> history,
                                            String material, String question) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(SystemMessage.from(promptLoader.chatPrompt()));
        for (com.findebate.model.entity.ChatMessage item : history) {
            if ("assistant".equals(item.getRole())) {
                messages.add(AiMessage.from(item.getContent()));
            } else {
                messages.add(UserMessage.from(item.getContent()));
            }
        }
        messages.add(UserMessage.from("以下是本次所选报告的材料：\n\n" + material
                + "\n\n用户问题：" + question));
        return messages;
    }
}
