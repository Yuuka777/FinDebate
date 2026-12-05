package com.findebate.service.impl;

import com.findebate.common.enums.Stage;
import com.findebate.mapper.UsageSummaryMapper;
import com.findebate.model.vo.DailyUsageVO;
import com.findebate.model.vo.StageUsageVO;
import com.findebate.model.vo.TopTaskUsageVO;
import com.findebate.model.vo.UsageSummaryVO;
import com.findebate.service.UsageService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 跨任务用量统计实现。
 */
@Slf4j
@Service
public class UsageServiceImpl implements UsageService {

    /**
     * Top 任务条数。
     */
    private static final int TOP_TASK_LIMIT = 5;

    @Resource
    private UsageSummaryMapper usageSummaryMapper;

    /**
     * 汇总近 N 天的用量。
     *
     * @param days 统计天数
     * @return 汇总结果
     */
    @Override
    public UsageSummaryVO summary(int days) {
        //总量
        Map<String, Object> total = usageSummaryMapper.sumTotal();
        int calls = intOf(total == null ? null : total.get("calls"));
        int input = intOf(total == null ? null : total.get("inputTokens"));
        int output = intOf(total == null ? null : total.get("outputTokens"));
        int totalTokens = intOf(total == null ? null : total.get("totalTokens"));
        int taskCount = intOf(total == null ? null : total.get("taskCount"));

        //分阶段
        List<StageUsageVO> stages = new ArrayList<>();
        for (Map<String, Object> row : usageSummaryMapper.sumByStage()) {
            stages.add(new StageUsageVO(textOf(row.get("stage")), stageName(textOf(row.get("stage"))),
                    intOf(row.get("calls")), intOf(row.get("inputTokens")), intOf(row.get("outputTokens")),
                    intOf(row.get("totalTokens"))));
        }
        stages.sort(Comparator.comparing(StageUsageVO::totalTokens).reversed());

        //按天
        LocalDateTime since = LocalDate.now().minusDays(Math.max(days, 1) - 1L).atStartOfDay();
        List<DailyUsageVO> daily = new ArrayList<>();
        for (Map<String, Object> row : usageSummaryMapper.sumByDay(since)) {
            daily.add(new DailyUsageVO(textOf(row.get("day")), intOf(row.get("calls")),
                    intOf(row.get("totalTokens"))));
        }

        //Top 任务
        List<TopTaskUsageVO> topTasks = new ArrayList<>();
        for (Map<String, Object> row : usageSummaryMapper.topTasks(TOP_TASK_LIMIT)) {
            topTasks.add(new TopTaskUsageVO(longOf(row.get("taskId")), textOf(row.get("taskName")),
                    textOf(row.get("companyName")), intOf(row.get("calls")), intOf(row.get("totalTokens"))));
        }
        return new UsageSummaryVO(calls, input, output, totalTokens, taskCount, stages, daily, topTasks);
    }

    /**
     * 阶段代码转中文名。
     *
     * @param code 阶段代码
     * @return 中文名，未知时返回原值
     */
    private String stageName(String code) {
        try {
            return Stage.valueOf(code).getDisplayName();
        } catch (RuntimeException e) {
            return code;
        }
    }

    /**
     * 转整数。
     *
     * @param value 值
     * @return 整数
     */
    private int intOf(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    /**
     * 转长整数。
     *
     * @param value 值
     * @return 长整数
     */
    private long longOf(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    /**
     * 转文本。
     *
     * @param value 值
     * @return 文本
     */
    private String textOf(Object value) {
        return value == null ? "" : value.toString();
    }
}
