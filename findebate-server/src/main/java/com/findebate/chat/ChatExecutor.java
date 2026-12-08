package com.findebate.chat;

import com.findebate.agent.PromptLoader;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.Stage;
import com.findebate.common.exception.BizException;
import com.findebate.llm.LlmCallRecorder;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TaskChatModelFactory;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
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

    /**
     * 摘要块前缀。
     */
    private static final String SUMMARY_HEAD = "【历史摘要】\n";

    /**
     * 压缩指令，作为本轮问题追加在末尾。
     */
    private static final String COMPRESS_INSTRUCTION = """
            【压缩指令】
            以上是本会话从开始到现在的全部往来。请把除最近 3 轮之外的内容压缩成一段不超过 800 字的会话摘要，直接输出摘要正文。
            要求：
            1. 记录用户问过什么、助手给过的结论口径、引用过哪些报告、哪些问题尚未解决；
            2. 不抄录材料块里的数字与原文，材料始终可查；
            3. 不调用任何工具，不输出标题、编号说明或对本次操作的解释；
            4. 只输出摘要正文。""";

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
     * @param material     报告材料块
     * @param summary      历史摘要，没有时为 null
     * @param question     用户问题
     * @param ledgerTaskId 台账关联的任务主键，取第一份引用报告
     * @param options      生成参数
     * @param onDelta      正文增量回调
     * @return 完整回答
     */
    public String chat(List<ChatMessage> history, String material, String summary, String question,
                       Long ledgerTaskId, GenerationOptions options, Consumer<String> onDelta) {
        StreamingChatModel model = chatModelFactory.chatStreamModel(options);
        ChatRequest request = ChatRequest.builder()
                .messages(buildMessages(history, material, summary, question))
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
        String reply;
        try {
            reply = completion.get(WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "对话生成失败：" + e.getMessage());
        }
        if (StringUtils.isBlank(reply)) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "对话生成失败：回答为空");
        }
        return reply;
    }

    /**
     * 把历史压成摘要，复用当前请求的完整前缀，只在末尾追加压缩指令。
     *
     * @param history      待压缩的历史消息，按时间升序
     * @param material     报告材料块
     * @param summary      已有的历史摘要，没有时为 null
     * @param ledgerTaskId 台账关联的任务主键
     * @return 新的摘要正文
     */
    public String compress(List<ChatMessage> history, String material, String summary, Long ledgerTaskId) {
        ChatModel model = chatModelFactory.chatCompressModel();
        long startedAt = System.currentTimeMillis();
        ChatResponse response = model.chat(buildMessages(history, material, summary, COMPRESS_INSTRUCTION));
        //记录台账，失败只打日志
        try {
            if (response != null && response.tokenUsage() != null) {
                llmCallRecorder.record(new TaskBudget(ledgerTaskId, budgetProperties), Stage.CHAT,
                        "COMPRESS", response.tokenUsage(), System.currentTimeMillis() - startedAt);
            }
        } catch (RuntimeException e) {
            log.warn("压缩台账写入失败，reason={}", e.getMessage());
        }
        return response == null || response.aiMessage() == null ? "" : response.aiMessage().text();
    }

    /**
     * 按固定顺序组装消息：系统提示、材料块、历史摘要、历史消息、当前问题。
     *
     * @param history  历史消息
     * @param material 报告材料块
     * @param summary  历史摘要，没有时为 null
     * @param question 当前问题
     * @return 消息列表
     */
    private List<ChatMessage> buildMessages(List<ChatMessage> history, String material, String summary,
                                           String question) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(SystemMessage.from(promptLoader.chatPrompt()));
        //材料块位置固定，每轮字节一致
        if (StringUtils.isNotBlank(material)) {
            messages.add(UserMessage.from(material));
        }
        //摘要只在压缩后出现，同样固定位置
        if (StringUtils.isNotBlank(summary)) {
            messages.add(UserMessage.from(SUMMARY_HEAD + summary));
        }
        //记忆里只有用户与助手消息，直接按原顺序放入
        messages.addAll(history);
        messages.add(UserMessage.from(question));
        return messages;
    }
}
