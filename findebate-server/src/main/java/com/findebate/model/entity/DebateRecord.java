package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 辩论记录，对应表 debate_record，每任务至多一条。
 */
@Data
@TableName("debate_record")
public class DebateRecord {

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
     * 争议焦点，由代码生成
     */
    private String focus;

    /**
     * 触发原因，取值 SCORE_GAP 或 OPPOSITE_DIRECTION
     */
    private String triggerReason;

    /**
     * 多方论据数组 JSON 文本，每条不超过 100 字
     */
    private String bullArgs;

    /**
     * 空方论据数组 JSON 文本，每条不超过 100 字
     */
    private String bearArgs;

    /**
     * 辩论消耗 Token
     */
    private Integer tokenUsed;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
