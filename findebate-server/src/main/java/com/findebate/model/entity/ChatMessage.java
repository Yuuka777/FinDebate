package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对话消息，对应表 chat_message。
 */
@Data
@TableName("chat_message")
public class ChatMessage {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属会话
     */
    private Long sessionId;

    /**
     * 角色：user / assistant
     */
    private String role;

    /**
     * 会话内序号，与消息时间共同决定顺序
     */
    private Integer seq;

    /**
     * 消息正文
     */
    private String content;

    /**
     * 引用的报告任务 id，逗号分隔
     */
    private String referTaskIds;

    /**
     * 本条的模型用量
     */
    private Integer tokenUsed;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
