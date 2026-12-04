package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * 模型连接与调用参数，对应 findebate.llm。
 */
@Data
@ConfigurationProperties(prefix = "findebate.llm")
public class LlmProperties {

    /**
     * OpenAI 兼容接口地址
     */
    private String baseUrl;

    /**
     * 接口密钥，只写在 application-dev.yml
     */
    private String apiKey;

    /**
     * 模型名称
     */
    private String modelName;

    /**
     * 是否打印请求报文
     */
    private boolean logRequests;

    /**
     * 是否打印响应报文
     */
    private boolean logResponses;

    /**
     * 单次调用超时时间（秒）
     */
    private int timeoutSeconds;

    /**
     * 调用失败重试次数
     */
    private int maxRetries;

    /**
     * 各 Agent 的温度，键为 Agent 标识
     */
    private Map<String, Double> temperature;

    /**
     * 透传给接口的额外请求参数，如关闭思考模式
     */
    private Map<String, Object> customParameters;
}
