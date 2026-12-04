package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.LlmCallLog;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 模型调用台账持久层。
 */
public interface LlmCallLogMapper extends BaseMapper<LlmCallLog> {

    /**
     * 查询某任务的调用明细。
     *
     * @param taskId 任务主键
     * @return 调用记录列表，按写入顺序排列
     */
    List<LlmCallLog> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 按任务删除记录，物理删除。
     *
     * @param taskId 任务主键
     * @return 影响行数
     */
    int deleteByTaskId(@Param("taskId") Long taskId);
}
