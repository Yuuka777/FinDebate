package com.findebate.model.vo;

/**
 * 公司列表出参。
 *
 * @param code     股票代码
 * @param name     公司名称
 * @param industry 行业分类
 * @param asOf     行情快照日
 */
public record CompanyVO(String code, String name, String industry, String asOf) {
}
