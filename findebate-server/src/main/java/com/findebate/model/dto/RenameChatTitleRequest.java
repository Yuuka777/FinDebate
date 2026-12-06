package com.findebate.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 会话标题修改请求。
 */
@Data
public class RenameChatTitleRequest {

    /**
     * 新标题
     */
    @NotBlank(message = "标题不能为空")
    @Size(max = 20, message = "标题不能超过 20 字")
    private String title;
}
