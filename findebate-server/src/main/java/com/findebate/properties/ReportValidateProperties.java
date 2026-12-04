package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 报告数值校验参数，对应 findebate.validate。
 */
@Data
@ConfigurationProperties(prefix = "findebate.validate")
public class ReportValidateProperties {

    /**
     * 报告数值与工具结果的相对误差容限
     */
    private double numericTolerance;

    /**
     * 单次校验的最大条目数
     */
    private int maxCheckItems;
}
