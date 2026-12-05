package com.findebate.properties;

import com.findebate.agent.PromptLoader;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.mapper.IndustryRuleMapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 行业规则查询与注入测试。
 */
@SpringBootTest
@Transactional
class IndustryRuleTest {

    @Resource
    private IndustryRuleMapper industryRuleMapper;
    @Resource
    private PromptLoader promptLoader;

    /**
     * 验证银行业规则已入库并可查询。
     */
    @Test
    void shouldLoadBankRulesFromDatabase() {
        List<String> rules = industryRuleMapper.selectTextsByIndustry("银行");
        assertFalse(rules.isEmpty());
        assertTrue(rules.stream().anyMatch(rule -> rule.contains("毛利率")));
    }

    /**
     * 验证未配置的行业返回空列表。
     */
    @Test
    void shouldReturnEmptyForUnknownIndustry() {
        assertTrue(industryRuleMapper.selectTextsByIndustry("未知行业").isEmpty());
        assertTrue(industryRuleMapper.selectTextsByIndustry(null).isEmpty());
    }

    /**
     * 验证提示词追加了行业约束。
     */
    @Test
    void shouldAppendRulesToPrompt() {
        String prompt = promptLoader.perspectivePrompt(PerspectiveType.VALUATION, "招商银行", "600036", "银行");
        assertTrue(prompt.contains("行业约束"));
        assertTrue(prompt.contains("禁止讨论毛利率高低"));
    }

    /**
     * 验证未配置行业不追加约束段。
     */
    @Test
    void shouldSkipAppendForUnknownIndustry() {
        String prompt = promptLoader.perspectivePrompt(PerspectiveType.VALUATION, "某公司", "999999", "未知行业");
        assertFalse(prompt.contains("行业约束"));
    }
}
