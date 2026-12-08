package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话材料快照，对应表 chat_material。
 */
@Data
@TableName("chat_material")
public class ChatMaterial {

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
     * 报告任务主键
     */
    private Long taskId;

    /**
     * 会话内编号，对应报告N
     */
    private Integer seqNo;

    /**
     * 标签，形如 报告1·五粮液
     */
    private String label;

    /**
     * 单份报告材料全文
     */
    private String content;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
