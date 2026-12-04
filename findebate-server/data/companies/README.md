# data/companies 数据说明

102 份 JSON，每份一家公司，各含 2022–2024 三个完整年度，覆盖 16 个行业。启动时由 `CompanyRepository` 全量加载进内存，工具层只读内存，不查库、不联网。

## 字段口径

| 字段 | 类型 | 说明 |
| :--- | :--- | :--- |
| `code` | string | 股票代码，同时是文件名与加载主键 |
| `name` | string | 公司名称 |
| `industry` | string | 行业分类名，来自数据源 |
| `asOf` | string | 行情快照日，全部为 `2026-10-13`，不是财报截止日 |
| `quote.price` | number | 股价，元 |
| `quote.sharesYi` | number | 总股本，亿股 |
| `quote.currency` | string | 固定 `CNY` |
| `annual[].year` | int | 财年，升序排列 |
| `annual[].revenueYi` | number | 营业收入，亿元 |
| `annual[].netProfitYi` | number | 归母净利润，亿元 |
| `annual[].ocfYi` | number | 经营现金流净额，亿元 |
| `annual[].equityYi` | number | 归母净资产，亿元 |
| `annual[].totalDebtYi` | number | 负债合计，亿元 |
| `annual[].capexYi` | number \| null | 资本开支，亿元；早期两家公司（000001、601318）为 `null` |
| `annual[].grossMarginPct` | number \| null | 毛利率百分数；银行不适用，为 `null` |
| `annual[].eps` | number | 每股收益，元/股 |
| `peers` | string[] | 同业代码，全部指向本目录内的文件 |

金额统一为亿元并保留 2 位小数，比率保留 2 位小数。

## 构成

| 项 | 数量 |
| :--- | :--- |
| 公司 | 102 家 |
| 行业 | 16 个（银行、半导体、通信设备、酿酒、汽车整车、证券、电力、电池、医药、家电等） |
| 年度 | 2022–2024，每家 3 年 |

行业分布不做限定，数据目录里有哪家就加载哪家；新增公司只需按结构补文件。

## 使用限制

1. **`ocfYi` 不是自由现金流**：它没有扣除资本开支，工具层与报告统一称"经营现金流"，不使用 FCF 措辞。
2. **`capexYi` 尚未参与计算**：字段已随数据提供，但当前工具层只输出经营现金流相关指标；后续可据此补充自由现金流与资本开支强度。
3. **股本为估算值**：`price × sharesYi` 与源数据总市值一致，但与年报股本有约 0.5% 偏差；PE 一律用 `price / eps` 计算，不反推市值。
4. **亏损公司 PE 不适用**：少数公司净利润为负，`eps` 为负，工具层对这类公司返回"PE 不适用"，不要按高估值理解。
5. **行情为单一时点**：三年年报共用同一股价，不做历史估值分位。

## 扩充方式

新增公司时按上述结构补一个 `{code}.json`，`annual` 按年份升序，同步更新相关公司的 `peers`。启动时会校验必填字段、年度条数与年份顺序，不合格的文件跳过并打日志。
