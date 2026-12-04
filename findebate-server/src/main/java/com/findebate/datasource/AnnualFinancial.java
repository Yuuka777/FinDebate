package com.findebate.datasource;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 单年度财务数据，金额单位为亿元。
 */
@Data
public class AnnualFinancial {

    /**
     * 财年
     */
    private int year;

    /**
     * 营业收入，亿元
     */
    private BigDecimal revenueYi;

    /**
     * 归母净利润，亿元
     */
    private BigDecimal netProfitYi;

    /**
     * 经营现金流净额，亿元
     */
    private BigDecimal ocfYi;

    /**
     * 归母净资产，亿元
     */
    private BigDecimal equityYi;

    /**
     * 负债合计，亿元
     */
    private BigDecimal totalDebtYi;

    /**
     * 资本开支，亿元，数据源缺失时为 null
     */
    private BigDecimal capexYi;

    /**
     * 毛利率百分数，银行等不适用时为 null
     */
    private BigDecimal grossMarginPct;

    /**
     * 每股收益，元/股
     */
    private BigDecimal eps;
}
