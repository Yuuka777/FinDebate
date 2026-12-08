package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对话会话，对应表 chat_session。
 */
@Data
@TableName("chat_session")
public class ChatSession {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 会话累计 Token
     */
    private Integer tokenUsed;

    /**
     * 消息条数
     */
    private Integer messageCount;

    /**
     * 历史摘要
     */
    private String summary;

    /**
     * 摘要覆盖到的消息序号
     */
    private Integer summarySeq;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
