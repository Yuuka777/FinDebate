package com.findebate.sse;

import com.findebate.common.enums.SseEventType;
import com.findebate.common.json.JsonCodec;
import com.findebate.model.sse.EventEnvelope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单次任务的 SSE 会话，负责帧完整性与序号生成。
 */
@Slf4j
public class SseSession {

    /**
     * 事件写出锁。
     */
    private final Object lock = new Object();

    /**
     * 底层连接。
     */
    private final SseEmitter emitter;

    /**
     * JSON 序列化入口。
     */
    private final JsonCodec jsonCodec;

    /**
     * 任务内事件序号。
     */
    private final AtomicLong sequence = new AtomicLong();

    /**
     * 连接是否已结束。
     */
    private volatile boolean completed;

    /**
     * 构造会话。
     *
     * @param emitter   底层连接
     * @param jsonCodec JSON 序列化入口
     */
    public SseSession(SseEmitter emitter, JsonCodec jsonCodec) {
        this.emitter = emitter;
        this.jsonCodec = jsonCodec;
    }

    /**
     * 推送一个事件。
     *
     * @param type    事件类型
     * @param payload 事件负载
     */
    public void send(SseEventType type, Object payload) {
        //组装信封，序号在锁外生成
        EventEnvelope envelope = new EventEnvelope(sequence.incrementAndGet(), System.currentTimeMillis(), payload);
        String data = jsonCodec.toJson(envelope);
        //加锁写出，多线程推送时帧不交叉
        synchronized (lock) {
            if (completed) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().name(type.getCode()).data(data, MediaType.TEXT_PLAIN));
            } catch (IOException | IllegalStateException e) {
                completed = true;
                log.warn("SSE 推送中断，type={}，reason={}", type.getCode(), e.getMessage());
            }
        }
    }

    /**
     * 结束连接。
     */
    public void complete() {
        synchronized (lock) {
            if (completed) {
                return;
            }
            completed = true;
            try {
                emitter.complete();
            } catch (IllegalStateException e) {
                log.warn("SSE 结束异常，reason={}", e.getMessage());
            }
        }
    }

    /**
     * 判断连接是否已结束。
     *
     * @return 已结束时为 true
     */
    public boolean isCompleted() {
        return completed;
    }
}
