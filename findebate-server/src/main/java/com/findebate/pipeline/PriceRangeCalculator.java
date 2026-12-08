package com.findebate.pipeline;

import com.findebate.datasource.AnnualFinancial;
import com.findebate.datasource.CompanyData;
import com.findebate.model.vo.PriceRange;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 三档价格区间计算，模型只能引用结果。
 */
@Component
public class PriceRangeCalculator {

    /**
     * 保守档市盈率。
     */
    private static final BigDecimal CONSERVATIVE_PE = new BigDecimal("21.2");

    /**
     * 稳健档市盈率。
     */
    private static final BigDecimal BALANCED_PE = new BigDecimal("24.8");

    /**
     * 激进档市盈率。
     */
    private static final BigDecimal AGGRESSIVE_PE = new BigDecimal("30.0");

    /**
     * 币种。
     */
    private static final String CURRENCY = "CNY";

    /**
     * 价格小数位。
     */
    private static final int SCALE = 2;

    /**
     * 依据文本模板。
     */
    private static final String BASIS_TEMPLATE = "%dA EPS %s × PE 21.2/24.8/30.0";

    /**
     * 获取保守档市盈率。
     *
     * @return 市盈率
     */
    public static BigDecimal conservativePe() {
        return CONSERVATIVE_PE;
    }

    /**
     * 获取稳健档市盈率。
     *
     * @return 市盈率
     */
    public static BigDecimal balancedPe() {
        return BALANCED_PE;
    }

    /**
     * 获取激进档市盈率。
     *
     * @return 市盈率
     */
    public static BigDecimal aggressivePe() {
        return AGGRESSIVE_PE;
    }

    /**
     * 按最近年度 EPS 与固定市盈率档位计算价格区间。
     *
     * @param company 公司数据
     * @return 价格区间
     */
    public PriceRange calculate(CompanyData company) {
        //取最近年度数据
        List<AnnualFinancial> annual = company.getAnnual();
        AnnualFinancial latest = annual.getLast();
        BigDecimal eps = latest.getEps();
        //EPS 非正时不计算
        if (eps == null || eps.signum() <= 0) {
            return new PriceRange(null, null, null, CURRENCY, "EPS 非正，目标价不适用");
        }
        //按三档市盈率换算
        BigDecimal conservative = price(eps, CONSERVATIVE_PE);
        BigDecimal balanced = price(eps, BALANCED_PE);
        BigDecimal aggressive = price(eps, AGGRESSIVE_PE);
        String basis = String.format(BASIS_TEMPLATE, latest.getYear(), eps.toPlainString());
        return new PriceRange(aggressive, balanced, conservative, CURRENCY, basis);
    }

    /**
     * 计算单个档位价格。
     *
     * @param eps 每股收益
     * @param pe  市盈率
     * @return 价格
     */
    private BigDecimal price(BigDecimal eps, BigDecimal pe) {
        return eps.multiply(pe).setScale(SCALE, RoundingMode.HALF_UP);
    }
}
