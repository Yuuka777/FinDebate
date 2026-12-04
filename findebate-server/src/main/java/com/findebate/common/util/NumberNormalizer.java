package com.findebate.common.util;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从文本中提取数字及其上下文，用于报告数值校验。
 */
@Component
public class NumberNormalizer {

    /**
     * 数字匹配规则，兼容千分位与小数。
     */
    private static final Pattern NUMBER_PATTERN = Pattern.compile("-?\\d[\\d,]*(?:\\.\\d+)?");

    /**
     * 上下文截取长度。
     */
    private static final int CONTEXT_LENGTH = 14;

    /**
     * 提取文本中的数字。
     *
     * @param text 文本
     * @return 数字及其上下文
     */
    public List<NumberToken> extract(String text) {
        List<NumberToken> tokens = new ArrayList<>();
        if (StringUtils.isBlank(text)) {
            return tokens;
        }
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        while (matcher.find()) {
            String raw = matcher.group().replace(",", "");
            try {
                int from = Math.max(0, matcher.start() - CONTEXT_LENGTH);
                int to = Math.min(text.length(), matcher.end() + CONTEXT_LENGTH);
                tokens.add(new NumberToken(new BigDecimal(raw), text.substring(from, to).replaceAll("\\s+", " ")));
            } catch (NumberFormatException ignored) {
                //无法解析的片段直接跳过
            }
        }
        return tokens;
    }

    /**
     * 数字与其上下文。
     *
     * @param value   数值
     * @param context 上下文片段
     */
    public record NumberToken(BigDecimal value, String context) {
    }
}
