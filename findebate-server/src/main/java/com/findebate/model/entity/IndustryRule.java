package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 行业规则，对应表 industry_rule。
 */
@Data
@TableName("industry_rule")
public class IndustryRule {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 行业名，与数据源 industry 完全一致
     */
    private String industry;

    /**
     * 规则文本
     */
    private String ruleText;

    /**
     * 同行业内的展示顺序
     */
    private Integer sortNo;

    /**
     * 是否启用：0 否 1 是
     */
    private Boolean enabled;
}
