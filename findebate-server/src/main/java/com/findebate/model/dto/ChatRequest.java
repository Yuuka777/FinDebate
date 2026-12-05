package com.findebate.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 对话请求。
 */
@Data
public class ChatRequest {

    /**
     * 会话主键，为空时自动新建
     */
    private Long sessionId;

    /**
     * 用户问题
     */
    @NotBlank(message = "问题不能为空")
    @Size(max = 500, message = "问题不能超过 500 字")
    private String content;

    /**
     * 引用的报告任务主键，1 到 5 个
     */
    private List<Long> taskIds;
}
