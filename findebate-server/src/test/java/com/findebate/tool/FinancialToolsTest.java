package com.findebate.tool;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.datasource.CompanyRepository;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 财务工具测试，数值与数据源逐项核对。
 */
@SpringBootTest
class FinancialToolsTest {

    /**
     * 测试用股票代码。
     */
    private static final String MAOTAI = "600519";

    /**
     * 银行代码，用于验证毛利率不适用的分支。
     */
    private static final String BANK = "000001";

    @Resource
    private CompanyRepository companyRepository;
    @Resource
    private ToolSupport toolSupport;

    /**
     * 验证估值指标计算。
     */
    @Test
    void shouldComputeValuation() {
        String json = tools().getValuation(MAOTAI);
        assertTrue(json.contains("18.57"), json);
        assertTrue(json.contains("6.84"), json);
        assertTrue(json.contains("15936.13"), json);
        assertTrue(json.contains("5.80"), json);
    }

    /**
     * 验证复合增长率计算。
     */
    @Test
    void shouldComputeGrowth() {
        String json = tools().getGrowthMetrics(MAOTAI);
        assertTrue(json.contains("17.35"), json);
        assertTrue(json.contains("增速"), json);
    }

    /**
     * 验证现金流质量与风险指标。
     */
    @Test
    void shouldComputeCashFlowAndRisk() {
        FinancialTools tools = tools();
        String cashFlow = tools.getCashFlowQuality(MAOTAI);
        assertTrue(cashFlow.contains("现金流/净利"), cashFlow);
        String risk = tools.getRiskMetrics(BANK);
        assertTrue(risk.contains("资产负债率"), risk);
        assertTrue(risk.contains("不适用"), risk);
    }

    /**
     * 验证目标价换算与参数校验。
     */
    @Test
    void shouldComputePriceRange() {
        FinancialTools tools = tools();
        String json = tools.getPriceRangeByPe(MAOTAI, 21.2, 24.8, 30.0);
        assertTrue(json.contains("1455.17"), json);
        assertTrue(json.contains("1702.27"), json);
        String invalid = tools.getPriceRangeByPe(MAOTAI, 0, 20, 30);
        assertTrue(invalid.contains("市盈率需在"), invalid);
    }

    /**
     * 验证同业对比的指标键校验。
     */
    @Test
    void shouldRejectUnknownMetric() {
        String json = tools().getPeerComparison(MAOTAI, "unknown_metric");
        assertTrue(json.contains("不支持的指标"), json);
    }

    /**
     * 验证超出工具调用配额后返回提示。
     */
    @Test
    void shouldRejectCallBeyondLimit() {
        FinancialTools tools = tools();
        //用满全部配额
        for (int index = 0; index < 8; index++) {
            tools.getValuation(MAOTAI);
        }
        //第 9 次被拒绝
        String exceeded = tools.getValuation(MAOTAI);
        assertTrue(exceeded.contains("TOOL_LIMIT_REACHED"), exceeded);
    }

    /**
     * 验证年度数据条数与未收录代码提示。
     */
    @Test
    void shouldLimitAnnualYearsAndRejectUnknownCode() {
        FinancialTools tools = tools();
        String oneYear = tools.getAnnualFinancials(MAOTAI, 1);
        assertTrue(oneYear.contains("2024"), oneYear);
        assertTrue(!oneYear.contains("2023"), oneYear);
        String unknown = tools.getRiskMetrics("999999");
        assertTrue(unknown.contains("未收录代码"), unknown);
    }

    /**
     * 创建带独立会话的工具集。
     *
     * @return 工具集
     */
    private FinancialTools tools() {
        return new FinancialTools(companyRepository, toolSupport,
                new PerspectiveToolSession(PerspectiveType.VALUATION));
    }
}
