package com.findebate.controller;

import com.findebate.common.result.ApiResult;
import com.findebate.model.vo.UsageSummaryVO;
import com.findebate.service.UsageService;
import jakarta.annotation.Resource;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨任务用量接口。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/analysis/usage")
public class UsageController {

    @Resource
    private UsageService usageService;

    /**
     * 汇总近 N 天的用量。
     *
     * @param days 统计天数
     * @return 汇总结果
     */
    @GetMapping("/summary")
    public ApiResult<UsageSummaryVO> summary(
            @RequestParam(defaultValue = "7") @Min(1) @Max(90) int days) {
        //记录查询日志
        log.info("查询用量看板，days={}", days);
        //调用业务层汇总
        return ApiResult.success(usageService.summary(days));
    }
}
