package com.findebate.common.enums;

/**
 * 输出档位，决定各阶段的输出上限与是否允许开启思考模式。
 */
public enum OutputLevel {

    /**
     * 精简档，输出上限最小，不允许开启思考。
     */
    LOW("精简", 800, 500, 1800, 700),

    /**
     * 标准档，默认档位。
     */
    MID("标准", 1200, 800, 2800, 1000),

    /**
     * 充足档，输出上限最大。
     */
    HIGH("充足", 2000, 1200, 3600, 1400);

    /**
     * 展示名
     */
    private final String displayName;

    /**
     * 视角研究的输出上限
     */
    private final int researchTokens;

    /**
     * 单方辩论的输出上限
     */
    private final int debateTokens;

    /**
     * 主管研判的输出上限
     */
    private final int supervisorTokens;

    /**
     * 对话解读的输出上限
     */
    private final int chatTokens;

    OutputLevel(String displayName, int researchTokens, int debateTokens, int supervisorTokens,
                int chatTokens) {
        this.displayName = displayName;
        this.researchTokens = researchTokens;
        this.debateTokens = debateTokens;
        this.supervisorTokens = supervisorTokens;
        this.chatTokens = chatTokens;
    }

    /**
     * 获取展示名。
     *
     * @return 展示名
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 获取视角研究的输出上限。
     *
     * @return Token 数
     */
    public int getResearchTokens() {
        return researchTokens;
    }

    /**
     * 获取单方辩论的输出上限。
     *
     * @return Token 数
     */
    public int getDebateTokens() {
        return debateTokens;
    }

    /**
     * 获取主管研判的输出上限。
     *
     * @return Token 数
     */
    public int getSupervisorTokens() {
        return supervisorTokens;
    }

    /**
     * 获取对话解读的输出上限。
     *
     * @return Token 数
     */
    public int getChatTokens() {
        return chatTokens;
    }

    /**
     * 判断该档位是否允许开启思考模式。
     *
     * @return 允许时为 true
     */
    public boolean supportsThinking() {
        return this != LOW;
    }
}
