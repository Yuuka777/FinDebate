package com.findebate.bootstrap;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.TaskStatus;
import com.findebate.mapper.AnalysisTaskMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动清理：把上一个进程遗留的执行中任务标记为失败。
 */
@Slf4j
@Component
public class TaskRecoveryRunner implements ApplicationRunner {

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;

    /**
     * 应用启动后清理悬挂任务。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        //收集执行中的状态
        List<String> unfinished = List.of(TaskStatus.RESEARCHING.name(),
                TaskStatus.DEBATING.name(), TaskStatus.SYNTHESIZING.name());
        //批量标记为失败
        int count = analysisTaskMapper.failUnfinishedTasks(TaskStatus.FAILED.name(),
                ErrorCode.SERVER_RESTART.name(), ErrorCode.SERVER_RESTART.getMessage(), unfinished);
        //记录清理结果
        log.info("悬挂任务清理完成，处理条数={}", count);
    }
}
