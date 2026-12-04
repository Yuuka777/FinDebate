package com.findebate.datasource;

import lombok.Data;

import java.util.List;

/**
 * 一家公司的完整数据，对应 data/companies/{code}.json。
 */
@Data
public class CompanyData {

    /**
     * 股票代码，同时是文件名
     */
    private String code;

    /**
     * 公司名称
     */
    private String name;

    /**
     * 行业分类
     */
    private String industry;

    /**
     * 行情快照日
     */
    private String asOf;

    /**
     * 行情快照
     */
    private CompanyQuote quote;

    /**
     * 年度财务数据，按年份升序
     */
    private List<AnnualFinancial> annual;

    /**
     * 同业公司代码
     */
    private List<String> peers;
}
