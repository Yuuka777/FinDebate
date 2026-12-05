package com.findebate.knowledge;

import com.findebate.properties.VectorProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.output.NestedMultiOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.ProtocolKeyword;
import io.lettuce.core.protocol.ProtocolVersion;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库存储，使用 Redis 原生向量索引（RediSearch）。
 *
 * <p>报告索引带 HNSW 向量字段，写入为 HASH，检索用 FT.SEARCH 的 KNN 语法；
 * 错误样本只按行业与时间检索，不参与向量计算。</p>
 */
@Slf4j
@Component
public class KnowledgeStore {

    /**
     * 错误样本索引后缀。
     */
    private static final String ERROR_SUFFIX = ":error";

    /**
     * 报告 key 前缀。
     */
    private static final String REPORT_PREFIX = "fd:kb:report:";

    /**
     * 错误样本 key 前缀。
     */
    private static final String ERROR_PREFIX = "fd:kb:error:";

    @Resource
    private LettuceConnectionFactory lettuceConnectionFactory;
    @Resource
    private VectorProperties vectorProperties;

    /**
     * 直接使用 Lettuce 的命令接口，才能解析 FT.SEARCH 的嵌套数组返回。
     */
    private volatile RedisCommands<byte[], byte[]> commands;

    /**
     * 索引是否已就绪。
     */
    private volatile boolean indexReady;

    /**
     * 写入一条报告知识。
     *
     * @param entry  知识条目
     * @param vector 向量
     */
    public void saveReport(KnowledgeEntry entry, float[] vector) {
        ensureIndex();
        Map<byte[], byte[]> fields = new LinkedHashMap<>();
        fields.put(bytes("taskId"), bytes(String.valueOf(entry.taskId())));
        fields.put(bytes("companyCode"), bytes(nullToEmpty(entry.companyCode())));
        fields.put(bytes("companyName"), bytes(nullToEmpty(entry.companyName())));
        fields.put(bytes("industry"), bytes(nullToEmpty(entry.industry())));
        fields.put(bytes("conclusion"), bytes(nullToEmpty(entry.conclusion())));
        fields.put(bytes("summary"), bytes(nullToEmpty(entry.summary())));
        fields.put(bytes("price"), bytes(entry.price() == null ? "0" : entry.price().toPlainString()));
        fields.put(bytes("created"), bytes(String.valueOf(entry.createdAt())));
        fields.put(bytes("vector"), VectorMath.toBytes(vector));
        CommandArgs<byte[], byte[]> saveArgs = new CommandArgs<>(ByteArrayCodec.INSTANCE);
        saveArgs.add(bytes(REPORT_PREFIX + entry.taskId()));
        fields.forEach((field, value) -> {
            saveArgs.add(field);
            saveArgs.add(value);
        });
        commands().dispatch(keyword("HSET"), new NestedMultiOutput<>(ByteArrayCodec.INSTANCE),
                saveArgs);
        log.debug("报告知识写入 Redis，taskId={}", entry.taskId());
    }

    /**
     * 写入一条错误样本。
     *
     * @param entry 知识条目
     */
    public void saveError(KnowledgeEntry entry) {
        ensureIndex();
        Map<byte[], byte[]> fields = new LinkedHashMap<>();
        fields.put(bytes("taskId"), bytes(String.valueOf(entry.taskId())));
        fields.put(bytes("companyCode"), bytes(nullToEmpty(entry.companyCode())));
        fields.put(bytes("companyName"), bytes(nullToEmpty(entry.companyName())));
        fields.put(bytes("industry"), bytes(nullToEmpty(entry.industry())));
        fields.put(bytes("summary"), bytes(nullToEmpty(entry.summary())));
        fields.put(bytes("created"), bytes(String.valueOf(entry.createdAt())));
        CommandArgs<byte[], byte[]> saveArgs = new CommandArgs<>(ByteArrayCodec.INSTANCE);
        saveArgs.add(bytes(ERROR_PREFIX + entry.taskId()));
        fields.forEach((field, value) -> {
            saveArgs.add(field);
            saveArgs.add(value);
        });
        commands().dispatch(keyword("HSET"), new NestedMultiOutput<>(ByteArrayCodec.INSTANCE),
                saveArgs);
    }

