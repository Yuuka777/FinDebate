# FinDebate

财报多视角分析工具：四个 AI 分析师看同一份财报，分歧时自动多空辩论，最后由主管写出一份带价格区间与结论的报告。

数据全部来自本地 JSON（102 家 A 股公司，2022–2024 三年），不抓网页、不依赖第三方数据接口，只有模型调用走外部 API。

## 功能

| 能力 | 说明 |
| :--- | :--- |
| 四视角并行 | 商业模式、估值财务、逆向风险、长期确定性各一位独立分析师，同一套工具与数据，靠提示词塑造不同立场 |
| 分歧辩论 | 视角评分出现明显对立时，自动开一场多空辩论，双方只看自己的材料 |
| 主管报告 | 综合四视角与辩论，输出 Markdown 报告 + 结构化结论（通过 / 否决 / 待定）与三档价格区间，正文逐字流式返回 |
| 数值校验 | 报告里的每个数字都要能在数据源或前序材料中找到来源，超阈值自动重写，仍不通过则降级 |
| 预算与降级 | 单任务 Token 上限、调用前预检、超限熔断；主管不可用时产出降级报告而不是直接失败 |
| 用量台账 | 每次模型调用记录阶段、Agent、输入/输出 Token 与耗时，可按任务查询 |

## 技术栈

后端 Spring Boot 3.5 + LangChain4j 1.24 + MyBatis-Plus + MySQL 8；前端 Vue 3 + Vite + Element Plus。JDK 21。

## 目录

```
findebate/
├── findebate-server/          # 后端
│   ├── data/companies/        # 财报数据（102 家 JSON）
│   ├── sql/schema.sql         # 建库建表
│   └── src/main/java/com/findebate/
├── findebate-web/             # 前端
└── FinDebate-设计文档.md       # 设计说明
```

## 部署步骤

### 方式 A：Docker Compose（一条命令）

前置：安装 Docker Desktop；确保主机 8080、8081、3307、6380 端口空闲。

```bash
cp .env.example .env
# 编辑 .env，至少填入 LLM_API_KEY
docker compose up -d --build
```

首次构建会下载 Maven、Node 基础镜像并拉取依赖，约 5–10 分钟；之后启动只需十几秒。

| 服务 | 地址 |
| :--- | :--- |
| 前端 | http://localhost:8081 |
| 后端 | http://localhost:8080 |
| MySQL | localhost:3307（用户 root，密码见 `.env`） |
| Redis | localhost:6380 |

- 建表脚本在容器首次启动时自动执行（`sql/schema.sql` 挂载到 `/docker-entrypoint-initdb.d`）；
- 数据保存在命名卷 `mysql-data`、`redis-data`，`docker compose down` 不会丢数据，加 `-v` 才会删除；
- 后端通过环境变量注入数据库、Redis 与模型密钥，镜像里不含任何真实密钥；
- 前端由 Nginx 托管，`/api` 反向代理到后端，SSE 已关闭缓冲。

环境变量（`.env`）：

| 变量 | 说明 |
| :--- | :--- |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码，同时供后端连接使用 |
| `LLM_API_KEY` | 模型服务密钥，必填 |
| `LLM_BASE_URL` | 模型服务地址，默认百炼兼容接口 |
| `EMBEDDING_API_KEY` | 向量检索密钥，关闭时留空 |

### 方式 B：本地手动启动（开发调试）


### 1. 环境要求

| 组件 | 版本 | 说明 |
| :--- | :--- | :--- |
| JDK | 21 | 使用了虚拟线程 |
| Maven | 3.9+ | 构建后端 |
| Node.js | 18+ | 构建前端，实测 24.x |
| MySQL | 8.0 | 需支持 `JSON` 类型与 `ON DUPLICATE KEY UPDATE` |
| Redis | 7+ | 可选，当前仅预留向量检索配置，未启用时不影响启动 |

### 2. 建库建表

```bash
mysql -h 127.0.0.1 -u root -p < findebate-server/sql/schema.sql
```

脚本会创建 `findebate` 库与 4 张表（任务、视角结果、辩论记录、调用台账），表与字段均带中文注释。

### 3. 配置模型密钥

