package com.findebate.config;

import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 异步执行配置，流水线使用虚拟线程。
 */
@Configuration
@EnableScheduling
public class AsyncConfig {

    /**
     * 流水线执行器，每个任务一个虚拟线程。
     *
     * @return 执行器
     */
    @Bean(destroyMethod = "close")
    public ExecutorService pipelineExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
