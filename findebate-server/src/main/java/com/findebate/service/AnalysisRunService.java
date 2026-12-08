package com.findebate.service;

import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.ReportVO;
import com.findebate.model.vo.UsageVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 分析任务执行业务接口。
 */
public interface AnalysisRunService {

    /**
     * 启动任务并以 SSE 推送进度。
     *
     * @param taskId  任务主键
     * @param options 生成参数
     * @return SSE 连接
     */
    SseEmitter run(Long taskId, GenerationOptions options);

    /**
     * 查询任务已保存的辩论记录。
     *
     * @param taskId 任务主键
     * @return 辩论结果，未触发时 triggered 为 false
     */
    DebateVO getDebate(Long taskId);

    /**
     * 查询任务报告。
     *
     * @param taskId 任务主键
     * @return 结构化报告
     */
    ReportVO getReport(Long taskId);

    /**
     * 查询任务用量汇总。
     *
     * @param taskId 任务主键
     * @return 用量汇总
     */
    UsageVO getUsage(Long taskId);
}
