package com.findebate.model.vo;

import java.math.BigDecimal;

/**
 * 三档价格区间，由服务端计算。
 *
 * @param aggressive   激进价
 * @param balanced     稳健价
 * @param conservative 保守价
 * @param currency     币种
 * @param basis        计算依据
 */
public record PriceRange(BigDecimal aggressive, BigDecimal balanced, BigDecimal conservative,
                         String currency, String basis) {
}
