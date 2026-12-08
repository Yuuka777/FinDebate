package com.findebate.common.json;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * JSON 截取工具校验。
 */
class JsonExtractorTest {

    /**
     * 验证纯 JSON 原样返回。
     */
    @Test
    void shouldReturnPlainObject() {
        String raw = "{\"score\":2.2,\"claim\":\"结论\"}";

        assertEquals(raw, JsonExtractor.extractObject(raw));
    }

    /**
     * 验证前后的说明文字被丢弃。
     */
    @Test
    void shouldStripSurroundingText() {
        String raw = "分析如下：\n{\"score\":2.2}\n以上是结果。";

        assertEquals("{\"score\":2.2}", JsonExtractor.extractObject(raw));
    }

    /**
     * 验证代码块围栏不影响截取。
     */
    @Test
    void shouldIgnoreCodeFence() {
        String raw = "```json\n{\"score\":1.5}\n```";

        assertEquals("{\"score\":1.5}", JsonExtractor.extractObject(raw));
    }

    /**
     * 验证字符串内的括号与转义引号不参与配对。
     */
    @Test
    void shouldIgnoreBracesInString() {
        String raw = "{\"claim\":\"比值 {A} 为 \\\"高\\\"\",\"score\":3.1}";

        assertEquals(raw, JsonExtractor.extractObject(raw));
    }

    /**
     * 验证存在多个对象时只取第一个完整对象。
     */
    @Test
    void shouldTakeFirstCompleteObject() {
        String raw = "{\"a\":1} 补充 {\"b\":2}";

        assertEquals("{\"a\":1}", JsonExtractor.extractObject(raw));
    }

    /**
     * 验证没有对象时返回 null。
     */
    @Test
    void shouldReturnNullWithoutObject() {
        assertNull(JsonExtractor.extractObject("这里没有任何结构"));
    }

    /**
     * 验证对象未闭合时不抛异常。
     */
    @Test
    void shouldFallbackWhenUnclosed() {
        String raw = "{\"a\":\"没有闭合";

        assertNull(JsonExtractor.extractObject(raw));
    }
}
