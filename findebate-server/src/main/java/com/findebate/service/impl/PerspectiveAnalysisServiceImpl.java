package com.findebate.service.impl;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.llm.TaskBudget;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.mapper.PerspectiveResultMapper;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.PerspectiveResult;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.pipeline.PerspectiveExecutor;
import com.findebate.properties.BudgetProperties;
import com.findebate.service.PerspectiveAnalysisService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 单视角分析业务实现。
 */
@Slf4j
@Service
public class PerspectiveAnalysisServiceImpl implements PerspectiveAnalysisService {

    /**
     * 流水线执行中的状态，此时不接受单视角试跑。
     */
    private static final List<TaskStatus> BUSY_STATUSES = List.of(TaskStatus.RESEARCHING,
            TaskStatus.DEBATING, TaskStatus.SYNTHESIZING);

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private PerspectiveResultMapper perspectiveResultMapper;
    @Resource
    private CompanyRepository companyRepository;
    @Resource
    private PerspectiveExecutor perspectiveExecutor;
    @Resource
    private BudgetProperties budgetProperties;
    @Resource
    private JsonCodec jsonCodec;

    /**
     * 对指定任务的公司执行单个视角分析。
     *
     * @param taskId      任务主键
     * @param perspective 分析视角
     * @param options     生成参数
     * @return 视角分析结果
     */
    @Override
    public PerspectiveVO analyze(Long taskId, PerspectiveType perspective, GenerationOptions options) {
        //查任务并校验状态
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        if (BUSY_STATUSES.contains(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_ALREADY_RUNNING, "任务正在执行中，稍后再试");
        }
        //查公司数据
        CompanyData company = companyRepository.find(task.getCompanyCode());
        if (company == null) {
            throw new BizException(ErrorCode.DATA_SOURCE_MISSING, "财报数据缺失：" + task.getCompanyCode());
        }
        //执行视角并累加任务用量
        options.validate();
        TaskBudget budget = new TaskBudget(taskId, budgetProperties, options);
        PerspectiveVO result = perspectiveExecutor.execute(taskId, company, perspective, budget);
        task.setTokenUsed((task.getTokenUsed() == null ? 0 : task.getTokenUsed()) + budget.used());
        analysisTaskMapper.updateById(task);
        //返回结果
        return result;
    }

    /**
     * 查询任务已保存的视角结果。
     *
     * @param taskId 任务主键
     * @return 视角结果列表
     */
    @Override
    public List<PerspectiveVO> listPerspectives(Long taskId) {
        //校验任务存在
        AnalysisTask task = analysisTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "任务不存在：" + taskId);
        }
        //读取已保存结果并转换为出参
        return perspectiveResultMapper.selectByTaskId(taskId).stream()
                .map(this::toVO)
                .toList();
    }

    /**
     * 把视角实体转换为出参。
     *
     * @param result 视角实体
     * @return 视角出参
     */
    private PerspectiveVO toVO(PerspectiveResult result) {
        //还原论据数组
        String[] arguments = jsonCodec.parse(result.getArguments(), String[].class);
        //组装出参，历史记录没有耗时数据
        return new PerspectiveVO(result.getPerspective().name(), result.getPerspective().getDisplayName(),
                result.getScore(), result.getHeadline(), List.of(arguments), result.getBlindSpot(),
                result.getTokenUsed(), 0L);
    }
}
