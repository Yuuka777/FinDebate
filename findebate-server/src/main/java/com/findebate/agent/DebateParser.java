package com.findebate.agent;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.common.json.JsonExtractor;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 辩论输出解析，抽取论据数组并限制长度。
 */
@Component
public class DebateParser {

    /**
     * 最少论据条数。
     */
    private static final int MIN_ARGS = 1;

    /**
     * 最多论据条数。
     */
    private static final int MAX_ARGS = 2;

    /**
     * 单条论据最大字符数。
     */
    private static final int MAX_ARG_LENGTH = 100;

    @Resource
    private JsonCodec jsonCodec;

    /**
     * 解析模型输出为论据列表。
     *
     * @param raw 模型原始输出
     * @return 论据列表
     * @throws BizException 输出非法或缺少论据时抛出
     */
    public List<String> parse(String raw) {
        //截取 JSON 主体
        String json = extractJson(raw);
        //按显式类型反序列化
        DebatePayload payload;
        try {
            payload = jsonCodec.parse(json, DebatePayload.class);
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "辩论输出不是合法 JSON");
        }
        //校验论据存在
        if (payload.args() == null || payload.args().size() < MIN_ARGS) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "辩论输出缺少论据");
        }
        //限制条数与长度
        return payload.args().stream()
                .limit(MAX_ARGS)
                .map(argument -> StringUtils.abbreviate(argument, MAX_ARG_LENGTH))
                .toList();
    }

    /**
     * 从输出中截取 JSON 主体。
     *
     * @param raw 模型原始输出
     * @return JSON 字符串
     */
    private String extractJson(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "辩论输出为空");
        }
        //按括号配对截取，字符串内的括号不参与计数
        String json = JsonExtractor.extractObject(raw);
        if (json == null) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "辩论输出中没有 JSON 对象");
        }
        return json;
    }
}
