package com.findebate.service;

import com.findebate.model.dto.CreateTaskRequest;
import com.findebate.model.dto.TaskPageQuery;
import com.findebate.model.vo.PageVO;
import com.findebate.model.vo.TaskVO;

/**
 * 分析任务业务接口。
 */
public interface AnalysisTaskService {

    /**
     * 创建分析任务。
     *
     * @param request 创建请求
     * @return 新建任务
     */
    TaskVO createTask(CreateTaskRequest request);

    /**
     * 分页查询任务列表。
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     */
    PageVO<TaskVO> pageTasks(TaskPageQuery query);

    /**
     * 查询任务详情。
     *
     * @param taskId 任务主键
     * @return 任务详情
     */
    TaskVO getTask(Long taskId);

    /**
     * 物理删除任务及其关联结果。
     *
     * @param taskId 任务主键
     */
    void deleteTask(Long taskId);

    /**
     * 重命名任务。
     *
     * @param taskId   任务主键
     * @param taskName 新的任务名称
     * @return 更新后的任务
     */
    TaskVO renameTask(Long taskId, String taskName);
}
