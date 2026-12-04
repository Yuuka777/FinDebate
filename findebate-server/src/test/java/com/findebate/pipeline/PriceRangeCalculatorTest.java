package com.findebate.pipeline;

import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.model.vo.PriceRange;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 价格区间计算测试。
 */
@SpringBootTest
class PriceRangeCalculatorTest {

    @Resource
    private PriceRangeCalculator priceRangeCalculator;
    @Resource
    private CompanyRepository companyRepository;

    /**
     * 验证茅台 68.64 元 EPS 的三档价格。
     */
    @Test
    void shouldCalculateThreeTiers() {
        CompanyData company = companyRepository.find("600519");
        PriceRange range = priceRangeCalculator.calculate(company);

        assertNotNull(range.balanced());
        assertEquals(0, new BigDecimal("1455.17").compareTo(range.conservative()));
        assertEquals(0, new BigDecimal("1702.27").compareTo(range.balanced()));
        assertEquals(0, new BigDecimal("2059.20").compareTo(range.aggressive()));
        assertEquals("CNY", range.currency());
    }
}
