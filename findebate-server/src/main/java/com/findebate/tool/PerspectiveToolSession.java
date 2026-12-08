package com.findebate.tool;

import com.findebate.common.enums.PerspectiveType;
import lombok.Getter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单个视角的工具调用会话，记录调用次数与完整结果。
 */
@Getter
public class PerspectiveToolSession {

    /**
     * 单视角允许的工具调用次数，留出多轮取数与复核的余量。
     */
    private static final int MAX_CALLS = 20;

    /**
     * 所属视角。
     */
    private final PerspectiveType perspective;

    /**
     * 已发起的调用次数。
     */
    private final AtomicInteger calls = new AtomicInteger();

    /**
     * 工具返回的完整结果，供数值校验使用。
     */
    private final List<ToolResult> results = new CopyOnWriteArrayList<>();

    /**
     * 构造视角会话。
     *
     * @param perspective 所属视角
     */
    public PerspectiveToolSession(PerspectiveType perspective) {
        this.perspective = perspective;
    }

    /**
     * 申请一次调用额度。
     *
     * @return 未超过上限时为 true
     */
    public boolean tryAcquire() {
        return calls.incrementAndGet() <= MAX_CALLS;
    }

    /**
     * 记录一次工具结果。
     *
     * @param result 工具结果
     */
    public void record(ToolResult result) {
        results.add(result);
    }
}
