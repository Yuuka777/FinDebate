package com.findebate.tool;

import com.findebate.common.util.BigDecimalMath;
import com.findebate.datasource.AnnualFinancial;
import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyQuote;
import com.findebate.datasource.CompanyRepository;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 财务工具集，模型通过工具取数，所有比率都由这里计算。
 */
public class FinancialTools {

    /**
     * 年度数据最多返回条数。
     */
    private static final int MAX_YEARS = 3;

    /**
     * 年度数据最少返回条数。
     */
    private static final int MIN_YEARS = 1;

    /**
     * 同业对比最多返回家数。
     */
    private static final int MAX_PEERS = 3;

    /**
     * 目标价允许的最高市盈率。
     */
    private static final BigDecimal MAX_PE = new BigDecimal("100");

    /**
     * 目标价允许的最低市盈率。
     */
    private static final BigDecimal MIN_PE = BigDecimal.ONE;

    /**
     * 百分比基数。
     */
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * 单位：百分比。
     */
    private static final String UNIT_PERCENT = "%";

    /**
     * 单位：倍数。
     */
    private static final String UNIT_TIMES = "倍";

    /**
     * 单位：亿元。
     */
    private static final String UNIT_YI = "亿元";

    /**
     * 单位：元。
     */
    private static final String UNIT_YUAN = "元";

    /**
     * 单位：亿股。
     */
    private static final String UNIT_SHARES = "亿股";

    /**
     * 同业指标：市盈率。
     */
    private static final String METRIC_PE = "pe";

    /**
     * 同业指标：市净率。
     */
    private static final String METRIC_PB = "pb";

    /**
     * 同业指标：资产负债率。
     */
    private static final String METRIC_DEBT_RATIO = "debt_ratio";

    /**
     * 同业指标：营收复合增速。
     */
    private static final String METRIC_REVENUE_CAGR = "revenue_cagr";

    /**
     * 同业指标：毛利率。
     */
    private static final String METRIC_GROSS_MARGIN = "gross_margin";

    /**
     * 数据仓库。
     */
    private final CompanyRepository companyRepository;

    /**
     * 结果渲染器。
     */
    private final ToolSupport toolSupport;

    /**
     * 本次视角的工具会话。
     */
    private final PerspectiveToolSession session;

    /**
     * 构造工具集。
     *
     * @param companyRepository 数据仓库
     * @param toolSupport       结果渲染器
     * @param session           视角工具会话
     */
    public FinancialTools(CompanyRepository companyRepository, ToolSupport toolSupport,
                          PerspectiveToolSession session) {
        this.companyRepository = companyRepository;
        this.toolSupport = toolSupport;
        this.session = session;
    }

