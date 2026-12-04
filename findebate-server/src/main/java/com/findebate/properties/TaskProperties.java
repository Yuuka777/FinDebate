package com.findebate.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 任务执行参数，对应 findebate 根下的运行项。
 */
@Data
@ConfigurationProperties(prefix = "findebate")
public class TaskProperties {

    /**
     * 财报数据源目录
     */
    private String dataDir;

    /**
     * 单任务最长执行时间（秒）
     */
    private int taskTimeoutSeconds;

    /**
     * 同时执行的任务数上限
     */
    private int maxConcurrentTasks;

    /**
     * SSE 心跳间隔（秒）
     */
    private int sseHeartbeatSeconds;
}
