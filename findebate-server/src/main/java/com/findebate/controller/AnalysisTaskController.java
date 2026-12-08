package com.findebate.controller;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.result.ApiResult;
import com.findebate.model.dto.CreateTaskRequest;
import com.findebate.model.dto.RenameTaskRequest;
import com.findebate.model.dto.TaskPageQuery;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PageVO;
import com.findebate.model.vo.ReportVO;
import com.findebate.model.vo.UsageVO;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.dto.RunOptionsRequest;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.TaskVO;
import com.findebate.service.AnalysisRunService;
import com.findebate.service.AnalysisTaskService;
import com.findebate.service.PerspectiveAnalysisService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 分析任务接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/analysis/tasks")
public class AnalysisTaskController {

    @Resource
    private AnalysisTaskService analysisTaskService;
    @Resource
    private PerspectiveAnalysisService perspectiveAnalysisService;
    @Resource
    private AnalysisRunService analysisRunService;

    /**
     * 创建分析任务。
     *
     * @param request 创建请求
     * @return 新建任务
     */
    @PostMapping
    public ApiResult<TaskVO> createTask(@RequestBody @Valid CreateTaskRequest request) {
        //记录创建任务日志
        log.info("创建分析任务，companyCode={}", request.getCompanyCode());
        //调用业务层创建并返回
        return ApiResult.success(analysisTaskService.createTask(request));
    }

    /**
     * 查询任务详情。
     *
     * @param id 任务主键
     * @return 任务详情
     */
    @GetMapping("/{id}")
    public ApiResult<TaskVO> getTask(@PathVariable Long id) {
        //记录任务详情查询日志
        log.info("查询任务详情，taskId={}", id);
        //调用业务层查询并返回
        return ApiResult.success(analysisTaskService.getTask(id));
    }

    /**
     * 分页查询任务列表。
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     */
    @GetMapping
    public ApiResult<PageVO<TaskVO>> pageTasks(@Valid TaskPageQuery query) {
        //记录任务列表查询日志
        log.info("查询任务列表，companyCode={}，status={}，page={}，size={}",
                query.getCompanyCode(), query.getStatus(), query.getPage(), query.getSize());
        //调用业务层查询并返回
        return ApiResult.success(analysisTaskService.pageTasks(query));
    }

    /**
     * 触发单个视角分析。
     *
     * @param id          任务主键
     * @param perspective 分析视角
     * @param body        生成参数，可为空
     * @return 视角分析结果
     */
    @PostMapping("/{id}/perspectives/{perspective}")
    public ApiResult<PerspectiveVO> analyzePerspective(@PathVariable Long id,
                                                       @PathVariable PerspectiveType perspective,
                                                       @RequestBody(required = false) RunOptionsRequest body) {
        //记录单视角分析日志
        log.info("触发单视角分析，taskId={}，perspective={}", id, perspective);
        //调用业务层分析并返回
        return ApiResult.success(perspectiveAnalysisService.analyze(id, perspective, optionsOf(body)));
    }

    /**
     * 重命名任务。
     *
     * @param id      任务主键
     * @param request 重命名请求
     * @return 更新后的任务
     */
    @PutMapping("/{id}/name")
    public ApiResult<TaskVO> renameTask(@PathVariable Long id,
                                        @Valid @RequestBody RenameTaskRequest request) {
        //记录重命名日志
        log.info("重命名任务，taskId={}，taskName={}", id, request.getTaskName());
        //调用业务层更新并返回
        return ApiResult.success(analysisTaskService.renameTask(id, request.getTaskName()));
    }

    /**
     * 删除任务及其关联结果，物理删除。
     *
     * @param id 任务主键
     * @return 空响应
     */
    @DeleteMapping("/{id}")
    public ApiResult<Void> deleteTask(@PathVariable Long id) {
        //记录删除日志
        log.info("删除任务，taskId={}", id);
        //调用业务层删除
        analysisTaskService.deleteTask(id);
        return ApiResult.success(null);
    }

    /**
     * 启动分析任务并以 SSE 推送进度。
     *
     * @param id   任务主键
     * @param body 生成参数，可为空
     * @return SSE 连接
     */
    @PostMapping("/{id}/run")
    public SseEmitter run(@PathVariable Long id, @RequestBody(required = false) RunOptionsRequest body) {
        //记录任务触发日志
        log.info("启动分析任务，taskId={}，thinking={}", id, body != null && Boolean.TRUE.equals(body.getThinking()));
        //调用业务层启动并返回流
        return analysisRunService.run(id, optionsOf(body));
    }

    /**
     * 查询任务报告。
     *
     * @param id 任务主键
     * @return 结构化报告
     */
    @GetMapping("/{id}/report")
    public ApiResult<ReportVO> getReport(@PathVariable Long id) {
        //记录报告查询日志
        log.info("查询任务报告，taskId={}", id);
        //调用业务层查询并返回
        return ApiResult.success(analysisRunService.getReport(id));
    }

    /**
     * 查询任务用量汇总。
     *
     * @param id 任务主键
     * @return 用量汇总
     */
    @GetMapping("/{id}/usage")
    public ApiResult<UsageVO> getUsage(@PathVariable Long id) {
        //记录用量查询日志
        log.info("查询任务用量，taskId={}", id);
        //调用业务层查询并返回
        return ApiResult.success(analysisRunService.getUsage(id));
    }

    /**
     * 查询任务已保存的辩论记录。
     *
     * @param id 任务主键
     * @return 辩论结果
     */
    @GetMapping("/{id}/debate")
    public ApiResult<DebateVO> getDebate(@PathVariable Long id) {
        //记录辩论查询日志
        log.info("查询辩论记录，taskId={}", id);
        //调用业务层查询并返回
        return ApiResult.success(analysisRunService.getDebate(id));
    }

    /**
     * 查询任务已保存的视角结果。
     *
     * @param id 任务主键
     * @return 视角结果列表
     */
    @GetMapping("/{id}/perspectives")
    public ApiResult<List<PerspectiveVO>> listPerspectives(@PathVariable Long id) {
        //记录视角结果查询日志
        log.info("查询视角结果，taskId={}", id);
        //调用业务层查询并返回
        return ApiResult.success(perspectiveAnalysisService.listPerspectives(id));
    }

    /**
     * 把可缺省的请求体转换为生成参数。
     *
     * @param body 请求体
     * @return 生成参数
     */
    private GenerationOptions optionsOf(RunOptionsRequest body) {
        return body == null ? GenerationOptions.defaults() : body.toOptions();
    }
}
