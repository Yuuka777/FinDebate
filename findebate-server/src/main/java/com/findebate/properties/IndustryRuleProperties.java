package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 行业规则，对应 findebate.industry-rules。
 *
 * <p>规则是财务口径的常识约束，按数据源里的 industry 精确匹配，不走向量检索。
 * 配置使用列表而不是 Map，因为 Spring 的配置名不支持中文字符作为键。</p>
 */
@Data
@ConfigurationProperties(prefix = "findebate")
public class IndustryRuleProperties {

    /**
     * 行业规则列表
     */
    private List<IndustryRule> industryRules = new ArrayList<>();

    /**
     * 读取指定行业的规则。
     *
     * @param industry 行业名
     * @return 规则列表，没有配置时返回空列表
     */
    public List<String> rulesOf(String industry) {
        if (industry == null || industry.isBlank()) {
            return List.of();
        }
        return industryRules.stream()
                .filter(rule -> industry.equals(rule.getIndustry()))
                .findFirst()
                .map(IndustryRule::getTexts)
                .orElse(List.of());
    }

    /**
     * 单个行业的规则。
     */
    @Data
    public static class IndustryRule {

        /**
         * 行业名，与数据源 industry 完全一致
         */
        private String industry;

        /**
         * 规则文本
         */
        private List<String> texts = new ArrayList<>();
    }
}
