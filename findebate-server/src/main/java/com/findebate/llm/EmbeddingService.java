package com.findebate.llm;

import com.findebate.properties.VectorProperties;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 文本向量化，失败时由调用方决定是否降级。
 */
@Slf4j
@Component
public class EmbeddingService {

    @Resource
    private VectorProperties vectorProperties;

    /**
     * 懒加载的向量模型。
     */
    private volatile OpenAiEmbeddingModel model;

    /**
     * 判断向量能力是否可用。
     *
     * @return 开关打开且配置齐全时为 true
     */
    public boolean enabled() {
        return vectorProperties.isEnabled()
                && StringUtils.isNotBlank(vectorProperties.getEmbeddingApiKey())
                && StringUtils.isNotBlank(vectorProperties.getEmbeddingModel());
    }

    /**
     * 把文本转成向量。
     *
     * @param text 文本
     * @return 向量，失败返回 null
     */
    public float[] embed(String text) {
        if (!enabled() || StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return model().embed(text).content().vector();
        } catch (RuntimeException e) {
            log.warn("文本向量化失败，reason={}", e.getMessage());
            return null;
        }
    }

    /**
     * 构建向量模型，只初始化一次。
     *
     * @return 向量模型
     */
    private OpenAiEmbeddingModel model() {
        if (model == null) {
            synchronized (this) {
                if (model == null) {
                    model = OpenAiEmbeddingModel.builder()
                            .baseUrl(vectorProperties.getEmbeddingBaseUrl())
                            .apiKey(vectorProperties.getEmbeddingApiKey())
                            .modelName(vectorProperties.getEmbeddingModel())
                            .timeout(Duration.ofSeconds(20))
                            .maxRetries(1)
                            .build();
                }
            }
        }
        return model;
    }
}
