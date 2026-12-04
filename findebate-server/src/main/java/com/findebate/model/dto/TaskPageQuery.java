package com.findebate.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 任务列表查询条件。
 */
@Data
public class TaskPageQuery {

    /**
     * 股票代码，为空表示不限
     */
    private String companyCode;

    /**
     * 任务状态，为空表示不限
     */
    private String status;

    /**
     * 任务名关键词，模糊匹配，为空表示不限
     */
    private String taskName;

    /**
     * 页码，从 1 开始
     */
    @Min(value = 1, message = "页码从 1 开始")
    private int page = 1;

    /**
     * 每页条数
     */
    @Min(value = 1, message = "每页至少 1 条")
    @Max(value = 50, message = "每页最多 50 条")
    private int size = 10;
}
