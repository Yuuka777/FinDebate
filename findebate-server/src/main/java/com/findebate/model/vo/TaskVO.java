package com.findebate.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.findebate.common.enums.Conclusion;
import com.findebate.common.enums.TaskStatus;
import com.findebate.model.entity.AnalysisTask;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 任务出参，列表与详情共用。
 */
@Data
public class TaskVO {

    /**
     * 任务主键
     */
    private Long id;

    /**
     * 股票代码
     */
    private String companyCode;

    /**
     * 公司名称
     */
    private String companyName;

    /**
     * 任务名称
     */
    private String taskName;

    /**
     * 任务状态
     */
    private TaskStatus status;

    /**
     * 任务状态中文名
     */
    private String statusName;

    /**
     * 进度值，0-100
     */
    private int progress;

    /**
     * 最终结论
     */
    private Conclusion finalConclusion;

    /**
     * 结论中文名
     */
    private String conclusionName;

    /**
     * 已消耗 Token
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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 完成时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    /**
     * 由任务实体构造出参。
     *
     * @param task 任务实体
     * @return 任务出参
     */
    public static TaskVO of(AnalysisTask task) {
        //复制同名标量字段
        TaskVO vo = new TaskVO();
        BeanUtils.copyProperties(task, vo);
        //补充状态相关的展示字段
        if (task.getStatus() != null) {
            vo.setStatusName(task.getStatus().getDisplayName());
            vo.setProgress(task.getStatus().getProgress());
        }
        //补充结论中文名
        if (task.getFinalConclusion() != null) {
            vo.setConclusionName(task.getFinalConclusion().getDisplayName());
        }
        return vo;
    }
}
