package com.findebate.agent;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.tool.FinancialTools;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 视角 Agent 装配工厂。
 */
@Component
public class PerspectiveAgentFactory {

    @Resource
    private PromptLoader promptLoader;

    /**
     * 装配一个视角 Agent。
     *
     * @param type        分析视角
     * @param model       模型实例
     * @param tools       财务工具
     * @param companyName 公司名称
     * @param companyCode 股票代码
     * @param industry    行业名
     * @return 视角 Agent
     */
    public PerspectiveAgent create(PerspectiveType type, ChatModel model, FinancialTools tools,
                                   String companyName, String companyCode, String industry) {
        //按视角生成系统提示词，含行业约束
        String systemMessage = promptLoader.perspectivePrompt(type, companyName, companyCode, industry);
        //装配模型、提示词与工具，生成接口实现
        return AiServices.builder(PerspectiveAgent.class)
                .chatModel(model)
                .systemMessage(systemMessage)
                .tools(tools)
                .build();
    }
}