    /**
     * 查询公司基础信息：股价、总股本、市值。
     *
     * @param code 股票代码，如 600519
     * @return 工具结果 JSON
     */
    @Tool("查询公司基础信息，返回股价、总股本与市值，附注行业与行情日期")
    public String getCompanyProfile(@P("股票代码，纯六位数字，例如 600519") String code) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("公司资料", "未收录代码：" + code);
        }
        //组装指标
        CompanyQuote quote = company.getQuote();
        List<ToolValue> values = List.of(
                value("股价", quote.getPrice(), UNIT_YUAN),
                value("总股本", quote.getSharesYi(), UNIT_SHARES),
                value("市值", marketCap(company), UNIT_YI));
        //附注行业与行情日期
        String note = "行业=" + company.getIndustry() + "；行情日期=" + company.getAsOf();
        return finish("公司资料", source(code, "profile"), values, note);
    }

    /**
     * 查询最近若干年的营业收入与净利润。
     *
     * @param code  股票代码
     * @param years 返回年数，1-3
     * @return 工具结果 JSON
     */
    @Tool("查询最近 N 年的营业收入与净利润，N 取 1 到 3，单位为亿元")
    public String getAnnualFinancials(@P("股票代码，纯六位数字，例如 600519") String code,
                                      @P("返回年数，取 1 到 3") int years) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("年度财务", "未收录代码：" + code);
        }
        //规整年数并截取最近若干年
        int limit = Math.min(Math.max(years, MIN_YEARS), MAX_YEARS);
        List<AnnualFinancial> annuals = company.getAnnual();
        List<AnnualFinancial> recent = annuals.subList(annuals.size() - limit, annuals.size());
        //按年组装营收与净利
        List<ToolValue> values = new ArrayList<>();
        for (AnnualFinancial annual : recent) {
            values.add(value("营收 " + annual.getYear(), annual.getRevenueYi(), UNIT_YI));
            values.add(value("净利 " + annual.getYear(), annual.getNetProfitYi(), UNIT_YI));
        }
        return finish("年度财务", source(code, "annual." + recent.getLast().getYear()), values, null);
    }

    /**
     * 查询估值指标：市盈率、市净率、市值、经营现金流收益率。
     *
     * @param code 股票代码
     * @return 工具结果 JSON
     */
    @Tool("查询估值指标，返回市盈率、市净率、市值与经营现金流收益率")
    public String getValuation(@P("股票代码，纯六位数字，例如 600519") String code) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("估值指标", "未收录代码：" + code);
        }
        //逐项计算可用的估值指标
        BigDecimal marketCap = marketCap(company);
        List<ToolValue> values = new ArrayList<>();
        addIfPresent(values, "市盈率", peOf(company), UNIT_TIMES);
        addIfPresent(values, "市净率", pbOf(company), UNIT_TIMES);
        values.add(value("市值", marketCap, UNIT_YI));
        addIfPresent(values, "现金收益率", ocfYieldOf(company), UNIT_PERCENT);
        return finish("估值指标", source(code, "valuation"), values, null);
    }

    /**
     * 查询营收、净利与经营现金流的复合年增长率。
     *
     * @param code 股票代码
     * @return 工具结果 JSON
     */
    @Tool("查询复合年增长率，返回营收、净利与经营现金流的年化增速")
    public String getGrowthMetrics(@P("股票代码，纯六位数字，例如 600519") String code) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("成长指标", "未收录代码：" + code);
        }
        //按首末年度计算三项年化增速
        AnnualFinancial first = company.getAnnual().getFirst();
        AnnualFinancial last = company.getAnnual().getLast();
        int years = last.getYear() - first.getYear();
        List<ToolValue> values = new ArrayList<>();
        addIfPresent(values, "营收增速", cagr(first.getRevenueYi(), last.getRevenueYi(), years), UNIT_PERCENT);
        addIfPresent(values, "净利增速", cagr(first.getNetProfitYi(), last.getNetProfitYi(), years), UNIT_PERCENT);
        addIfPresent(values, "现金流增速", cagr(first.getOcfYi(), last.getOcfYi(), years), UNIT_PERCENT);
        return finish("成长指标", source(code, "growth"), values, "增速为复合年增长率");
    }

    /**
     * 查询经营现金流质量：占净利与营收的比例、波动幅度。
     *
     * @param code 股票代码
     * @return 工具结果 JSON
     */
    @Tool("查询经营现金流质量，返回现金流与净利的比值、与营收的比值、三年波动幅度")
    public String getCashFlowQuality(@P("股票代码，纯六位数字，例如 600519") String code) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("现金流质量", "未收录代码：" + code);
        }
        //取最近一年数据算比值
        AnnualFinancial last = company.getAnnual().getLast();
        List<ToolValue> values = new ArrayList<>();
        addIfPresent(values, "现金流/净利", ratio(last.getOcfYi(), last.getNetProfitYi()), UNIT_TIMES);
        addIfPresent(values, "现金流/营收", percentOf(last.getOcfYi(), last.getRevenueYi()), UNIT_PERCENT);
        addIfPresent(values, "现金流波动", ocfVolatility(company), UNIT_PERCENT);
        return finish("现金流质量", source(code, "cashflow"), values, "现金流指经营现金流净额");
    }

    /**
     * 查询风险指标：资产负债率、毛利率波动、营收增速波动。
     *
     * @param code 股票代码
     * @return 工具结果 JSON
     */
    @Tool("查询风险指标，返回资产负债率、毛利率区间波动与营收增速波动")
    public String getRiskMetrics(@P("股票代码，纯六位数字，例如 600519") String code) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("风险指标", "未收录代码：" + code);
        }
        //逐项计算风险指标
        List<ToolValue> values = new ArrayList<>();
        addIfPresent(values, "资产负债率", debtRatioOf(company), UNIT_PERCENT);
        addIfPresent(values, "毛利率波动", grossMarginRange(company), UNIT_PERCENT);
        addIfPresent(values, "营收增速波动", revenueGrowthRange(company), UNIT_PERCENT);
        //毛利率缺失时说明原因
        String note = grossMarginRange(company) == null ? "该行业不适用毛利率" : null;
        return finish("风险指标", source(code, "risk"), values, note);
    }

    /**
     * 对比同业指标，最多返回三家同业。
     *
     * @param code   股票代码
     * @param metric 指标键，取 pe、pb、debt_ratio、revenue_cagr、gross_margin
     * @return 工具结果 JSON
     */
    @Tool("对比同业指标，指标键取 pe、pb、debt_ratio、revenue_cagr、gross_margin")
    public String getPeerComparison(@P("股票代码，纯六位数字，例如 600519") String code,
                                    @P("指标键，取值 pe、pb、debt_ratio、revenue_cagr、gross_margin") String metric) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查目标公司
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("同业对比", "未收录代码：" + code);
        }
        //校验指标键
        String metricKey = StringUtils.trimToEmpty(metric).toLowerCase(Locale.ROOT);
        String metricName = metricName(metricKey);
        if (metricName == null) {
            return failure("同业对比", "不支持的指标：" + metric
                    + "，可用键为 pe、pb、debt_ratio、revenue_cagr、gross_margin");
        }
        //组装目标公司与同业指标
        List<ToolValue> values = new ArrayList<>();
        addPeerValue(values, company, metricKey);
        company.getPeers().stream()
                .limit(MAX_PEERS)
                .map(companyRepository::find)
                .filter(peer -> peer != null)
                .forEach(peer -> addPeerValue(values, peer, metricKey));
        return finish("同业对比-" + metricName, source(code, "peer"), values, "指标键=" + metricKey);
    }

    /**
     * 按三档市盈率换算目标价。
     *
     * @param code   股票代码
     * @param peLow  保守档市盈率
     * @param peMid  稳健档市盈率
     * @param peHigh 激进档市盈率
     * @return 工具结果 JSON
     */
    @Tool("按三档市盈率换算目标价，市盈率取值 1 到 100")
    public String getPriceRangeByPe(@P("股票代码，纯六位数字，例如 600519") String code,
                                    @P("保守档市盈率") double peLow,
                                    @P("稳健档市盈率") double peMid,
                                    @P("激进档市盈率") double peHigh) {
        //申请调用额度
        if (!session.tryAcquire()) {
            return toolSupport.renderLimitReached();
        }
        //查数据
        CompanyData company = companyRepository.find(code);
        if (company == null) {
            return failure("目标价", "未收录代码：" + code);
        }
        //校验市盈率区间
        BigDecimal low = BigDecimal.valueOf(peLow);
        BigDecimal mid = BigDecimal.valueOf(peMid);
        BigDecimal high = BigDecimal.valueOf(peHigh);
        if (!validPe(low) || !validPe(mid) || !validPe(high) || low.compareTo(mid) > 0 || mid.compareTo(high) > 0) {
            return failure("目标价", "市盈率需在 1 到 100 之间且按低到高排列");
        }
        //取最近一年每股收益
        BigDecimal eps = company.getAnnual().getLast().getEps();
        if (!BigDecimalMath.isPositive(eps)) {
            return failure("目标价", "每股收益不为正，不适用市盈率估值");
        }
        //按三档市盈率换算价格
        List<ToolValue> values = List.of(
                value("保守价", priceByPe(eps, low), UNIT_YUAN),
                value("稳健价", priceByPe(eps, mid), UNIT_YUAN),
                value("激进价", priceByPe(eps, high), UNIT_YUAN));
        //附注计算依据
        String note = "EPS " + BigDecimalMath.scale2(eps) + " × PE " + low + "/" + mid + "/" + high;
        return finish("目标价", source(code, "price"), values, note);
    }

    /**
     * 组装指标并记录结果。
     *
     * @param name   结果名称
     * @param source 数据来源
     * @param values 指标列表
     * @param note   说明
     * @return 工具结果 JSON
     */
    private String finish(String name, String source, List<ToolValue> values, String note) {
        ToolResult result = new ToolResult(name, source, null, values, note);
        session.record(result);
        return toolSupport.render(result);
    }

    /**
     * 组装不可用提示并记录结果。
     *
     * @param name 结果名称
     * @param note 提示文案
     * @return 工具结果 JSON
     */
    private String failure(String name, String note) {
        ToolResult result = new ToolResult(name, null, null, List.of(), note);
        session.record(result);
        return toolSupport.render(result);
    }

    /**
     * 构造指标值。
     *
     * @param label 指标名称
     * @param value 数值
     * @param unit  单位
     * @return 指标值
     */
    private ToolValue value(String label, BigDecimal value, String unit) {
        return new ToolValue(label, BigDecimalMath.scale2(value), unit);
    }

    /**
     * 数值可用时加入指标列表。
     *
     * @param values 指标列表
     * @param label  指标名称
     * @param value  数值
     * @param unit   单位
     */
    private void addIfPresent(List<ToolValue> values, String label, BigDecimal value, String unit) {
        if (value != null) {
            values.add(value(label, value, unit));
        }
    }

    /**
     * 拼接数据来源。
     *
     * @param code     股票代码
     * @param category 数据类别
     * @return 来源标识
     */
    private String source(String code, String category) {
        return code + "." + category;
    }

    /**
     * 计算市值。
     *
     * @param company 公司数据
     * @return 市值，亿元
     */
    private BigDecimal marketCap(CompanyData company) {
        CompanyQuote quote = company.getQuote();
        return quote.getPrice().multiply(quote.getSharesYi());
    }

    /**
     * 计算市盈率。
     *
     * @param company 公司数据
     * @return 市盈率，每股收益不为正时返回 null
     */
    private BigDecimal peOf(CompanyData company) {
        BigDecimal eps = company.getAnnual().getLast().getEps();
        if (!BigDecimalMath.isPositive(eps)) {
            return null;
        }
        return BigDecimalMath.divide(company.getQuote().getPrice(), eps);
    }

    /**
     * 计算市净率。
     *
     * @param company 公司数据
     * @return 市净率，净资产不为正时返回 null
     */
    private BigDecimal pbOf(CompanyData company) {
        AnnualFinancial last = company.getAnnual().getLast();
        BigDecimal shares = company.getQuote().getSharesYi();
        if (!BigDecimalMath.isPositive(last.getEquityYi()) || !BigDecimalMath.isPositive(shares)) {
            return null;
        }
        BigDecimal bookValuePerShare = BigDecimalMath.divide(last.getEquityYi(), shares);
        if (!BigDecimalMath.isPositive(bookValuePerShare)) {
            return null;
        }
        return BigDecimalMath.divide(company.getQuote().getPrice(), bookValuePerShare);
    }

    /**
     * 计算经营现金流收益率。
     *
     * @param company 公司数据
     * @return 收益率百分数，数据不可用时返回 null
     */
    private BigDecimal ocfYieldOf(CompanyData company) {
        BigDecimal marketCap = marketCap(company);
        if (!BigDecimalMath.isPositive(marketCap)) {
            return null;
        }
        return BigDecimalMath.percent(company.getAnnual().getLast().getOcfYi(), marketCap);
    }

    /**
     * 计算复合年增长率。
     *
     * @param start 期初值
     * @param end   期末值
     * @param years 年数差
     * @return 百分数，输入不可用时返回 null
     */
    private BigDecimal cagr(BigDecimal start, BigDecimal end, int years) {
        if (!BigDecimalMath.isPositive(start) || !BigDecimalMath.isPositive(end) || years <= 0) {
            return null;
        }
        BigDecimal ratio = BigDecimalMath.divide(end, start);
        BigDecimal growth = BigDecimalMath.nthRoot(ratio, years).subtract(BigDecimal.ONE);
        return BigDecimalMath.scale2(growth.multiply(HUNDRED));
    }

    /**
     * 计算比值。
     *
     * @param numerator   分子
     * @param denominator 分母
     * @return 比值，分母不为正时返回 null
     */
    private BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (!BigDecimalMath.isPositive(denominator)) {
            return null;
        }
        return BigDecimalMath.divide(numerator, denominator);
    }

    /**
     * 计算百分比。
     *
     * @param numerator   分子
     * @param denominator 分母
     * @return 百分数，分母不为正时返回 null
     */
    private BigDecimal percentOf(BigDecimal numerator, BigDecimal denominator) {
        if (!BigDecimalMath.isPositive(denominator)) {
            return null;
        }
        return BigDecimalMath.percent(numerator, denominator);
    }

    /**
     * 计算资产负债率。
     *
     * @param company 公司数据
     * @return 百分数
     */
    private BigDecimal debtRatioOf(CompanyData company) {
        AnnualFinancial last = company.getAnnual().getLast();
        BigDecimal total = last.getTotalDebtYi().add(last.getEquityYi());
        if (!BigDecimalMath.isPositive(total)) {
            return null;
        }
        return BigDecimalMath.percent(last.getTotalDebtYi(), total);
    }

    /**
     * 计算三年毛利率的极差。
     *
     * @param company 公司数据
     * @return 百分点差值，毛利率缺失时返回 null
     */
    private BigDecimal grossMarginRange(CompanyData company) {
        List<BigDecimal> margins = company.getAnnual().stream()
                .map(AnnualFinancial::getGrossMarginPct)
                .filter(value -> value != null)
                .toList();
        return range(margins);
    }

    /**
     * 计算营收增速的极差。
     *
     * @param company 公司数据
     * @return 百分点差值
     */
    private BigDecimal revenueGrowthRange(CompanyData company) {
        List<AnnualFinancial> annuals = company.getAnnual();
        List<BigDecimal> growths = new ArrayList<>();
        for (int i = 1; i < annuals.size(); i++) {
            BigDecimal growth = percentOf(annuals.get(i).getRevenueYi()
                    .subtract(annuals.get(i - 1).getRevenueYi()), annuals.get(i - 1).getRevenueYi());
            if (growth != null) {
                growths.add(growth);
            }
        }
        return range(growths);
    }

    /**
     * 计算经营现金流三年波动幅度。
     *
     * @param company 公司数据
     * @return 波动幅度百分数
     */
    private BigDecimal ocfVolatility(CompanyData company) {
        List<BigDecimal> values = company.getAnnual().stream()
                .map(AnnualFinancial::getOcfYi)
                .filter(value -> value != null)
                .toList();
        if (values.isEmpty()) {
            return null;
        }
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = BigDecimalMath.divide(total, BigDecimal.valueOf(values.size()));
        if (!BigDecimalMath.isPositive(average)) {
            return null;
        }
        BigDecimal range = values.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO)
                .subtract(values.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
        return BigDecimalMath.percent(range, average);
    }

    /**
     * 计算一组数值的极差。
     *
     * @param values 数值列表
     * @return 极差，列表为空时返回 null
     */
    private BigDecimal range(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        BigDecimal max = values.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal min = values.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        return max.subtract(min);
    }

    /**
     * 把同业其中一个指标加入列表。
     *
     * @param values    指标列表
     * @param company   公司数据
     * @param metricKey 指标键
     */
    private void addPeerValue(List<ToolValue> values, CompanyData company, String metricKey) {
        BigDecimal metricValue = switch (metricKey) {
            case METRIC_PE -> peOf(company);
            case METRIC_PB -> pbOf(company);
            case METRIC_DEBT_RATIO -> debtRatioOf(company);
            case METRIC_REVENUE_CAGR -> cagr(company.getAnnual().getFirst().getRevenueYi(),
                    company.getAnnual().getLast().getRevenueYi(),
                    company.getAnnual().getLast().getYear() - company.getAnnual().getFirst().getYear());
            case METRIC_GROSS_MARGIN -> company.getAnnual().getLast().getGrossMarginPct();
            default -> null;
        };
        if (metricValue != null) {
            values.add(value(company.getCode(), metricValue, metricUnit(metricKey)));
        }
    }

    /**
     * 查询指标键对应的中文名。
     *
     * @param metricKey 指标键
     * @return 中文名，不支持时返回 null
     */
    private String metricName(String metricKey) {
        return switch (metricKey) {
            case METRIC_PE -> "市盈率";
            case METRIC_PB -> "市净率";
            case METRIC_DEBT_RATIO -> "资产负债率";
            case METRIC_REVENUE_CAGR -> "营收增速";
            case METRIC_GROSS_MARGIN -> "毛利率";
            default -> null;
        };
    }

    /**
     * 查询指标键对应的单位。
     *
     * @param metricKey 指标键
     * @return 单位
     */
    private String metricUnit(String metricKey) {
        return switch (metricKey) {
            case METRIC_PE, METRIC_PB -> UNIT_TIMES;
            default -> UNIT_PERCENT;
        };
    }

    /**
     * 判断市盈率是否在允许区间内。
     *
     * @param pe 市盈率
     * @return 在区间内时为 true
     */
    private boolean validPe(BigDecimal pe) {
        return pe.compareTo(MIN_PE) >= 0 && pe.compareTo(MAX_PE) <= 0;
    }

    /**
     * 按市盈率换算价格。
     *
     * @param eps 每股收益
     * @param pe  市盈率
     * @return 对应股价，元
     */
    private BigDecimal priceByPe(BigDecimal eps, BigDecimal pe) {
        return eps.multiply(pe);
    }
}
