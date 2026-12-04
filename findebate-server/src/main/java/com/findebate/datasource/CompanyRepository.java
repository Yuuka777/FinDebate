package com.findebate.datasource;

import com.findebate.common.json.JsonCodec;
import com.findebate.properties.TaskProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 公司数据仓库，启动时把数据源目录下的 JSON 全量加载进内存。
 */
@Slf4j
@Component
public class CompanyRepository {

    /**
     * 数据文件后缀。
     */
    private static final String JSON_SUFFIX = ".json";

    /**
     * 年度数据最少条数。
     */
    private static final int MIN_ANNUAL_YEARS = 3;

    /**
     * 财年下限。
     */
    private static final int MIN_YEAR = 1990;

    /**
     * 财年上限。
     */
    private static final int MAX_YEAR = 2100;

    @Resource
    private TaskProperties taskProperties;
    @Resource
    private JsonCodec jsonCodec;

    /**
     * 代码到公司数据的索引，按代码排序
     */
    private final Map<String, CompanyData> companies = new LinkedHashMap<>();

    /**
     * 扫描数据源目录并逐份加载，单份失败只跳过该文件。
     */
    @PostConstruct
    public void load() {
        //定位数据源目录
        Path directory = Paths.get(taskProperties.getDataDir());
        if (!Files.isDirectory(directory)) {
            log.error("数据源目录不存在，path={}", directory.toAbsolutePath());
            return;
        }
        //按文件名顺序逐个加载
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(path -> path.getFileName().toString().endsWith(JSON_SUFFIX))
                    .sorted()
                    .forEach(this::loadOne);
        } catch (IOException e) {
            log.error("数据源目录读取失败，path={}", directory.toAbsolutePath(), e);
            return;
        }
        //校验同业代码是否都在本次加载的范围内
        checkPeers();
        //记录加载结果
        log.info("数据源加载完成，公司数={}", companies.size());
    }

    /**
     * 查询全部公司数据。
     *
     * @return 公司数据列表，按代码排序
     */
    public List<CompanyData> findAll() {
        return List.copyOf(companies.values());
    }

    /**
     * 按代码查询公司数据。
     *
     * @param code 股票代码
     * @return 公司数据，未收录时返回 null
     */
    public CompanyData find(String code) {
        return companies.get(code);
    }

    /**
     * 判断代码是否被数据源收录。
     *
     * @param code 股票代码
     * @return 收录时为 true
     */
    public boolean contains(String code) {
        return companies.containsKey(code);
    }

    /**
     * 读取并校验单个公司数据文件。
     *
     * @param file 数据文件
     */
    private void loadOne(Path file) {
        String fileName = file.getFileName().toString();
        //读取文件内容并反序列化
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            CompanyData data = jsonCodec.parse(json, CompanyData.class);
            validate(data, fileName);
            //写入内存索引
            companies.put(data.getCode(), data);
            log.info("加载公司数据，code={}，name={}，years={}~{}", data.getCode(), data.getName(),
                    data.getAnnual().getFirst().getYear(), data.getAnnual().getLast().getYear());
        } catch (Exception e) {
            log.error("公司数据加载失败，file={}，reason={}", fileName, e.getMessage());
        }
    }

    /**
     * 校验必填字段与年度数据。
     *
     * @param data     公司数据
     * @param fileName 文件名
     */
    private void validate(CompanyData data, String fileName) {
        //代码需与文件名一致，避免索引错位
        String expectedCode = StringUtils.removeEnd(fileName, JSON_SUFFIX);
        if (!StringUtils.equals(expectedCode, data.getCode())) {
            throw new IllegalArgumentException("code 与文件名不一致，code=" + data.getCode());
        }
        //基础信息不能为空
        if (StringUtils.isAnyBlank(data.getName(), data.getIndustry(), data.getAsOf())) {
            throw new IllegalArgumentException("基础信息缺失，code=" + data.getCode());
        }
        //行情快照价格与股本必须为正数
        CompanyQuote quote = data.getQuote();
        if (quote == null || !isPositive(quote.getPrice()) || !isPositive(quote.getSharesYi())) {
            throw new IllegalArgumentException("行情数据不合法，code=" + data.getCode());
        }
        //年度数据至少三条
        if (CollectionUtils.isEmpty(data.getAnnual()) || data.getAnnual().size() < MIN_ANNUAL_YEARS) {
            throw new IllegalArgumentException("年度数据不足，code=" + data.getCode());
        }
        //逐条校验财年顺序与必填字段
        int previousYear = MIN_YEAR - 1;
        for (AnnualFinancial annual : data.getAnnual()) {
            if (annual.getYear() <= previousYear || annual.getYear() > MAX_YEAR) {
                throw new IllegalArgumentException("财年未按升序排列，code=" + data.getCode());
            }
            previousYear = annual.getYear();
            if (annual.getRevenueYi() == null || annual.getNetProfitYi() == null || annual.getOcfYi() == null
                    || annual.getEquityYi() == null || annual.getTotalDebtYi() == null || annual.getEps() == null) {
                throw new IllegalArgumentException("年度财务字段缺失，code=" + data.getCode()
                        + "，year=" + annual.getYear());
            }
        }
    }

    /**
     * 检查同业代码是否都已加载。
     */
    private void checkPeers() {
        //逐家比对同业代码
        for (CompanyData data : companies.values()) {
            if (CollectionUtils.isEmpty(data.getPeers())) {
                continue;
            }
            data.getPeers().stream()
                    .filter(peer -> !companies.containsKey(peer))
                    .forEach(peer -> log.warn("同业代码未收录，code={}，peer={}", data.getCode(), peer));
        }
    }

    /**
     * 判断金额是否为正数。
     *
     * @param value 金额
     * @return 正数时为 true
     */
    private boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
