package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.PerspectiveResult;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 视角结果持久层。
 */
public interface PerspectiveResultMapper extends BaseMapper<PerspectiveResult> {

    /**
     * 写入视角结果，同任务同视角重复写入时覆盖旧记录。
     *
     * @param result 视角结果
     * @return 影响行数
     */
    int upsert(PerspectiveResult result);

    /**
     * 查询某任务的全部视角结果。
     *
     * @param taskId 任务主键
     * @return 视角结果列表，按写入顺序排列
     */
    List<PerspectiveResult> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 按任务删除记录，物理删除。
     *
     * @param taskId 任务主键
     * @return 影响行数
     */
    int deleteByTaskId(@Param("taskId") Long taskId);
}
