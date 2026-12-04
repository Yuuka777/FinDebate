package com.findebate.agent;

import com.findebate.common.exception.BizException;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 视角输出解析测试。
 */
@SpringBootTest
class PerspectiveParserTest {

    @Resource
    private PerspectiveParser perspectiveParser;

    /**
     * 验证标准输出解析，含主张字段。
     */
    @Test
    void shouldParsePlainJson() {
        PerspectivePayload payload = perspectiveParser.parse(
                "{\"score\":4.5,\"claim\":\"护城河来自品牌，三年内难以被替代\","
                        + "\"arguments\":[\"毛利率 91.93%（source: 600519.annual.2024）\"],"
                        + "\"blindSpot\":\"把渠道囤货当作真实需求\"}");
        assertEquals(0, new BigDecimal("4.5").compareTo(payload.score()));
        assertEquals("护城河来自品牌，三年内难以被替代", payload.claim());
        assertEquals(1, payload.arguments().size());
        assertTrue(payload.blindSpot().contains("渠道"));
    }

    /**
     * 验证主张缺失时用首条论据兜底。
     */
    @Test
    void shouldFallbackClaimToFirstArgument() {
        PerspectivePayload payload = perspectiveParser.parse(
                "{\"score\":3.0,\"arguments\":[\"市盈率 18.57 倍（source: 600519.valuation）\"],\"blindSpot\":\"x\"}");
        assertTrue(payload.claim().contains("市盈率"), payload.claim());
    }

    /**
     * 验证带代码块包裹的输出解析。
     */
    @Test
    void shouldParseWrappedJson() {
        PerspectivePayload payload = perspectiveParser.parse(
                "分析如下：\n```json\n{\"score\":2.0,\"arguments\":[\"市盈率 18.57 倍\"],\"blindSpot\":\"忽略分红\"}\n```");
        assertEquals(0, new BigDecimal("2.0").compareTo(payload.score()));
    }

    /**
     * 验证评分越界被限制在区间内。
     */
    @Test
    void shouldClampScore() {
        PerspectivePayload high = perspectiveParser.parse(
                "{\"score\":9.9,\"arguments\":[\"a\"],\"blindSpot\":\"b\"}");
        assertEquals(0, new BigDecimal("5.0").compareTo(high.score()));
        PerspectivePayload low = perspectiveParser.parse(
                "{\"score\":0.1,\"arguments\":[\"a\"],\"blindSpot\":\"b\"}");
        assertEquals(0, new BigDecimal("1.0").compareTo(low.score()));
    }

    /**
     * 验证论据条数与长度被截断。
     */
    @Test
    void shouldLimitArguments() {
        String argument = "很长的论据".repeat(40);
        String json = "{\"score\":3.0,\"arguments\":[\"" + argument + "\",\"b\",\"c\",\"d\"],\"blindSpot\":\"x\"}";
        PerspectivePayload payload = perspectiveParser.parse(json);
        assertEquals(3, payload.arguments().size());
        assertTrue(payload.arguments().getFirst().length() <= 80);
    }

    /**
     * 验证缺少字段与非法文本被拒绝。
     */
    @Test
    void shouldRejectInvalidOutput() {
        assertThrows(BizException.class, () -> perspectiveParser.parse("{\"arguments\":[\"a\"]}"));
        assertThrows(BizException.class, () -> perspectiveParser.parse("没有 JSON 的一段话"));
        assertThrows(BizException.class, () -> perspectiveParser.parse(""));
    }
}
