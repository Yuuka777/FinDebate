package com.findebate.agent;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.common.json.JsonExtractor;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 视角输出解析，抽出 JSON 并校验评分与论据长度。
 */
@Slf4j
@Component
public class PerspectiveParser {

    /**
     * 允许的最少论据条数。
     */
    private static final int MIN_ARGUMENTS = 1;

    /**
     * 允许的最多论据条数。
     */
    private static final int MAX_ARGUMENTS = 3;

    /**
     * 单条论据最大字符数。
     */
    private static final int MAX_ARGUMENT_LENGTH = 80;

    /**
     * 主张最大字符数。
     */
    private static final int MAX_CLAIM_LENGTH = 40;

    /**
     * 盲点最大字符数。
     */
    private static final int MAX_BLIND_SPOT_LENGTH = 60;

    /**
     * 评分下限。
     */
    private static final BigDecimal MIN_SCORE = new BigDecimal("1.0");

    /**
     * 评分上限。
     */
    private static final BigDecimal MAX_SCORE = new BigDecimal("5.0");

    @Resource
    private JsonCodec jsonCodec;

    /**
     * 解析模型输出为视角结果。
     *
     * @param raw 模型原始输出
     * @return 规整后的视角结果
     * @throws BizException 输出中找不到合法 JSON 或字段缺失时抛出
     */
    public PerspectivePayload parse(String raw) {
        //截取 JSON 主体
        String json = extractJson(raw);
        //按显式类型反序列化
        PerspectivePayload payload;
        try {
            payload = jsonCodec.parse(json, PerspectivePayload.class);
        } catch (RuntimeException e) {
            //记录截取到的片段，便于定位模型输出格式问题
            log.warn("视角 JSON 解析失败，片段={}", StringUtils.abbreviate(json, 400));
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "视角输出不是合法 JSON");
        }
        //校验必填字段
        if (payload.score() == null) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "视角输出缺少评分");
        }
        if (payload.arguments() == null || payload.arguments().size() < MIN_ARGUMENTS) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "视角输出缺少论据");
        }
        //规整评分与论据
        BigDecimal score = clampScore(payload.score());
        List<String> arguments = payload.arguments().stream()
                .limit(MAX_ARGUMENTS)
                .map(argument -> StringUtils.abbreviate(argument, MAX_ARGUMENT_LENGTH))
                .toList();
        //主张缺失时用首条论据兜底
        String claim = StringUtils.abbreviate(StringUtils.trimToEmpty(payload.claim()), MAX_CLAIM_LENGTH);
        if (StringUtils.isBlank(claim)) {
            claim = StringUtils.abbreviate(arguments.getFirst(), MAX_CLAIM_LENGTH);
        }
        String blindSpot = StringUtils.abbreviate(StringUtils.defaultString(payload.blindSpot()),
                MAX_BLIND_SPOT_LENGTH);
        return new PerspectivePayload(score, claim, arguments, blindSpot);
    }

    /**
     * 从输出中截取 JSON 主体。
     *
     * @param raw 模型原始输出
     * @return JSON 字符串
     */
    private String extractJson(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "视角输出为空");
        }
        //按括号配对截取，字符串内的括号不参与计数
        String json = JsonExtractor.extractObject(raw);
        if (json == null) {
            throw new BizException(ErrorCode.JSON_PARSE_FAILED, "视角输出中没有 JSON 对象");
        }
        return json;
    }

    /**
     * 把评分限制在 1.0 到 5.0 并保留一位小数。
     *
     * @param score 原始评分
     * @return 规整后的评分
     */
    private BigDecimal clampScore(BigDecimal score) {
        BigDecimal normalized = score.setScale(1, RoundingMode.HALF_UP);
        if (normalized.compareTo(MIN_SCORE) < 0) {
            return MIN_SCORE;
        }
        if (normalized.compareTo(MAX_SCORE) > 0) {
            return MAX_SCORE;
        }
        return normalized;
    }
}
