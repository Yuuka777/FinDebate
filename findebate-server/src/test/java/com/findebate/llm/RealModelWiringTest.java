package com.findebate.llm;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * 真实模型装配测试，只验证构建成功，不发起调用。
 */
@SpringBootTest
class RealModelWiringTest {

    @Resource
    private TaskChatModelFactory modelFactory;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 验证非桩模式下能构建出 OpenAI 兼容模型。
     */
    @Test
    void shouldBuildOpenAiChatModel() {
        ChatModel model = modelFactory.researchModel(new TaskBudget(budgetProperties), PerspectiveType.VALUATION,
                GenerationOptions.defaults());
        assertInstanceOf(OpenAiChatModel.class, model);
    }
}
