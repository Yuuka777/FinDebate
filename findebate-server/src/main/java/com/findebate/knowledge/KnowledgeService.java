package com.findebate.knowledge;

import com.findebate.datasource.CompanyData;
import com.findebate.llm.EmbeddingService;
import com.findebate.model.vo.ReportVO;
import com.findebate.properties.VectorProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * 知识库业务：写报告摘要、召回同行业参考、记录数值校验错误。
 *
 * <p>所有方法都吞掉异常：知识库是增强能力，任何失败都不应影响主流程。</p>
 */
@Slf4j
@Component
public class KnowledgeService {

    /**
     * 报告类型。
     */
    private static final String TYPE_REPORT = "report";

    /**
     * 错误样本类型。
     */
    private static final String TYPE_ERROR = "error";

    /**
     * 摘要最大字符数。
     */
    private static final int SUMMARY_LENGTH = 300;

    /**
     * 参考文本中摘要的最大字符数。
     */
    private static final int REFERENCE_LENGTH = 120;

    /**
     * 错误样本最多召回条数。
     */
    private static final int MAX_ERROR_HINTS = 2;

    @Resource
    private KnowledgeStore knowledgeStore;
    @Resource
    private EmbeddingService embeddingService;
    @Resource
    private VectorProperties vectorProperties;

    /**
     * 写入一条报告摘要。
     *
     * @param taskId   任务主键
     * @param company  公司数据
     * @param report   结构化报告
     * @param markdown 报告正文
     */
    public void rememberReport(Long taskId, CompanyData company, ReportVO report, String markdown) {
        if (!embeddingService.enabled()) {
            return;
        }
        try {
            String summary = StringUtils.abbreviate(plain(markdown), SUMMARY_LENGTH);
            String text = company.getName() + " " + company.getIndustry() + " "
                    + report.conclusionName() + " " + summary;
            float[] vector = embeddingService.embed(text);
            if (vector == null) {
                return;
            }
            knowledgeStore.save(new KnowledgeEntry(TYPE_REPORT, taskId, company.getCode(), company.getName(),
                    company.getIndustry(), report.conclusionName(), summary, safePrice(company),
                    Instant.now().getEpochSecond(), VectorMath.toBase64(vector)));
            log.info("报告知识已写入，taskId={}，industry={}，count={}",
                    taskId, company.getIndustry(), knowledgeStore.count(TYPE_REPORT, company.getIndustry()));
        } catch (RuntimeException e) {
            log.warn("报告知识写入失败，taskId={}，reason={}", taskId, e.getMessage());
        }
    }

    /**
     * 召回同行业历史报告，作为主管的对照材料。
     *
     * @param industry      行业
     * @param companyCode   当前公司代码
     * @param excludeTaskId 需要排除的任务主键，通常是本次任务
     * @param currentPrice  当前股价
     * @param queryText     查询文本，由公司名、行业与视角主张拼接
     * @return 参考文本，没有可用知识时返回空列表
     */
    public List<String> recallReferences(String industry, String companyCode, Long excludeTaskId,
                                         BigDecimal currentPrice, String queryText) {
        if (!embeddingService.enabled()) {
            return List.of();
        }
        try {
            float[] query = embeddingService.embed(queryText);
            if (query == null) {
                return List.of();
            }
            long now = Instant.now().getEpochSecond();
            List<String> recalled = knowledgeStore.findByIndustry(TYPE_REPORT, industry).stream()
                    .filter(entry -> excludeTaskId == null || !excludeTaskId.equals(entry.taskId()))
                    .filter(entry -> fresh(entry, now))
                    .filter(entry -> !companyCode.equals(entry.companyCode())
                            || priceClose(entry.price(), currentPrice))
                    .map(entry -> new Scored(entry, VectorMath.cosine(query, VectorMath.fromBase64(entry.vector()))))
                    .filter(scored -> scored.score() >= vectorProperties.getSimilarityThreshold())
                    .sorted(Comparator.comparingDouble(Scored::score).reversed())
                    .limit(Math.max(vectorProperties.getMaxRecall(), 1))
                    .map(scored -> format(scored.entry()))
                    .toList();
            log.info("历史报告召回，industry={}，company={}，count={}", industry, companyCode, recalled.size());
            return recalled;
        } catch (RuntimeException e) {
            log.warn("历史报告召回失败，industry={}，reason={}", industry, e.getMessage());
            return List.of();
        }
    }

