package com.findebate.datasource;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 行情快照。
 */
@Data
public class CompanyQuote {

    /**
     * 股价，元
     */
    private BigDecimal price;

    /**
     * 总股本，亿股
     */
    private BigDecimal sharesYi;

    /**
     * 币种
     */
    private String currency;
}
