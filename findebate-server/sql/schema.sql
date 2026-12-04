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
