package com.findebate.tool;

import com.findebate.common.json.JsonCodec;
import com.findebate.properties.BudgetProperties;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 工具结果渲染测试。
 */
@SpringBootTest
class ToolSupportTest {

    @Resource
    private ToolSupport toolSupport;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 验证短结果原样输出且可解析。
     */
    @Test
    void shouldKeepShortResult() {
        ToolResult result = new ToolResult("估值", "600519.valuation", null,
                List.of(new ToolValue("市盈率", new BigDecimal("18.57"), "倍")), null);
        String json = toolSupport.render(result);
        ToolResult parsed = jsonCodec.parse(json, ToolResult.class);
        assertEquals(1, parsed.values().size());
        assertEquals("18.57", parsed.values().getFirst().value().toPlainString());
    }

    /**
     * 验证超长结果被逐级精简且仍是合法 JSON。
     */
    @Test
    void shouldSlimLongResult() {
        List<ToolValue> values = IntStream.range(0, 12)
                .mapToObj(index -> new ToolValue("很长的指标名称第" + index + "项",
                        new BigDecimal("12345.67"), "亿元"))
                .toList();
        ToolResult result = new ToolResult("超长结果", "600519.annual.2024", "2022-2024", values, null);
        String json = toolSupport.render(result);

        assertTrue(json.length() <= budgetProperties.getToolResultMaxChars(), "length=" + json.length());
        ToolResult parsed = jsonCodec.parse(json, ToolResult.class);
        assertTrue(parsed.values().size() >= 1 && parsed.values().size() <= 2);
    }

    /**
     * 验证调用次数用尽的提示结果。
     */
    @Test
    void shouldRenderLimitReached() {
        String json = toolSupport.renderLimitReached();
        ToolResult parsed = jsonCodec.parse(json, ToolResult.class);
        assertEquals("TOOL_LIMIT_REACHED", parsed.name());
        assertTrue(parsed.values().isEmpty());
    }
}
