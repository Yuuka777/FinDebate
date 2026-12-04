package com.findebate.agent;

import com.findebate.common.enums.Conclusion;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 主管输出解析：正文与尾部 JSON 块分开处理。
 */
@Component
public class SupervisorOutputParser {

    /**
     * JSON 代码块起始标记。
     */
    private static final String JSON_FENCE = "```json";

    /**
     * 代码块结束标记。
     */
    private static final String FENCE = "```";

    @Resource
    private JsonCodec jsonCodec;

    /**
     * 解析主管输出。
     *
     * @param raw 流式输出的完整文本
     * @return 正文与结构化结论
     * @throws BizException 缺少 JSON 块或无法解析时抛出
     */
    public ParsedReport parse(String raw) {
        //定位最后一个 JSON 代码块
        if (StringUtils.isBlank(raw)) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "报告内容为空");
        }
        int start = raw.lastIndexOf(JSON_FENCE);
        if (start < 0) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "报告缺少结构化结论");
        }
        int bodyStart = start + JSON_FENCE.length();
        int end = raw.indexOf(FENCE, bodyStart);
        String json = end > 0 ? raw.substring(bodyStart, end) : raw.substring(bodyStart);
        //正文为 JSON 块之前的全部内容
        String markdown = raw.substring(0, start).trim();
        //解析结构化部分
        SupervisorPayload payload;
        try {
            payload = jsonCodec.parse(json.trim(), SupervisorPayload.class);
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "报告结论不是合法 JSON");
        }
        //规整结论与文本
        return new ParsedReport(markdown, toConclusion(payload.conclusion()),
                StringUtils.trimToEmpty(payload.mirrorTest()), StringUtils.trimToEmpty(payload.keyTension()));
    }

    /**
     * 把文本转换为结论枚举，非法值按待定处理。
     *
     * @param text 结论文本
     * @return 结论
     */
    private Conclusion toConclusion(String text) {
        if (StringUtils.isBlank(text)) {
            return Conclusion.GRAY;
        }
        try {
            return Conclusion.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Conclusion.GRAY;
        }
    }
}
