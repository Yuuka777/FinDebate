package com.findebate.mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 跨任务用量统计。
 */
public interface UsageSummaryMapper {

    /**
     * 汇总全部调用。
     *
     * @return 调用次数、输入、输出、合计、任务数
     */
    Map<String, Object> sumTotal();

    /**
     * 按阶段汇总。
     *
     * @return 每阶段一行
     */
    List<Map<String, Object>> sumByStage();

    /**
     * 按天汇总。
     *
     * @param since 起始时间
     * @return 每天一行
     */
    List<Map<String, Object>> sumByDay(@Param("since") LocalDateTime since);

    /**
     * 消耗最高的任务。
     *
     * @param limit 条数
     * @return 每任务一行
     */
    List<Map<String, Object>> topTasks(@Param("limit") int limit);
}
