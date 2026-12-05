package com.findebate.service;

import com.findebate.model.vo.UsageSummaryVO;

/**
 * 跨任务用量统计业务。
 */
public interface UsageService {

    /**
     * 汇总近 N 天的用量。
     *
     * @param days 统计天数
     * @return 汇总结果
     */
    UsageSummaryVO summary(int days);
}
