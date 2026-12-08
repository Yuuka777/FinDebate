-- FinDebate 建表脚本（MySQL 8.0+），执行方式：
-- mysql -uroot -p --default-character-set=utf8mb4 < schema.sql

CREATE DATABASE IF NOT EXISTS findebate
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE findebate;

CREATE TABLE IF NOT EXISTS analysis_task
(
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    company_code     VARCHAR(16)     NOT NULL COMMENT '股票代码，数据源主键',
    company_name     VARCHAR(128)    NOT NULL COMMENT '公司名称',
    task_name        VARCHAR(128)    NOT NULL COMMENT '任务名称，可重复，未指定时由服务端按任务号与公司名生成',
    status           VARCHAR(24)     NOT NULL DEFAULT 'CREATED' COMMENT '任务状态：CREATED/RESEARCHING/DEBATING/SYNTHESIZING/COMPLETED/FAILED',
    final_conclusion VARCHAR(16)     NULL COMMENT '最终结论：PASS/REJECT/GRAY',
    report_json      JSON            NULL COMMENT '结构化报告 JSON 文本',
    report_md        MEDIUMTEXT      NULL COMMENT '报告正文 Markdown',
    token_used       INT             NOT NULL DEFAULT 0 COMMENT '实际消耗 Token 合计',
    degraded         TINYINT         NOT NULL DEFAULT 0 COMMENT '是否降级：0 否 1 是',
    degrade_reasons  VARCHAR(256)    NULL COMMENT '降级原因，多个用逗号分隔',
    error_code       VARCHAR(64)     NULL COMMENT '失败错误码',
    error_msg        VARCHAR(512)    NULL COMMENT '失败原因',
    create_time      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_time      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    finish_time      DATETIME(3)     NULL COMMENT '完成时间',
    PRIMARY KEY (id),
    KEY idx_company_time (company_code, create_time),
    KEY idx_status (status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '分析任务';

CREATE TABLE IF NOT EXISTS perspective_result
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id     BIGINT UNSIGNED NOT NULL COMMENT '任务主键',
    perspective VARCHAR(32)     NOT NULL COMMENT '视角：BUSINESS/VALUATION/RISK/LONG_TERM',
    score       DECIMAL(3, 1)   NOT NULL COMMENT '评分，范围 1.0-5.0',
    headline    VARCHAR(256)    NOT NULL COMMENT '一句话摘要，用于 SSE 推送',
    `arguments` JSON            NOT NULL COMMENT '论据数组，每条不超过 80 字',
    blind_spot  VARCHAR(512)    NULL COMMENT '该视角的最大盲点',
    raw_output  MEDIUMTEXT      NULL COMMENT '模型原始输出，排查用',
    token_used  INT             NOT NULL DEFAULT 0 COMMENT '该视角消耗 Token',
    create_time DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_perspective (task_id, perspective)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '视角结果';

CREATE TABLE IF NOT EXISTS debate_record
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id        BIGINT UNSIGNED NOT NULL COMMENT '任务主键',
    focus          VARCHAR(512)    NOT NULL COMMENT '争议焦点，由代码生成',
    trigger_reason VARCHAR(64)     NOT NULL COMMENT '触发原因：SCORE_GAP/OPPOSITE_DIRECTION',
    bull_args      JSON            NOT NULL COMMENT '多方论据数组，每条不超过 100 字',
    bear_args      JSON            NOT NULL COMMENT '空方论据数组，每条不超过 100 字',
    token_used     INT             NOT NULL DEFAULT 0 COMMENT '辩论消耗 Token',
    create_time    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task (task_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '辩论记录，一轮制，每任务至多一条';

CREATE TABLE IF NOT EXISTS llm_call_log
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id       BIGINT UNSIGNED NOT NULL COMMENT '任务主键',
    stage         VARCHAR(16)     NOT NULL COMMENT '阶段：RESEARCH/DEBATE/SYNTHESIZE/REPAIR',
    agent         VARCHAR(32)     NOT NULL COMMENT 'Agent 标识：BUSINESS/VALUATION/RISK/LONG_TERM/BULL/BEAR/SUPERVISOR',
    model         VARCHAR(64)     NOT NULL COMMENT '模型名称',
    input_tokens  INT             NOT NULL DEFAULT 0 COMMENT '输入 Token',
    output_tokens INT             NOT NULL DEFAULT 0 COMMENT '输出 Token',
    total_tokens  INT             NOT NULL DEFAULT 0 COMMENT '合计 Token',
    estimated     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否为字符数估算值：0 实测 1 估算',
    success       TINYINT         NOT NULL DEFAULT 1 COMMENT '调用是否成功：0 否 1 是',
    duration_ms   INT             NOT NULL DEFAULT 0 COMMENT '调用耗时（毫秒）',
    create_time   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_task (task_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '模型调用台账，只增不改';

CREATE TABLE IF NOT EXISTS industry_rule
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    industry    VARCHAR(64)     NOT NULL COMMENT '行业名，与数据源的 industry 完全一致',
    rule_text   VARCHAR(512)    NOT NULL COMMENT '规则文本，注入视角系统提示词',
    sort_no     INT             NOT NULL DEFAULT 0 COMMENT '同行业内的展示顺序',
    enabled     TINYINT         NOT NULL DEFAULT 1 COMMENT '是否启用：0 否 1 是',
    create_time DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_time DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_industry_rule (industry, rule_text),
    KEY idx_industry (industry, enabled)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '行业规则，按行业精确匹配后注入视角提示词';

INSERT IGNORE INTO industry_rule (industry, rule_text, sort_no)
VALUES ('银行', '不适用毛利率，grossMarginPct 为 null，禁止讨论毛利率高低', 1),
       ('银行', '利润受拨备计提影响，应关注净息差、不良率与资本充足率', 2),
       ('证券', '业绩与市场成交量高度相关，牛熊切换会显著放大利润波动', 1),
       ('证券', '自营投资收益占比高时，PE 在牛市高点容易失真', 2),
       ('保险', '利润受准备金折现率假设影响，新业务价值比净利润更能反映经营质量', 1),
       ('房地产', '关注合同负债与存货周转，毛利率受项目结算节奏影响', 1),
       ('半导体', '强周期行业，盈利低点 PE 失效，应结合 PB 与资本开支周期判断', 1),
       ('电池', '关注产能利用率与价格竞争，资本开支强度高会侵蚀自由现金流', 1),
       ('酿酒行业', '关注合同负债与渠道库存，毛利率高可能被渠道囤货放大', 1),
       ('家电行业', '关注地产后周期与出口占比，毛利率受铜、钢等原材料价格影响', 1),
       ('电力行业', '受电价政策与燃料成本影响，资本开支大但现金流相对稳定', 1),
       ('化学制药', '受集采与医保谈判影响，关注研发费用资本化比例', 1),
       ('汽车整车', '关注销量、单车利润与价格竞争，降价会直接压缩毛利率', 1),
       ('通信设备', '受运营商资本开支周期影响，订单与收入确认波动较大', 1),
       ('软件开发', '关注收入确认方式与研发资本化比例，合同负债反映续费情况', 1),
       ('电子元件', '关注下游景气度与库存周期，毛利率随产能利用率波动', 1),
       ('消费电子', '关注大客户集中度与新品周期，代工业务毛利率天然偏低', 1),
       ('有色金属', '强周期行业，利润随金属价格波动，PE 在盈利高点容易失真', 1),
       ('食品饮料', '关注渠道库存与提价能力，成本端受农产品价格影响', 1);

CREATE TABLE IF NOT EXISTS chat_session
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    title         VARCHAR(128)    NOT NULL DEFAULT '新对话' COMMENT '会话标题，取首条提问前 20 字',
    token_used    INT             NOT NULL DEFAULT 0 COMMENT '会话累计 Token，按增量口径累加',
    message_count INT             NOT NULL DEFAULT 0 COMMENT '消息条数，含用户与助手',
    summary       TEXT            NULL COMMENT '历史摘要，压缩后写入，最多 800 字',
    summary_seq   INT             NOT NULL DEFAULT 0 COMMENT '摘要覆盖到的消息序号',
    create_time   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_time   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '对话会话';

CREATE TABLE IF NOT EXISTS chat_message
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id     BIGINT UNSIGNED NOT NULL COMMENT '所属会话',
    role           VARCHAR(16)     NOT NULL COMMENT 'user / assistant',
    seq            INT             NOT NULL DEFAULT 0 COMMENT '会话内序号，由 Redis 入队时分配',
    content        TEXT            NOT NULL COMMENT '消息正文，用户消息带引用标记行',
    refer_task_ids VARCHAR(255)    NOT NULL DEFAULT '' COMMENT '引用的报告任务 id，逗号分隔',
    token_used     INT             NOT NULL DEFAULT 0 COMMENT '本条的模型用量，用户消息为 0',
    create_time    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_seq (session_id, seq),
    KEY idx_session (session_id, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '对话消息';

CREATE TABLE IF NOT EXISTS chat_material
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id  BIGINT UNSIGNED NOT NULL COMMENT '所属会话',
    task_id     BIGINT UNSIGNED NOT NULL COMMENT '报告任务主键',
    seq_no      INT             NOT NULL COMMENT '会话内编号，对应报告N',
    label       VARCHAR(64)     NOT NULL COMMENT '标签，形如 报告1·五粮液',
    content     MEDIUMTEXT      NOT NULL COMMENT '单份报告材料全文，生成后不再变化',
    create_time DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_task (session_id, task_id),
    KEY idx_session_seq (session_id, seq_no)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '会话材料快照';

