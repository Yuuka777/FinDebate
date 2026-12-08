package com.findebate.llm;

import com.findebate.common.enums.DebateSide;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.Stage;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.properties.LlmProperties;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 按阶段创建模型实例，每个实例绑定本次任务的预算监听器。
 */
@Component
public class TaskChatModelFactory {

    /**
     * 视角温度缺省值。
     */
    private static final double DEFAULT_RESEARCH_TEMPERATURE = 0.7;

    /**
     * 辩论温度缺省值。
     */
    private static final double DEFAULT_DEBATE_TEMPERATURE = 0.8;

    /**
     * 综合研判温度缺省值。
     */
    private static final double DEFAULT_SUPERVISOR_TEMPERATURE = 0.2;

    /**
     * 历史摘要的输出上限。
     */
    private static final int CHAT_COMPRESS_MAX_TOKENS = 900;

    /**
     * 思考开关的透传键。
     */
    private static final String ENABLE_THINKING_KEY = "enable_thinking";

    /**
     * 返回格式的透传键。
     */
    private static final String RESPONSE_FORMAT_KEY = "response_format";

    /**
     * 视角输出的结构约束。
     */
    private static final Map<String, Object> PERSPECTIVE_FORMAT = schemaFormat("perspective", Map.of(
            "type", "object",
            "properties", Map.of(
                    "score", Map.of("type", "number"),
                    "claim", Map.of("type", "string"),
                    "arguments", Map.of("type", "array", "items", Map.of("type", "string")),
                    "blindSpot", Map.of("type", "string")),
            "required", List.of("score", "claim", "arguments", "blindSpot"),
            "additionalProperties", false));

    /**
     * 辩论输出的结构约束。
     */
    private static final Map<String, Object> DEBATE_FORMAT = schemaFormat("debate", Map.of(
            "type", "object",
            "properties", Map.of("args", Map.of("type", "array", "items", Map.of("type", "string"))),
            "required", List.of("args"),
            "additionalProperties", false));

    /**
     * 对话解读的温度。
     */
    private static final double CHAT_TEMPERATURE = 0.3;

    @Resource
    private LlmProperties llmProperties;
    @Resource
    private LlmCallRecorder llmCallRecorder;

    /**
     * 创建视角研究模型。
     *
     * @param budget      任务预算
     * @param perspective 分析视角
     * @param options     生成参数
     * @return 模型实例
     */
    public ChatModel researchModel(TaskBudget budget, PerspectiveType perspective, GenerationOptions options) {
        String key = configKey(perspective);
        return build(budget, Stage.RESEARCH, perspective.name(),
                temperature(key, DEFAULT_RESEARCH_TEMPERATURE), options.researchTokens(),
                options.thinking());
    }

    /**
     * 创建辩论模型。
     *
     * @param budget  任务预算
     * @param side    辩论立场
     * @param options 生成参数
     * @return 模型实例
     */
    public ChatModel debateModel(TaskBudget budget, DebateSide side, GenerationOptions options) {
        return build(budget, Stage.DEBATE, side.name(),
                temperature("debate", DEFAULT_DEBATE_TEMPERATURE), options.debateTokens(),
                options.thinking());
    }

    /**
     * 创建综合研判模型。
     *
     * @param budget  任务预算
     * @param options 生成参数
     * @return 模型实例
     */
    public ChatModel supervisorModel(TaskBudget budget, GenerationOptions options) {
        return build(budget, Stage.SYNTHESIZE, "SUPERVISOR",
                temperature("supervisor", DEFAULT_SUPERVISOR_TEMPERATURE), options.supervisorTokens(),
                options.thinking());
    }

    /**
     * 创建主管流式模型，用量在流结束时由调用方记账。
     *
     * @param options 生成参数
     * @return 流式模型
     */
    public StreamingChatModel supervisorStreamModel(GenerationOptions options) {
        return OpenAiStreamingChatModel.builder()
                .baseUrl(llmProperties.getBaseUrl())
                .apiKey(llmProperties.getApiKey())
                .modelName(llmProperties.getModelName())
                .temperature(temperature("supervisor", DEFAULT_SUPERVISOR_TEMPERATURE))
                .maxTokens(options.supervisorTokens())
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .logRequests(llmProperties.isLogRequests())
                .logResponses(llmProperties.isLogResponses())
                .customParameters(customParameters(options.thinking(), null))
                .build();
    }

    /**
     * 创建标题生成模型，短输出、低温度。
     *
     * @return 模型
     */
    public dev.langchain4j.model.chat.ChatModel titleModel() {
        return OpenAiChatModel.builder()
                .baseUrl(llmProperties.getBaseUrl())
                .apiKey(llmProperties.getApiKey())
                .modelName(llmProperties.getModelName())
                .temperature(0.2)
                .maxTokens(64)
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .logRequests(llmProperties.isLogRequests())
                .logResponses(llmProperties.isLogResponses())
                .customParameters(customParameters(false, null))
                .build();
    }

