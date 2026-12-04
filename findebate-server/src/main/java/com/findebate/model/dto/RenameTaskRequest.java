package com.findebate.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 任务重命名请求。
 */
@Data
public class RenameTaskRequest {

    /**
     * 新的任务名称
     */
    @NotBlank(message = "任务名不能为空")
    @Size(max = 128, message = "任务名称不能超过 128 个字符")
    private String taskName;
}
