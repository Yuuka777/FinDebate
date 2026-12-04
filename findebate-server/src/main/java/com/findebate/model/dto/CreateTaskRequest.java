package com.findebate.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建分析任务请求。
 */
@Data
public class CreateTaskRequest {

    /**
     * 股票代码
     */
    @NotBlank(message = "公司代码不能为空")
    private String companyCode;

    /**
     * 任务名称，留空时由服务端生成
     */
    @Size(max = 128, message = "任务名称不能超过 128 个字符")
    private String taskName;
}
