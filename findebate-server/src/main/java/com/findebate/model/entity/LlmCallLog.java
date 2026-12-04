package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.findebate.common.enums.Stage;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模型调用台账，对应表 llm_call_log，只增不改。
 */
@Data
@TableName("llm_call_log")
public class LlmCallLog {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 任务主键
     */
    private Long taskId;

    /**
     * 调用阶段
     */
    private Stage stage;

    /**
     * Agent 标识
     */
    private String agent;

    /**
     * 模型名称
     */
    private String model;

    /**
     * 输入 Token
     */
    private Integer inputTokens;

    /**
     * 输出 Token
     */
    private Integer outputTokens;

    /**
     * 合计 Token
     */
    private Integer totalTokens;

    /**
     * 是否为字符数估算值
     */
    private Boolean estimated;

    /**
     * 调用是否成功
     */
    private Boolean success;

    /**
     * 调用耗时（毫秒）
     */
    private Integer durationMs;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
