package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.findebate.common.enums.PerspectiveType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 视角结果，对应表 perspective_result。
 */
@Data
@TableName("perspective_result")
public class PerspectiveResult {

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
     * 分析视角
     */
    private PerspectiveType perspective;

    /**
     * 评分，范围 1.0-5.0
     */
    private BigDecimal score;

    /**
     * 一句话摘要，用于事件推送
     */
    private String headline;

    /**
     * 论据数组 JSON 文本，每条不超过 80 字
     */
    private String arguments;

    /**
     * 该视角的最大盲点
     */
    private String blindSpot;

    /**
     * 模型原始输出，排查用
     */
    private String rawOutput;

    /**
     * 该视角消耗 Token
     */
    private Integer tokenUsed;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
