package com.findebate.agent;

import com.findebate.common.enums.DebateSide;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.mapper.IndustryRuleMapper;
import jakarta.annotation.Resource;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * 提示词加载器，启动时按视角与辩论立场读取各自的提示词文件。
 */
@Slf4j
@Component
public class PromptLoader {

    /**
     * 视角提示词目录。
     */
    private static final String PERSPECTIVE_DIRECTORY = "prompts/perspective/";

    /**
     * 辩论提示词目录。
     */
    private static final String DEBATE_DIRECTORY = "prompts/debate/";

    /**
     * 提示词文件后缀。
     */
    private static final String PROMPT_SUFFIX = ".md";

    /**
     * 多方提示词文件名。
     */
    private static final String BULL_FILE = "bull";

    /**
     * 空方提示词文件名。
     */
    private static final String BEAR_FILE = "bear";

    /**
     * 主管提示词路径。
     */
    private static final String SUPERVISOR_PROMPT = "prompts/supervisor.md";

    /**
     * 对话解读提示词路径。
     */
    private static final String CHAT_PROMPT = "prompts/chat.md";

    /**
     * 公司名称占位符。
     */
    private static final String PLACEHOLDER_COMPANY_NAME = "{{companyName}}";

    /**
     * 公司代码占位符。
     */
    private static final String PLACEHOLDER_COMPANY_CODE = "{{companyCode}}";

    /**
     * 争议焦点占位符。
     */
    private static final String PLACEHOLDER_FOCUS = "{{focus}}";

    /**
     * 行业规则持久层。
     */
    @Resource
    private IndustryRuleMapper industryRuleMapper;

    /**
     * 视角与提示词模板的对应关系。
     */
    private final Map<PerspectiveType, String> perspectiveTemplates = new EnumMap<>(PerspectiveType.class);

    /**
     * 辩论立场与提示词模板的对应关系。
     */
    private final Map<DebateSide, String> debateTemplates = new EnumMap<>(DebateSide.class);

    /**
     * 主管提示词。
     */
    private String supervisorTemplate;

    /**
     * 对话解读提示词。
     */
    private String chatTemplate;

    /**
     * 启动时加载全部提示词。
     */
    @PostConstruct
    public void load() {
        //逐个视角读取提示词文件
        for (PerspectiveType type : PerspectiveType.values()) {
            String path = PERSPECTIVE_DIRECTORY + configKey(type) + PROMPT_SUFFIX;
            perspectiveTemplates.put(type, read(path));
        }
        //读取多空双方提示词
        debateTemplates.put(DebateSide.BULL, read(DEBATE_DIRECTORY + BULL_FILE + PROMPT_SUFFIX));
        debateTemplates.put(DebateSide.BEAR, read(DEBATE_DIRECTORY + BEAR_FILE + PROMPT_SUFFIX));
        //读取主管提示词
        supervisorTemplate = read(SUPERVISOR_PROMPT);
        //读取对话解读提示词
        chatTemplate = read(CHAT_PROMPT);
        //记录加载结果
        log.info("提示词加载完成，视角={}，辩论立场={}", perspectiveTemplates.size(), debateTemplates.size());
    }

    /**
     * 生成指定视角的系统提示词。
     *
     * @param type        分析视角
     * @param companyName 公司名称
     * @param companyCode 股票代码
     * @param industry    行业名
     * @return 系统提示词
     */
    public String perspectivePrompt(PerspectiveType type, String companyName, String companyCode,
                                    String industry) {
        //替换目标公司占位符
        String prompt = perspectiveTemplates.get(type)
                .replace(PLACEHOLDER_COMPANY_NAME, companyName)
                .replace(PLACEHOLDER_COMPANY_CODE, companyCode);
        //追加本行业的财务口径规则
        return appendIndustryRules(prompt, industry);
    }

    /**
     * 追加行业规则，没有配置时原样返回。
     *
     * @param prompt   系统提示词
     * @param industry 行业名
     * @return 追加后的提示词
     */
    private String appendIndustryRules(String prompt, String industry) {
        var rules = industryRuleMapper.selectTextsByIndustry(industry);
        if (rules.isEmpty()) {
            return prompt;
        }
        StringBuilder builder = new StringBuilder(prompt);
        builder.append("\n\n行业约束（本行业通用常识，必须遵守，与上述判断依据冲突时以本约束为准）：\n");
        for (String rule : rules) {
            builder.append("- ").append(rule).append("\n");
        }
        return builder.toString();
    }

    /**
     * 生成指定立场的辩论提示词。
     *
     * @param side        辩论立场
     * @param companyName 公司名称
     * @param focus       争议焦点
     * @return 系统提示词
     */
    public String debatePrompt(DebateSide side, String companyName, String focus) {
        //替换公司与焦点占位符
        return debateTemplates.get(side)
                .replace(PLACEHOLDER_COMPANY_NAME, companyName)
                .replace(PLACEHOLDER_FOCUS, focus);
    }

    /**
     * 获取主管系统提示词。
     *
     * @return 系统提示词
     */
    public String supervisorPrompt() {
        return supervisorTemplate;
    }

    /**
     * 获取对话解读系统提示词。
     *
     * @return 系统提示词
     */
    public String chatPrompt() {
        return chatTemplate;
    }

    /**
     * 把视角枚举转换为文件名，如 LONG_TERM 转为 long-term。
     *
     * @param type 分析视角
     * @return 文件名
     */
    private String configKey(PerspectiveType type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * 读取类路径下的文本文件。
     *
     * @param path 文件路径
     * @return 文件内容
     */
    private String read(String path) {
        //读取提示词文件内容
        try (InputStream input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("提示词读取失败：" + path, e);
        }
    }
}
