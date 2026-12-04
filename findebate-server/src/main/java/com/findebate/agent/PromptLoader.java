package com.findebate.agent;

import com.findebate.common.enums.DebateSide;
import com.findebate.common.enums.PerspectiveType;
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
        //记录加载结果
        log.info("提示词加载完成，视角={}，辩论立场={}", perspectiveTemplates.size(), debateTemplates.size());
    }

    /**
     * 生成指定视角的系统提示词。
     *
     * @param type        分析视角
     * @param companyName 公司名称
     * @param companyCode 股票代码
     * @return 系统提示词
     */
    public String perspectivePrompt(PerspectiveType type, String companyName, String companyCode) {
        //替换目标公司占位符
        return perspectiveTemplates.get(type)
                .replace(PLACEHOLDER_COMPANY_NAME, companyName)
                .replace(PLACEHOLDER_COMPANY_CODE, companyCode);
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
