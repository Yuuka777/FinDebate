package com.findebate.chat;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

/**
 * 会话标题生成。
 */
public interface ChatTitleAgent {

    /**
     * 根据用户问题生成标题并调用工具写入。
     *
     * @param question 用户问题
     * @return 模型输出
     */
    @SystemMessage("""
            你负责给对话起标题。
            规则：
            1. 必须调用 setTitle 工具提交标题，不要直接输出标题文本；
            2. 标题概括用户想了解的内容，不超过 20 个字，不要标点结尾；
            3. 只起一次标题，工具返回成功后立即结束，不要重复调用。
            """)
    String generate(@UserMessage String question);
}
