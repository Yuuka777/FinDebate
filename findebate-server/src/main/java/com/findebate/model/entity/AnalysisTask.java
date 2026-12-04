package com.findebate.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.findebate.common.enums.Conclusion;
import com.findebate.common.enums.TaskStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分析任务，对应表 analysis_task。
 */
@Data
@TableName("analysis_task")
public class AnalysisTask {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 股票代码，数据源主键
     */
    private String companyCode;

    /**
     * 公司名称
     */
    private String companyName;

    /**
     * 任务名称，可重复
     */
    private String taskName;

    /**
     * 任务状态
     */
    private TaskStatus status;

    /**
     * 最终结论
     */
    private Conclusion finalConclusion;

    /**
     * 结构化报告 JSON 文本
     */
    private String reportJson;

    /**
     * 报告正文 Markdown
     */
    private String reportMd;

    /**
     * 实际消耗 Token 合计
     */
    private Integer tokenUsed;

    /**
     * 是否发生降级
     */
    private Boolean degraded;

    /**
     * 降级原因，多个用逗号分隔
     */
    private String degradeReasons;

    /**
     * 失败错误码
     */
    private String errorCode;

    /**
     * 失败原因
     */
    private String errorMsg;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 完成时间
     */
    private LocalDateTime finishTime;
}
