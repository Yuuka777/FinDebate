package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.findebate.model.dto.TaskPageQuery;
import com.findebate.model.entity.AnalysisTask;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 分析任务持久层。
 */
public interface AnalysisTaskMapper extends BaseMapper<AnalysisTask> {

    /**
     * 按当前状态条件更新任务状态，用于任务互斥。
     *
     * @param id               任务主键
     * @param targetStatus     目标状态
     * @param expectedStatuses 允许迁移的当前状态集合
     * @return 影响行数，0 表示当前状态不匹配
     */
    int updateStatusIfMatch(@Param("id") Long id,
                            @Param("targetStatus") String targetStatus,
                            @Param("expectedStatuses") List<String> expectedStatuses);

    /**
     * 分页查询任务列表，不返回报告大字段。
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<AnalysisTask> selectTaskPage(IPage<AnalysisTask> page, @Param("q") TaskPageQuery query);

    /**
     * 查询含报告字段的任务。
     *
     * @param id 任务主键
     * @return 任务，不存在时返回 null
     */
    AnalysisTask selectReportById(@Param("id") Long id);

    /**
     * 查询某公司最近一条指定状态的任务，按主键倒序。
     *
     * @param companyCode 股票代码
     * @param status      任务状态
     * @return 最近一条任务，不存在时返回 null
     */
    AnalysisTask selectLatestByCompany(@Param("companyCode") String companyCode,
                                       @Param("status") String status);

    /**
     * 把指定状态的未完成任务批量标记为失败。
     *
     * @param failedStatus       目标状态
     * @param errorCode          错误码
     * @param errorMsg           失败原因
     * @param unfinishedStatuses 未完成状态集合
     * @return 影响行数
     */
    int failUnfinishedTasks(@Param("failedStatus") String failedStatus,
                            @Param("errorCode") String errorCode,
                            @Param("errorMsg") String errorMsg,
                            @Param("unfinishedStatuses") List<String> unfinishedStatuses);
}
