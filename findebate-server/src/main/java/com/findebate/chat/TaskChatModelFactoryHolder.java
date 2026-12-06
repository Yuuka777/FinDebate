package com.findebate.chat;

import com.findebate.llm.TaskChatModelFactory;
import dev.langchain4j.model.chat.ChatModel;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 标题模型入口，隔离对模型工厂的直接依赖。
 */
@Component
public class TaskChatModelFactoryHolder {

    @Resource
    private TaskChatModelFactory taskChatModelFactory;

    /**
     * 获取标题生成模型。
     *
     * @return 模型
     */
    public ChatModel titleModel() {
        return taskChatModelFactory.titleModel();
    }
}
