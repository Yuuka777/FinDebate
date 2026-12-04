package com.findebate.pipeline;

import com.findebate.common.util.NumberNormalizer;
import com.findebate.datasource.AnnualFinancial;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.common.util.NumberNormalizer.NumberToken;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.PriceRange;
import com.findebate.properties.ReportValidateProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 报告数值校验：正文中的数字必须在合法池内能找到来源。
 */
@Slf4j
@Component
public class ReportValidator {

    /**
     * 允许的无来源数字个数，超过即判定不通过。
     */
    private static final int MAX_VIOLATIONS = 3;

    /**
     * 评分与序号的整数上界。
     */
    private static final int SCORE_UPPER = 5;

    /**
     * 年份区间起点。
     */
    private static final int YEAR_FROM = 1900;

    /**
     * 年份区间终点。
     */
    private static final int YEAR_TO = 2100;

    /**
     * 出现在报告里的固定档位，本身就合法。
     */
    private static final List<BigDecimal> CONSTANT_POOL = List.of(
            new BigDecimal("21.2"), new BigDecimal("24.8"), new BigDecimal("30.0"), new BigDecimal("100"));

    @Resource
    private NumberNormalizer numberNormalizer;
    @Resource
    private ReportValidateProperties reportValidateProperties;
    @Resource
    private CompanyRepository companyRepository;

    /**
     * 校验报告正文中的数字。
     *
     * @param markdown   报告正文
     * @param views      四个视角结果
     * @param debate     辩论结果，可能为空
     * @param priceRange 价格区间
     * @return 校验结果
     */
    public ValidationResult validate(String markdown, CompanyData company, List<PerspectiveVO> views,
                                     DebateVO debate, PriceRange priceRange) {
        //构建合法数值池，先放不经过模型的真值
        List<BigDecimal> pool = buildPool(company, views, debate, priceRange);
        //逐个检查正文数字
        List<String> violations = new ArrayList<>();
        int checked = 0;
        for (NumberToken token : numberNormalizer.extract(markdown)) {
            if (checked >= reportValidateProperties.getMaxCheckItems()) {
                break;
            }
            if (ignorable(token.value())) {
                continue;
            }
            checked++;
            if (!inPool(token.value(), pool)) {
                violations.add(token.value().toPlainString() + "（" + token.context() + "）");
            }
        }
        //超过容忍个数即判定失败
        boolean passed = violations.size() <= MAX_VIOLATIONS;
        log.info("报告数值校验，poolSize={}，checked={}，violations={}，passed={}，sample={}",
                pool.size(), checked, violations.size(), passed, violations.stream().limit(3).toList());
        return new ValidationResult(passed, checked, List.copyOf(violations));
    }

    /**
     * 构建合法数值池，来源为四个视角、辩论与价格区间。
     *
     * @param views      四个视角结果
     * @param debate     辩论结果
     * @param priceRange 价格区间
     * @return 数值池
     */
    private List<BigDecimal> buildPool(CompanyData company, List<PerspectiveVO> views, DebateVO debate,
                                       PriceRange priceRange) {
        List<BigDecimal> pool = new ArrayList<>(CONSTANT_POOL);
        //数据源真值，不经过模型
        addTruthNumbers(pool, company);
        //视角的评分、主张、论据、盲点
        for (PerspectiveVO view : views) {
            addIfPresent(pool, view.score());
            addNumbers(pool, view.claim());
            view.arguments().forEach(argument -> addNumbers(pool, argument));
            addNumbers(pool, view.blindSpot());
        }
        //辩论焦点与双方论据
        if (debate != null && debate.triggered()) {
            addNumbers(pool, debate.focus());
            debate.bullArgs().forEach(argument -> addNumbers(pool, argument));
            debate.bearArgs().forEach(argument -> addNumbers(pool, argument));
        }
        //价格区间与依据
        if (priceRange != null) {
            addIfPresent(pool, priceRange.conservative());
            addIfPresent(pool, priceRange.balanced());
            addIfPresent(pool, priceRange.aggressive());
            addNumbers(pool, priceRange.basis());
        }
        return pool;
    }


