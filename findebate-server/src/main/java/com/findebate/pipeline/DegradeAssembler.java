package com.findebate.pipeline;

import com.findebate.agent.ParsedReport;
import com.findebate.common.enums.Conclusion;
import com.findebate.datasource.CompanyData;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.PriceRange;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * 降级报告装配：主管不可用时，用已有材料拼一份可读报告。
 */
@Component
public class DegradeAssembler {

    /**
     * 降级报告标题。
     */
    private static final String TITLE = "## 降级报告\n\n";

    /**
     * 降级说明。
     */
    private static final String NOTICE = "本次未能完成主管综合研判，以下内容由系统按已有材料整理，仅供排查与参考，不构成结论。\n\n";

    /**
     * 镜像测试缺失说明。
     */
    private static final String MIRROR_TEST = "降级报告未经过主管研判，镜像测试缺失。";

    /**
     * 装配降级报告。
     *
     * @param company    公司数据
     * @param views      已产出的视角结果
     * @param debate     辩论结果，可能为空
     * @param priceRange 价格区间
     * @param reasons    降级原因
     * @return 解析后的降级报告
     */
    public ParsedReport assemble(CompanyData company, List<PerspectiveVO> views, DebateVO debate,
                                 PriceRange priceRange, List<String> reasons) {
        StringBuilder markdown = new StringBuilder(TITLE).append(NOTICE);
        //目标公司
        markdown.append("目标公司：").append(company.getName())
                .append("（").append(company.getCode()).append("）\n\n");
        //视角结论
        markdown.append("### 视角结论\n");
        for (PerspectiveVO view : views) {
            markdown.append("- **").append(view.name()).append(" ").append(view.score())
                    .append("**：").append(view.claim()).append("\n");
        }
        //辩论焦点
        if (debate != null && debate.triggered()) {
            markdown.append("\n### 辩论焦点\n").append(debate.focus()).append("\n");
        }
        //价格区间
        if (priceRange != null && priceRange.balanced() != null) {
            markdown.append("\n### 价格区间\n")
                    .append("保守 ").append(priceRange.conservative()).append(" 元，稳健 ")
                    .append(priceRange.balanced()).append(" 元，激进 ")
                    .append(priceRange.aggressive()).append(" 元。\n");
        }
        //降级原因
        markdown.append("\n### 降级原因\n");
        for (String reason : reasons) {
            markdown.append("- ").append(reason).append("\n");
        }
        return new ParsedReport(markdown.toString(), Conclusion.GRAY, MIRROR_TEST, keyTension(views));
    }

    /**
     * 用最高分与最低分视角描述未能弥合的分歧。
     *
     * @param views 视角结果
     * @return 关键矛盾描述
     */
    private String keyTension(List<PerspectiveVO> views) {
        if (views == null || views.size() < 2) {
            return "可用视角不足，无法判断关键矛盾。";
        }
        PerspectiveVO high = views.stream()
                .max(Comparator.comparing(PerspectiveVO::score))
                .orElseThrow();
        PerspectiveVO low = views.stream()
                .min(Comparator.comparing(PerspectiveVO::score))
                .orElseThrow();
        BigDecimal gap = high.score().subtract(low.score());
        return "最高 " + high.name() + " " + high.score() + " 与最低 " + low.name() + " " + low.score()
                + "（相差 " + gap.toPlainString() + " 分）之间的分歧未被综合。";
    }
}
