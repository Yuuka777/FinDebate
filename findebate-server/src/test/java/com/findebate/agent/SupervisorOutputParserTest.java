package com.findebate.agent;

import com.findebate.common.enums.Conclusion;
import com.findebate.common.exception.BizException;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 主管输出解析测试。
 */
@SpringBootTest
class SupervisorOutputParserTest {

    @Resource
    private SupervisorOutputParser supervisorOutputParser;

    /**
     * 验证正文与 JSON 块分离。
     */
    @Test
    void shouldSplitMarkdownAndJson() {
        ParsedReport report = supervisorOutputParser.parse(
                "## 判断\n证据充分，可建仓。\n\n```json\n"
                        + "{\"conclusion\":\"PASS\",\"mirrorTest\":\"若需求提前见顶\",\"keyTension\":\"确定性已被价格反映\"}\n```");

        assertEquals(Conclusion.PASS, report.conclusion());
        assertTrue(report.markdown().startsWith("## 判断"));
        assertTrue(!report.markdown().contains("conclusion"));
        assertEquals("若需求提前见顶", report.mirrorTest());
    }

    /**
     * 验证非法结论按待定处理。
     */
    @Test
    void shouldFallbackToGray() {
        ParsedReport report = supervisorOutputParser.parse(
                "正文\n```json\n{\"conclusion\":\"BUY\",\"mirrorTest\":\"x\",\"keyTension\":\"y\"}\n```");
        assertEquals(Conclusion.GRAY, report.conclusion());
    }

    /**
     * 验证缺少 JSON 块被拒绝。
     */
    @Test
    void shouldRejectMissingJson() {
        assertThrows(BizException.class, () -> supervisorOutputParser.parse("只有正文，没有结论"));
        assertThrows(BizException.class, () -> supervisorOutputParser.parse(""));
    }
}