    /**
     * 把数据源中的原始数字与派生指标加入池，不经过任何模型。
     *
     * @param pool    数值池
     * @param company 公司数据
     */
    private void addTruthNumbers(List<BigDecimal> pool, CompanyData company) {
        if (company == null) {
            return;
        }
        //行情快照
        BigDecimal price = company.getQuote() == null ? null : company.getQuote().getPrice();
        BigDecimal shares = company.getQuote() == null ? null : company.getQuote().getSharesYi();
        addIfPresent(pool, price);
        addIfPresent(pool, shares);
        //市值与行情派生指标
        BigDecimal marketCap = null;
        if (price != null && shares != null) {
            marketCap = price.multiply(shares).setScale(2, RoundingMode.HALF_UP);
            addIfPresent(pool, marketCap);
        }
        //逐年度原始数据与派生指标
        for (AnnualFinancial annual : company.getAnnual()) {
            addIfPresent(pool, annual.getRevenueYi());
            addIfPresent(pool, annual.getNetProfitYi());
            addIfPresent(pool, annual.getOcfYi());
            addIfPresent(pool, annual.getEquityYi());
            addIfPresent(pool, annual.getTotalDebtYi());
            addIfPresent(pool, annual.getGrossMarginPct());
            addIfPresent(pool, annual.getEps());
            addRatio(pool, price, annual.getEps(), 2);
            addRatio(pool, marketCap, annual.getOcfYi(), 2, true);
            addDebtRatio(pool, annual);
            addBookValueRatio(pool, price, annual, shares);
        }
        //同业公司的关键数字
        if (company.getPeers() != null) {
            for (String peer : company.getPeers()) {
                CompanyData other = companyRepository.find(peer);
                if (other == null || other.getAnnual().isEmpty()) {
                    continue;
                }
                AnnualFinancial latest = other.getAnnual().getLast();
                addIfPresent(pool, latest.getGrossMarginPct());
                addIfPresent(pool, latest.getRevenueYi());
                addIfPresent(pool, latest.getNetProfitYi());
                addIfPresent(pool, latest.getEps());
                BigDecimal peerPrice = other.getQuote() == null ? null : other.getQuote().getPrice();
                addIfPresent(pool, peerPrice);
                addRatio(pool, peerPrice, latest.getEps(), 2);
            }
        }
    }

    /**
     * 加入两个数的比值，除以零时跳过。
     *
     * @param pool      数值池
     * @param numerator 分子
     * @param denominator 分母
     * @param scale     小数位
     */
    private void addRatio(List<BigDecimal> pool, BigDecimal numerator, BigDecimal denominator, int scale) {
        addRatio(pool, numerator, denominator, scale, false);
    }

    /**
     * 加入两个数的比值，可选择放大为百分比。
     *
     * @param pool        数值池
     * @param numerator   分子
     * @param denominator 分母
     * @param scale       小数位
     * @param percent     是否乘 100
     */
    private void addRatio(List<BigDecimal> pool, BigDecimal numerator, BigDecimal denominator, int scale,
                          boolean percent) {
        if (numerator == null || denominator == null || denominator.signum() == 0) {
            return;
        }
        BigDecimal value = numerator.divide(denominator, scale, RoundingMode.HALF_UP);
        pool.add(percent ? value.multiply(new BigDecimal("100")).setScale(scale, RoundingMode.HALF_UP) : value);
    }

    /**
     * 加入资产负债率，百分比形式。
     *
     * @param pool   数值池
     * @param annual 年度数据
     */
    private void addDebtRatio(List<BigDecimal> pool, AnnualFinancial annual) {
        BigDecimal debt = annual.getTotalDebtYi();
        BigDecimal equity = annual.getEquityYi();
        if (debt == null || equity == null) {
            return;
        }
        BigDecimal total = debt.add(equity);
        if (total.signum() == 0) {
            return;
        }
        pool.add(debt.divide(total, 6, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * 加入市净率。
     *
     * @param pool   数值池
     * @param price  股价
     * @param annual 年度数据
     * @param shares 股本
     */
    private void addBookValueRatio(List<BigDecimal> pool, BigDecimal price, AnnualFinancial annual,
                                   BigDecimal shares) {
        if (price == null || shares == null || shares.signum() == 0 || annual.getEquityYi() == null) {
            return;
        }
        BigDecimal bookValuePerShare = annual.getEquityYi().divide(shares, 6, RoundingMode.HALF_UP);
        if (bookValuePerShare.signum() <= 0) {
            return;
        }
        pool.add(price.divide(bookValuePerShare, 2, RoundingMode.HALF_UP));
    }

    /**
     * 提取文本中的数字加入池。
     *
     * @param pool 数值池
     * @param text 文本
     */
    private void addNumbers(List<BigDecimal> pool, String text) {
        numberNormalizer.extract(text).forEach(token -> pool.add(token.value()));
    }

    /**
     * 加入单个数值。
     *
     * @param pool  数值池
     * @param value 数值
     */
    private void addIfPresent(List<BigDecimal> pool, BigDecimal value) {
        if (value != null) {
            pool.add(value);
        }
    }

    /**
     * 判断数值是否在池中，按相对误差比较。
     *
     * @param value 待校验数值
     * @param pool  数值池
     * @return 命中任一来源时为 true
     */
    private boolean inPool(BigDecimal value, List<BigDecimal> pool) {
        BigDecimal tolerance = BigDecimal.valueOf(reportValidateProperties.getNumericTolerance());
        for (BigDecimal candidate : pool) {
            if (candidate.signum() == 0) {
                if (value.signum() == 0) {
                    return true;
                }
                continue;
            }
            BigDecimal diff = value.subtract(candidate).abs().divide(candidate.abs(), 6, java.math.RoundingMode.HALF_UP);
            if (diff.compareTo(tolerance) <= 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断数字是否属于评分、序号或年份，这类不参与校验。
     *
     * @param value 数值
     * @return 忽略时为 true
     */
    private boolean ignorable(BigDecimal value) {
        if (value.scale() > 0) {
            return false;
        }
        int intValue = value.intValue();
        boolean score = intValue >= 0 && intValue <= SCORE_UPPER;
        boolean year = intValue >= YEAR_FROM && intValue <= YEAR_TO;
        return score || year;
    }
}
