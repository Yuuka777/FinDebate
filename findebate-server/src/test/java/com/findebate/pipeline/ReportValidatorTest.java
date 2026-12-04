package com.findebate.pipeline;

import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.PriceRange;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 报告数值校验测试，使用真实数据源作为真值层。
 */
@SpringBootTest
class ReportValidatorTest {

    @Resource
    private ReportValidator validator;
    @Resource
    private CompanyRepository companyRepository;

    private CompanyData company;
    private List<PerspectiveVO> views;
    private PriceRange priceRange;

    /**
     * 准备茅台的真实数据与视角结果。
     */
    @BeforeEach
    void setUp() {
        company = companyRepository.find("600519");
        views = List.of(new PerspectiveVO("BUSINESS", "商业模式", new BigDecimal("4.2"), "护城河稳固",
                List.of("毛利率 91.93%，市盈率 18.57 倍"), "渠道库存", 1000, 1000));
        priceRange = new PriceRange(new BigDecimal("2059.20"), new BigDecimal("1702.27"),
                new BigDecimal("1455.17"), "CNY", "2024A EPS 68.64 × PE 21.2/24.8/30.0");
    }

    /**
     * 验证来源内数字通过，年份与评分被忽略。
     */
    @Test
    void shouldPassWhenNumbersInPool() {
        ValidationResult result = validator.validate(
                "## 判断\n2024 年毛利率 91.93%，PE 18.57 倍，保守档 1455.17 元。评分 4 分。",
                company, views, null, priceRange);
        assertTrue(result.passed(), result.violations().toString());
    }

    /**
     * 验证只在数据源出现、视角没提的数字也能通过。
     */
    @Test
    void shouldPassDataSourceOnlyNumbers() {
        BigDecimal firstYearRevenue = company.getAnnual().getFirst().getRevenueYi();
        ValidationResult result = validator.validate(
                "2022 年营收 " + firstYearRevenue.toPlainString() + " 亿元，毛利率 91.93%。",
                company, views, null, priceRange);
        assertTrue(result.passed(), result.violations().toString());
    }

    /**
     * 验证报告引用的视角评分不算无来源。
     */
    @Test
    void shouldAcceptPerspectiveScores() {
        ValidationResult result = validator.validate(
                "商业模式 4.2 分，估值 3.4 分，结论待定。", company, views, null, priceRange);
        assertTrue(result.passed(), result.violations().toString());
    }

    /**
     * 验证容差内的四舍五入不报错。
     */
    @Test
    void shouldTolerateRounding() {
        ValidationResult result = validator.validate("毛利率 91.9%，PE 18.6 倍", company, views, null, priceRange);
        assertTrue(result.passed(), result.violations().toString());
    }

    /**
     * 验证编造数字超过阈值时失败。
     */
    @Test
    void shouldFailWhenTooManyUnknownNumbers() {
        ValidationResult result = validator.validate(
                "毛利率 12345.67%，PE 98765.43 倍，目标价 44444.44 元，增速 77777.77%，负债率 33333.33%，市值 22222.22 亿",
                company, views, null, priceRange);
        assertFalse(result.passed());
        assertTrue(result.violations().size() >= 4, result.violations().toString());
    }
}