    /**
     * 按向量检索同行业报告。
     *
     * @param industry 行业
     * @param query    查询向量
     * @param since    只检索该时间戳之后的条目
     * @param limit       返回条数
     * @param maxDistance 允许的最大余弦距离，超过则丢弃
     * @return 条目列表，按相似度由高到低
     */
    public List<KnowledgeEntry> searchReports(String industry, float[] query, long since, int limit,
                                              double maxDistance) {
        ensureIndex();
        //多个过滤条件必须放在同一对括号内、以空格分隔，否则解析器会在 => 处报语法错误
        String queryText = "(@industry:{" + escapeTag(industry) + "} @created:[" + since + " +inf])"
                + "=>[KNN " + limit + " @vector $BLOB AS score]";
        Object raw = exec("FT.SEARCH", bytes(reportIndex()), bytes(queryText),
                bytes("PARAMS"), bytes("2"), bytes("BLOB"), VectorMath.toBytes(query),
                bytes("SORTBY"), bytes("score"), bytes("DIALECT"), bytes("2"),
                bytes("LIMIT"), bytes("0"), bytes(String.valueOf(limit)),
                bytes("RETURN"), bytes("5"), bytes("companyName"), bytes("conclusion"),
                bytes("summary"), bytes("created"), bytes("score"));
        return parseDocuments(raw, maxDistance);
    }

    /**
     * 查询同行业最近的错误样本。
     *
     * @param industry 行业
     * @param limit    返回条数
     * @return 条目列表，按时间由新到旧
     */
    public List<KnowledgeEntry> recentErrors(String industry, int limit) {
        ensureIndex();
        String queryText = "(@industry:{" + escapeTag(industry) + "})";
        Object raw = exec("FT.SEARCH", bytes(errorIndex()), bytes(queryText),
                bytes("SORTBY"), bytes("created"), bytes("DESC"),
                bytes("LIMIT"), bytes("0"), bytes(String.valueOf(limit)),
                bytes("RETURN"), bytes("2"), bytes("summary"), bytes("created"));
        return parseDocuments(raw, -1);
    }

    /**
     * 确保索引存在，只尝试一次。
     */
    private void ensureIndex() {
        if (indexReady) {
            return;
        }
        synchronized (this) {
            if (indexReady) {
                return;
            }
            try {
                createIndex(reportIndex(), REPORT_PREFIX,
                        "industry TAG", "companyCode TAG", "conclusion TAG",
                        "price NUMERIC", "created NUMERIC", "summary TEXT",
                        "vector VECTOR HNSW 6 TYPE FLOAT32 DIM " + vectorProperties.getEmbeddingDimension()
                        + " DISTANCE_METRIC COSINE");
                createIndex(errorIndex(), ERROR_PREFIX,
                        "industry TAG", "companyCode TAG", "created NUMERIC SORTABLE", "summary TEXT");
                indexReady = true;
                log.info("知识库索引已就绪，report={}，error={}", reportIndex(), errorIndex());
            } catch (RuntimeException e) {
                log.warn("知识库索引创建失败，reason={}", e.getMessage());
            }
        }
    }

    /**
     * 创建索引，已存在时忽略。
     *
     * @param index      索引名
     * @param prefix     key 前缀
     * @param schemaArgs schema 片段
     */
    private void createIndex(String index, String prefix, String... schemaArgs) {
        List<byte[]> args = new ArrayList<>();
        args.add(bytes(index));
        args.add(bytes("ON"));
        args.add(bytes("HASH"));
        args.add(bytes("PREFIX"));
        args.add(bytes("1"));
        args.add(bytes(prefix));
        args.add(bytes("SCHEMA"));
        for (String item : schemaArgs) {
            for (String part : item.split(" ")) {
                args.add(bytes(part));
            }
        }
        try {
            exec("FT.CREATE", args.toArray(new byte[0][]));
        } catch (RuntimeException e) {
            //索引已存在属于正常情况
            if (e.getMessage() == null || !e.getMessage().contains("Index already exists")) {
                throw e;
            }
        }
    }

