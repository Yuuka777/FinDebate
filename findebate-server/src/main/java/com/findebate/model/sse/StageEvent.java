package com.findebate.model.sse;

/**
 * 阶段切换事件。
 *
 * @param taskId    任务主键
 * @param stage     阶段代码
 * @param stageName 阶段中文名
 * @param progress  进度值
 */
public record StageEvent(Long taskId, String stage, String stageName, int progress) {
}
