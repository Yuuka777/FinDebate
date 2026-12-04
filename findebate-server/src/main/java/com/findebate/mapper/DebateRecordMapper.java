package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.DebateRecord;
import org.apache.ibatis.annotations.Param;

/**
 * 辩论记录持久层。
 */
public interface DebateRecordMapper extends BaseMapper<DebateRecord> {

    /**
     * 写入辩论记录，同任务重复写入时覆盖旧记录。
     *
     * @param record 辩论记录
     * @return 影响行数
     */
    int upsert(DebateRecord record);

    /**
     * 查询某任务的辩论记录。
     *
     * @param taskId 任务主键
     * @return 辩论记录，未触发辩论时返回 null
     */
    DebateRecord selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 按任务删除记录，物理删除。
     *
     * @param taskId 任务主键
     * @return 影响行数
     */
    int deleteByTaskId(@Param("taskId") Long taskId);
}