    /**
     * 创建对话解读流式模型，温度适中、输出较短。
     *
     * @param options 生成参数
     * @return 流式模型
     */
    public StreamingChatModel chatStreamModel(GenerationOptions options) {
        return OpenAiStreamingChatModel.builder()
                .baseUrl(llmProperties.getBaseUrl())
                .apiKey(llmProperties.getApiKey())
                .modelName(llmProperties.getModelName())
                .temperature(CHAT_TEMPERATURE)
                .maxTokens(options.chatTokens())
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .logRequests(llmProperties.isLogRequests())
                .logResponses(llmProperties.isLogResponses())
                .customParameters(customParameters(options.thinking(), null))
                .build();
    }

    /**
     * 创建历史摘要模型，一次性返回，不走流式。
     *
     * @return 模型
     */
    public ChatModel chatCompressModel() {
        return OpenAiChatModel.builder()
                .baseUrl(llmProperties.getBaseUrl())
                .apiKey(llmProperties.getApiKey())
                .modelName(llmProperties.getModelName())
                .temperature(0.2)
                .maxTokens(CHAT_COMPRESS_MAX_TOKENS)
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .maxRetries(llmProperties.getMaxRetries())
                .logRequests(llmProperties.isLogRequests())
                .logResponses(llmProperties.isLogResponses())
                .customParameters(customParameters(false, null))
                .build();
    }

    /**
     * 按配置创建模型实例。
     *
     * @param budget      任务预算
     * @param stage       调用阶段
     * @param agent       Agent 标识
     * @param temperature 温度
     * @param maxTokens   最大输出 Token
     * @param thinking    是否开启思考模式
     * @return 模型实例
     */
    private ChatModel build(TaskBudget budget, Stage stage, String agent, double temperature, int maxTokens,
                            boolean thinking) {
        //视角与辩论按各自的结构定义约束返回格式
        Map<String, Object> format = switch (stage) {
            case RESEARCH -> PERSPECTIVE_FORMAT;
            case DEBATE -> DEBATE_FORMAT;
            default -> null;
        };
        //每次调用都绑定一个新的预算监听器
        TokenUsageListener listener = new TokenUsageListener(budget, stage, agent, llmCallRecorder);
        //按配置创建 OpenAI 兼容模型
        return OpenAiChatModel.builder()
                .baseUrl(llmProperties.getBaseUrl())
                .apiKey(llmProperties.getApiKey())
                .modelName(llmProperties.getModelName())
                .temperature(temperature)
                .maxTokens(maxTokens)
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .maxRetries(llmProperties.getMaxRetries())
                .logRequests(llmProperties.isLogRequests())
                .logResponses(llmProperties.isLogResponses())
                .customParameters(customParameters(thinking, format))
                .listeners(List.of(listener))
                .build();
    }

    /**
     * 读取透传参数，并按本次调用覆盖思考开关与返回格式。
     *
     * @param thinking 是否开启思考模式
     * @param format   返回格式约束，为空时不附加
     * @return 额外请求参数
     */
    private Map<String, Object> customParameters(boolean thinking, Map<String, Object> format) {
        Map<String, Object> source = llmProperties.getCustomParameters();
        Map<String, Object> parameters = source == null ? new HashMap<>() : new HashMap<>(source);
        parameters.put(ENABLE_THINKING_KEY, thinking);
        if (format != null) {
            parameters.put(RESPONSE_FORMAT_KEY, format);
        }
        return parameters;
    }

    /**
     * 构造结构化输出的返回格式。
     *
     * @param name   结构名称
     * @param schema 字段定义
     * @return 返回格式
     */
    private static Map<String, Object> schemaFormat(String name, Map<String, Object> schema) {
        return Map.of("type", "json_schema", "json_schema",
                Map.of("name", name, "strict", true, "schema", schema));
    }

    /**
     * 读取指定 Agent 的温度配置。
     *
     * @param key      配置键
     * @param fallback 缺省温度
     * @return 温度
     */
    private double temperature(String key, double fallback) {
        Map<String, Double> temperatures = llmProperties.getTemperature();
        if (temperatures == null) {
            return fallback;
        }
        return temperatures.getOrDefault(key, fallback);
    }

    /**
     * 把视角枚举转换为配置键，如 LONG_TERM 转为 long-term。
     *
     * @param perspective 分析视角
     * @return 配置键
     */
    private String configKey(PerspectiveType perspective) {
        return perspective.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
