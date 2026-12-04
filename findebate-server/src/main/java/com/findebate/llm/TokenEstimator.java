package com.findebate.llm;

import com.findebate.properties.BudgetProperties;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 调用前的 Token 估算，只用于准入判断。
 */
@Component
public class TokenEstimator {

    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 按字符数估算 Token。
     *
     * @param text 文本
     * @return 估算 Token 数
     */
    public int estimate(String text) {
        if (StringUtils.isEmpty(text)) {
            return 0;
        }
        return (int) Math.ceil(text.length() * budgetProperties.getEstimateRatio());
    }
}
