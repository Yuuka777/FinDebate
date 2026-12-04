package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 历史报告向量检索参数，对应 findebate.vector。
 */
@Data
@ConfigurationProperties(prefix = "findebate.vector")
public class VectorProperties {

    /**
     * 是否启用向量检索
     */
    private boolean enabled;

    /**
     * 向量库索引名
     */
    private String indexName;

    /**
     * 向量模型接口地址
     */
    private String embeddingBaseUrl;

    /**
     * 向量模型密钥，只写在 application-dev.yml
     */
    private String embeddingApiKey;

    /**
     * 向量模型名称
     */
    private String embeddingModel;

    /**
     * 向量维度
     */
    private int embeddingDimension;
}
