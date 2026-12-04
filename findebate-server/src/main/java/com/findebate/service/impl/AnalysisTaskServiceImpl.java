package com.findebate.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.DebateRecordMapper;
import com.findebate.mapper.LlmCallLogMapper;
import com.findebate.mapper.PerspectiveResultMapper;
import com.findebate.model.dto.CreateTaskRequest;
import com.findebate.model.dto.TaskPageQuery;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.vo.PageVO;
import com.findebate.model.vo.TaskVO;
import com.findebate.service.AnalysisTaskService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 分析任务业务实现。
 */
@Slf4j
@Service
public class AnalysisTaskServiceImpl implements AnalysisTaskService {

    /**
     * 单页最大条数。
     */
    private static final int MAX_PAGE_SIZE = 50;

    /**
     * 任务名称最大字符数。
     */
    private static final int TASK_NAME_MAX_LENGTH = 128;

    /**
     * 默认任务名前缀。
     */
    private static final String DEFAULT_TASK_NAME_PREFIX = "任务";

    /**
     * 执行中的任务状态，不允许删除。
     */
    private static final List<TaskStatus> RUNNING_STATUSES = List.of(TaskStatus.RESEARCHING,
            TaskStatus.DEBATING, TaskStatus.SYNTHESIZING);

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private PerspectiveResultMapper perspectiveResultMapper;
    @Resource
    private DebateRecordMapper debateRecordMapper;
    @Resource
    private LlmCallLogMapper llmCallLogMapper;
    @Resource
    private CompanyRepository companyRepository;

    /**
     * 创建分析任务。
     *
     * @param request 创建请求
     * @return 新建任务
     */
    @Override
    public TaskVO createTask(CreateTaskRequest request) {
        //规整公司代码
        String companyCode = StringUtils.trimToEmpty(request.getCompanyCode());
        //校验数据源是否收录该公司
        CompanyData company = companyRepository.find(companyCode);
        if (company == null) {
            throw new BizException(ErrorCode.COMPANY_NOT_SUPPORTED, "数据源未收录该公司：" + companyCode);
        }
        //规整任务名，留空时先用公司名占位
        String taskName = StringUtils.abbreviate(StringUtils.trimToEmpty(request.getTaskName()),
                TASK_NAME_MAX_LENGTH);
        //组装待写入任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode(companyCode);
        task.setCompanyName(company.getName());
        task.setTaskName(StringUtils.defaultIfBlank(taskName, company.getName()));
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        //落库
        analysisTaskMapper.insert(task);
        //回查数据库生成的主键与时间字段
        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        //未填任务名时用任务号与公司名补全
        if (StringUtils.isBlank(taskName)) {
            saved.setTaskName(DEFAULT_TASK_NAME_PREFIX + saved.getId() + " " + company.getName());
            analysisTaskMapper.updateById(saved);
        }
        //记录创建结果
        log.info("任务创建完成，taskId={}，companyCode={}，taskName={}",
                saved.getId(), companyCode, saved.getTaskName());
        //组装出参
        return TaskVO.of(saved);
    }

    /**
     * 分页查询任务列表。
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     */
    @Override
    public PageVO<TaskVO> pageTasks(TaskPageQuery query) {
        //规整分页参数
        int pageNo = Math.max(query.getPage(), 1);
        int pageSize = Math.min(Math.max(query.getSize(), 1), MAX_PAGE_SIZE);
        //按条件分页查询
        IPage<AnalysisTask> page = analysisTaskMapper.selectTaskPage(new Page<>(pageNo, pageSize), query);
        //转换为出参
        List<TaskVO> list = page.getRecords().stream().map(TaskVO::of).toList();
        //记录查询结果
        log.info("任务列表查询完成，total={}，page={}，size={}", page.getTotal(), pageNo, pageSize);
        //组装分页出参
        return new PageVO<>(page.getTotal(), pageNo, pageSize, list);
    }

    /**
     * 查询任务详情。
     *
     * @param taskId 任务主键
     * @return 任务详情
     */
    @Override
    public TaskVO getTask(Long taskId) {
        //按主键查询
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //组装出参
        return TaskVO.of(task);
    }

    /**
     * 物理删除任务及其关联结果。
     *
     * @param taskId 任务主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTask(Long taskId) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //执行中的任务不允许删除，避免删掉正在写入的数据
        if (RUNNING_STATUSES.contains(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_ALREADY_RUNNING, "任务正在执行，无法删除");
        }
        //先删关联表，再删主表
        perspectiveResultMapper.deleteByTaskId(taskId);
        debateRecordMapper.deleteByTaskId(taskId);
        llmCallLogMapper.deleteByTaskId(taskId);
        analysisTaskMapper.deleteById(taskId);
        log.info("任务已删除，taskId={}，companyCode={}", taskId, task.getCompanyCode());
    }

    /**
     * 重命名任务。
     *
     * @param taskId   任务主键
     * @param taskName 新的任务名称
     * @return 更新后的任务
     */
    @Override
    public TaskVO renameTask(Long taskId, String taskName) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //规整名称，空值在参数校验阶段已拦截
        String trimmed = StringUtils.trimToEmpty(taskName);
        if (StringUtils.isBlank(trimmed)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "任务名不能为空");
        }
        //只更新名称
        task.setTaskName(StringUtils.abbreviate(trimmed, TASK_NAME_MAX_LENGTH));
        analysisTaskMapper.updateById(task);
        log.info("任务已重命名，taskId={}，taskName={}", taskId, task.getTaskName());
        //回查一次，保证出参时间字段与库一致
        return TaskVO.of(analysisTaskMapper.selectById(taskId));
    }
}
