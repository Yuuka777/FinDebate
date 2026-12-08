package com.findebate.model.dto;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.OutputLevel;
import com.findebate.common.exception.BizException;

import java.util.Locale;

/**
 * 生成参数：是否开启思考模式与输出档位。
 *
 * @param thinking 是否开启思考模式
 * @param level    输出档位
 */
public record GenerationOptions(boolean thinking, OutputLevel level) {

    /**
     * 思考模式下的预算放大系数。
     */
    public static final double THINKING_BUDGET_SCALE = 1.5;

    /**
     * 思考模式下输出上限的放大倍数，思考内容与正文共用额度。
     */
    private static final int THINKING_TOKEN_MULTIPLIER = 2;

    /**
     * 规整档位为空的情况。
     */
    public GenerationOptions {
        if (level == null) {
            level = OutputLevel.MID;
        }
    }

    /**
     * 默认参数：关闭思考、标准档。
     *
     * @return 生成参数
     */
    public static GenerationOptions defaults() {
        return new GenerationOptions(false, OutputLevel.MID);
    }

    /**
     * 由前端入参构造，档位按名称解析。
     *
     * @param thinking 是否开启思考，为空按关闭处理
     * @param level    档位名称，为空按标准档处理
     * @return 生成参数
     */
    public static GenerationOptions of(Boolean thinking, String level) {
        return new GenerationOptions(Boolean.TRUE.equals(thinking), parseLevel(level));
    }

    /**
     * 解析档位名称，无法识别时按标准档处理。
     *
     * @param level 档位名称
     * @return 输出档位
     */
    public static OutputLevel parseLevel(String level) {
        if (level == null || level.isBlank()) {
            return OutputLevel.MID;
        }
        try {
            return OutputLevel.valueOf(level.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return OutputLevel.MID;
        }
    }

    /**
     * 校验组合是否合法，思考模式要求档位不低于标准档。
     */
    public void validate() {
        if (thinking && !level.supportsThinking()) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "开启思考模式时输出上限需选择" + OutputLevel.MID.getDisplayName() + "及以上");
        }
    }

    /**
     * 计算预算放大系数，思考模式下放大预算池。
     *
     * @return 放大系数
     */
    public double budgetScale() {
        return thinking ? THINKING_BUDGET_SCALE : 1.0d;
    }

    /**
     * 视角研究的实际输出上限。
     *
     * @return Token 数
     */
    public int researchTokens() {
        return headroom(level.getResearchTokens());
    }

    /**
     * 单方辩论的实际输出上限。
     *
     * @return Token 数
     */
    public int debateTokens() {
        return headroom(level.getDebateTokens());
    }

    /**
     * 主管研判的实际输出上限。
     *
     * @return Token 数
     */
    public int supervisorTokens() {
        return headroom(level.getSupervisorTokens());
    }

    /**
     * 对话解读的实际输出上限。
     *
     * @return Token 数
     */
    public int chatTokens() {
        return headroom(level.getChatTokens());
    }

    /**
     * 为思考内容预留输出额度。
     *
     * @param base 档位额定值
     * @return 实际上限
     */
    private int headroom(int base) {
        return thinking ? base * THINKING_TOKEN_MULTIPLIER : base;
    }
}
