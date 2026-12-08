package com.findebate.common.json;

import org.apache.commons.lang3.StringUtils;

/**
 * 从模型输出中截取 JSON 对象，按括号配对与字符串状态扫描。
 */
public final class JsonExtractor {

    private JsonExtractor() {
    }

    /**
     * 截取第一个完整的 JSON 对象。
     *
     * @param raw 模型原始输出
     * @return JSON 文本，找不到对象时返回 null
     */
    public static String extractObject(String raw) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        int start = raw.indexOf('{');
        if (start < 0) {
            return null;
        }
        //扫描括号配对，字符串内部的括号不计数
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int index = start; index < raw.length(); index++) {
            char current = raw.charAt(index);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (current == '\\') {
                    escaped = true;
                } else if (current == '"') {
                    inString = false;
                }
                continue;
            }
            if (current == '"') {
                inString = true;
            } else if (current == '{') {
                depth++;
            } else if (current == '}') {
                depth--;
                if (depth == 0) {
                    return raw.substring(start, index + 1);
                }
            }
        }
        //对象没有闭合时退回最后一个右括号，交给反序列化判断
        int end = raw.lastIndexOf('}');
        return end > start ? raw.substring(start, end + 1) : null;
    }
}
