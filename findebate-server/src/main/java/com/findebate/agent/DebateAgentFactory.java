package com.findebate.agent;

import com.findebate.common.enums.DebateSide;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 辩论 Agent 装配工厂，辩论阶段不挂工具。
 */
@Component
public class DebateAgentFactory {

    @Resource
    private PromptLoader promptLoader;

    /**
     * 装配单方辩论 Agent。
     *
     * @param side        辩论立场
     * @param model       模型实例
     * @param companyName 公司名称
     * @param focus       争议焦点
     * @return 辩论 Agent
     */
    public DebateAgent create(DebateSide side, ChatModel model, String companyName, String focus) {
        //按立场生成系统提示词
        String systemMessage = promptLoader.debatePrompt(side, companyName, focus);
        //装配模型与提示词，辩论阶段只依据材料论证
        return AiServices.builder(DebateAgent.class)
                .chatModel(model)
                .systemMessage(systemMessage)
                .build();
    }
}