```bash
cd findebate-server/src/main/resources
cp application-dev.example.yml application-dev.yml
```

编辑 `application-dev.yml`，至少填写两项：

| 配置项 | 说明 |
| :--- | :--- |
| `spring.datasource.password` | 本机 MySQL 密码 |
| `findebate.llm.api-key` | 模型服务（OpenAI 兼容接口）的 Key |

> `application-dev.yml` 已被 `.gitignore` 排除，不会进入版本库。任何情况下都不要提交真实 Key。

模型地址与名称在 `application.yml` 的 `findebate.llm` 下，默认使用百炼兼容接口与 `deepseek-v4.1-flash`，可自行替换为其他 OpenAI 兼容服务。

### 4. 启动后端

```bash
cd findebate-server
mvn spring-boot:run
```

或者打包后运行：

```bash
mvn clean package -DskipTests
java -jar target/findebate-server-1.0.0.jar
```

启动成功的标志：

```
数据源加载完成，公司数=8
Started FinDebateApplication in x seconds
```

验证接口：

```bash
curl http://127.0.0.1:8080/actuator/health
curl http://127.0.0.1:8080/api/v1/companies
```

### 5. 启动前端

```bash
cd findebate-web
npm install
npm run dev
```

访问 **http://localhost:5173**。

Vite 已配置 `/api` 代理到 `http://127.0.0.1:8080`，前后端分别启动即可，无需额外跨域配置。

> 注意：开发服务器默认只监听 `localhost`，用 `127.0.0.1:5173` 可能连不上。

### 6. 生产构建（可选）

```bash
cd findebate-web
npm run build
```

产物在 `findebate-web/dist`，交给 Nginx 托管，并把 `/api` 反向代理到后端。

Nginx 需要为 SSE 接口关闭缓冲，否则报告不会逐字返回：

```nginx
location /api/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_http_version 1.1;
    proxy_set_header Connection '';
    proxy_buffering off;
    proxy_read_timeout 300s;
}
```

### 7. 首次使用

1. 打开前端 → 「新建分析」；
2. 选择标的，任务名会自动填成「代码 + 公司名」，可修改；
3. 点「创建任务」，再点「启动分析」；
4. 页面会依次显示四个视角结果、辩论（触发时）、报告正文；
5. 历史任务页可查看、重命名、删除任意任务。

## 配置说明

| 配置项 | 默认值 | 作用 |
| :--- | :--- | :--- |
| `findebate.data-dir` | `./data/companies` | 财报数据目录，相对后端启动目录 |
| `findebate.llm.api-key` | 无 | 模型密钥，必须在 `application-dev.yml` 填写 |
| `findebate.llm.model-name` | `deepseek-v4.1-flash-1017` | 模型名称 |
| `findebate.llm.custom-parameters.enable_thinking` | `false` | 关闭思考模式，避免输出额度被推理内容占满 |
| `findebate.budget.total-tokens` | `30000` | 单任务 Token 上限，达到 85% 停止新调用 |
| `findebate.max-concurrent-tasks` | `20` | 同时执行的任务数上限 |
| `findebate.task-timeout-seconds` | `180` | 单任务最长执行时间 |

## 数据说明

`findebate-server/data/companies/` 下每家一个 JSON，字段与单位见该目录的 `README.md`。新增公司只需按同样结构补一个文件，文件名与 `code` 一致，重启后自动加载。行业不做限定。

## 常见问题

| 现象 | 原因与处理 |
| :--- | :--- |
| 启动报 `Access denied` | `application-dev.yml` 中的数据库账号密码不正确 |
| 启动报 `Unknown database 'findebate'` | 未执行 `sql/schema.sql` |
| 报告不逐字出现、一次性显示 | 反向代理开启了缓冲，参考第 6 节关闭 `proxy_buffering` |
| 创建任务提示「请求体格式不正确」 | 请求体不是 UTF-8，命令行请用文件传参 |
| 端口占用 | 后端改 `server.port`，前端改 `vite.config.js` 的 `server.port` |
| 任务一直停在「研究中」 | 多为模型 Key 无效或网络不通，查看后端日志中的 `LLM_CALL_FAILED` |

## 免责声明

本项目仅用于技术演示，报告由 AI 生成，不构成任何投资建议。