    /**
     * 解析 FT.SEARCH 返回的文档列表。
     *
     * @param raw         原始返回
     * @param maxDistance 最大余弦距离，负数表示不过滤
     * @return 条目列表
     */
    private List<KnowledgeEntry> parseDocuments(Object raw, double maxDistance) {
        List<KnowledgeEntry> entries = new ArrayList<>();
        if (!(raw instanceof List<?> list) || list.size() < 2) {
            return entries;
        }
        //首元素是命中总数，之后每两元素为一组：key + 字段列表
        for (int index = 1; index + 1 < list.size(); index += 2) {
            if (!(list.get(index + 1) instanceof List<?> fields)) {
                continue;
            }
            String companyName = null;
            String conclusion = null;
            String summary = null;
            long created = 0;
            double distance = 0;
            for (int field = 0; field + 1 < fields.size(); field += 2) {
                String name = text(fields.get(field));
                String value = text(fields.get(field + 1));
                switch (name) {
                    case "companyName" -> companyName = value;
                    case "conclusion" -> conclusion = value;
                    case "summary" -> summary = value;
                    case "created" -> created = parseLong(value);
                    case "score" -> distance = parseDouble(value);
                    default -> {
                        //其余字段不参与展示
                    }
                }
            }
            //距离越大越不相似，超过阈值直接丢弃
            if (maxDistance >= 0 && distance > maxDistance) {
                continue;
            }
            entries.add(new KnowledgeEntry(null, null, null, companyName, null, conclusion,
                    summary, null, created, null));
        }
        return entries;
    }

    /**
     * 执行原始命令。
     *
     * @param command 命令
     * @param args    参数
     * @return 命令返回值
     */
    private Object exec(String command, byte[]... args) {
        CommandArgs<byte[], byte[]> commandArgs = new CommandArgs<>(ByteArrayCodec.INSTANCE);
        for (byte[] arg : args) {
            commandArgs.add(arg);
        }
        return commands().dispatch(keyword(command),
                new NestedMultiOutput<>(ByteArrayCodec.INSTANCE), commandArgs);
    }

    /**
     * 报告索引名，取自配置。
     *
     * @return 索引名
     */
    private String reportIndex() {
        String name = vectorProperties.getIndexName();
        return name == null || name.isBlank() ? "fd:kb:report" : name;
    }

    /**
     * 错误样本索引名。
     *
     * @return 索引名
     */
    private String errorIndex() {
        return reportIndex() + ERROR_SUFFIX;
    }

    /**
     * 构造自定义命令关键字，Lettuce 6 未提供工厂方法。
     *
     * @param command 命令名
     * @return 命令关键字
     */
    private ProtocolKeyword keyword(String command) {
        byte[] name = command.getBytes(StandardCharsets.UTF_8);
        return new ProtocolKeyword() {
            @Override
            public byte[] getBytes() {
                return name;
            }

            @Override
            public String toString() {
                return command;
            }
        };
    }

    /**
     * 获取 Lettuce 命令接口，首次使用时建立连接。
     *
     * @return 命令接口
     */
    private RedisCommands<byte[], byte[]> commands() {
        if (commands == null) {
            synchronized (this) {
                if (commands == null) {
                    RedisClient client = (RedisClient) lettuceConnectionFactory.getNativeClient();
                    //FT.SEARCH 在 RESP3 下返回 Map 结构，这里固定 RESP2 以便按数组解析
                    client.setOptions(ClientOptions.builder()
                            .protocolVersion(ProtocolVersion.RESP2)
                            .build());
                    commands = client.connect(ByteArrayCodec.INSTANCE).sync();
                }
            }
        }
        return commands;
    }

    /**
     * 字符串转字节。
     *
     * @param value 文本
     * @return 字节数组
     */
    private byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 字节转文本。
     *
     * @param value 值
     * @return 文本
     */
    private String text(Object value) {
        if (value instanceof byte[] bytes) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        return value == null ? "" : value.toString();
    }

    /**
     * 解析长整数。
     *
     * @param value 文本
     * @return 数值
     */
    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 解析浮点数。
     *
     * @param value 文本
     * @return 数值
     */
    private double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 空值转空串。
     *
     * @param value 文本
     * @return 非空文本
     */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /**
     * 转义 Tag 查询中的特殊字符。
     *
     * @param value 原始值
     * @return 转义后的值
     */
    private String escapeTag(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.replaceAll("([,.<>{}\\[\\]\"':;!@#$%^&*()\\-+=~ /\\\\])", "\\\\$1");
    }
}