    /**
     * 记录一次数值校验失败，作为负面知识。
     *
     * @param taskId     任务主键
     * @param company    公司数据
     * @param violations 无来源数字说明
     */
    public void rememberNumericError(Long taskId, CompanyData company, List<String> violations) {
        if (violations == null || violations.isEmpty()) {
            return;
        }
        try {
            String summary = StringUtils.abbreviate(String.join("；", violations), SUMMARY_LENGTH);
            knowledgeStore.save(new KnowledgeEntry(TYPE_ERROR, taskId, company.getCode(), company.getName(),
                    company.getIndustry(), null, summary, safePrice(company),
                    Instant.now().getEpochSecond(), null));
            log.info("数值错误样本已写入，taskId={}，industry={}", taskId, company.getIndustry());
        } catch (RuntimeException e) {
            log.warn("错误样本写入失败，taskId={}，reason={}", taskId, e.getMessage());
        }
    }

    /**
     * 召回同行业最近的错误样本。
     *
     * @param industry 行业
     * @return 提示文本，没有记录时返回空列表
     */
    public List<String> recallErrorHints(String industry) {
        try {
            return knowledgeStore.findByIndustry(TYPE_ERROR, industry).stream()
                    .sorted(Comparator.comparingLong(KnowledgeEntry::createdAt).reversed())
                    .limit(MAX_ERROR_HINTS)
                    .map(entry -> formatDate(entry.createdAt()) + " 曾出现：" + entry.summary())
                    .toList();
        } catch (RuntimeException e) {
            log.warn("错误样本召回失败，industry={}，reason={}", industry, e.getMessage());
            return List.of();
        }
    }

    /**
     * 判断知识是否在有效期内。
     *
     * @param entry 知识条目
     * @param now   当前时间戳
     * @return 有效时为 true
     */
    private boolean fresh(KnowledgeEntry entry, long now) {
        int days = vectorProperties.getMaxAgeDays();
        if (days <= 0) {
            return true;
        }
        return entry.createdAt() >= now - (long) days * 24 * 3600;
    }

    /**
     * 判断知识生成时的价格与当前价格是否接近。
     *
     * @param savedPrice   生成时股价
     * @param currentPrice 当前股价
     * @return 偏离在允许范围内时为 true
     */
    private boolean priceClose(BigDecimal savedPrice, BigDecimal currentPrice) {
        if (savedPrice == null || currentPrice == null || currentPrice.signum() <= 0) {
            return true;
        }
        BigDecimal deviation = savedPrice.subtract(currentPrice).abs()
                .divide(currentPrice, 6, java.math.RoundingMode.HALF_UP);
        return deviation.compareTo(BigDecimal.valueOf(vectorProperties.getMaxPriceDeviation())) <= 0;
    }

    /**
     * 格式化参考文本。
     *
     * @param entry 知识条目
     * @return 参考文本
     */
    private String format(KnowledgeEntry entry) {
        return formatDate(entry.createdAt()) + " " + entry.companyName() + " "
                + entry.conclusion() + "：" + StringUtils.abbreviate(entry.summary(), REFERENCE_LENGTH);
    }

    /**
     * 时间戳转日期文本。
     *
     * @param epochSecond 时间戳
     * @return yyyy-MM-dd
     */
    private String formatDate(long epochSecond) {
        return LocalDate.ofInstant(Instant.ofEpochSecond(epochSecond), ZoneId.systemDefault()).toString();
    }

    /**
     * 去掉 Markdown 标记，便于向量化与展示。
     *
     * @param markdown 正文
     * @return 纯文本
     */
    private String plain(String markdown) {
        if (markdown == null) {
            return "";
        }
        return markdown.replaceAll("[#*>`]", "").replaceAll("\\s+", " ").trim();
    }

    /**
     * 读取股价，缺失时返回 null。
     *
     * @param company 公司数据
     * @return 股价
     */
    private BigDecimal safePrice(CompanyData company) {
        return company.getQuote() == null ? null : company.getQuote().getPrice();
    }

    /**
     * 带相似度的知识条目。
     *
     * @param entry 条目
     * @param score 相似度
     */
    private record Scored(KnowledgeEntry entry, double score) {
    }
}
