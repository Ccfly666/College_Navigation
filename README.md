# 智能高考志愿填报平台（College Navigation）

基于 Spring Boot 的 Java 后端实习项目：以真实 2025 年高考录取历史数据为基础，提供院校/专业查询、3+1+2 选科匹配、智能志愿推荐、AI 志愿助手（Function Calling + Memory + RAG）、情感分析与演示商城。

> 数据口径：除特别说明外，录取与政策数据均为 2025 年（含少量 2026 补充）历史资料，仅用于技术演示，不作为实时填报依据。

## 1. 项目简介

- 单体 Spring Boot 应用，后端 + Vue 2 静态前端打包为一个可执行 JAR。
- 核心模块：用户/认证、高考数据查询、智能志愿（推荐、方案、锁定/替换、多方案）、AI 志愿助手（SSE、工具调用、会话与长期偏好、RAG 政策问答）、专业测评、评论与情感分析、商城/购物车/订单/钱包/充值演示。
- 当前最终版本（V2）位于项目根目录；在线推理只依赖 Java + ONNX Runtime + 云端大模型 API，不需要额外 Python 服务或 GPU。

## 2. 技术栈

- Java 8、Spring Boot 2.7.11、Maven 3.6.1
- Spring Security + JWT + BCrypt、Spring WebSocket/SSE
- MyBatis、PageHelper、MySQL 8.0
- Redis（缓存、AI 滑动窗口限流，失败时降级）
- RabbitMQ（Outbox/TTL/死信/确认，当前本地默认关闭）
- Vue 2 静态页面（无独立构建服务）
- ONNX Runtime 1.20 + BGE `bge-small-zh-v1.5`（512 维）
- 智谱 GLM-4-Flash（`glm-4-flash-250414`）

## 3. 核心架构及目录结构

```text
College_Navigation/
├─ src/main/java/com/lyh/collegenavigation/
│  ├─ CollegeNavigationApplication.java
│  ├─ controller/        Controller（薄控制层）
│  ├─ service/           Service（业务逻辑）
│  ├─ mapper/            MyBatis Mapper / SQL
│  ├─ entity/            数据实体
│  ├─ dto/               请求 DTO
│  ├─ common/            Result/PageResult/DbRows/ProfileValidator
│  ├─ exception/         全局异常处理
│  ├─ config/            AiSettings、BackendJobs、SmartRules、WebSocketConfig
│  ├─ security/          SecurityConfig、JWT、BCrypt、认证过滤器
│  ├─ cache/             Redis 缓存与限流存储
│  ├─ mq/                RabbitMQ Outbox 消息配置
│  ├─ recommendation/    智能志愿推荐引擎
│  ├─ agent/             Agent + tool/ + memory/ + rag/
│  ├─ ai/                云端模型流式客户端与 AI 执行器
│  └─ websocket/         WebSocket 聊天/AI 端点
├─ src/main/resources/
│  ├─ application.yml / application-dev.yml / application-prod.yml
│  ├─ sentiment/         情感模型与词典（classpath）
│  ├─ statistics/        薪资/能力统计
│  ├─ ai/                Redis 限流 Lua
│  └─ static/            前端静态资源与校徽/封面
├─ src/test/              Java 自动化测试 + 前端 Node 测试
├─ python/
│  ├─ data_processing/   采集、清洗、导入、种子脚本
│  ├─ knowledge/         知识库构建
│  ├─ sentiment/         情感模型离线导出
│  ├─ evaluation/        性能/推荐/RAG/Agent 评估与回归
│  └─ requirements.txt
├─ data/
│  ├─ models/bge-small-zh-v1.5/
│  ├─ models/legacy/     trained_bayes_classifier.pkl
│  ├─ agent_knowledge/   corpus.jsonl、embedding-index.npz、来源清单
│  ├─ gaokao/            归一化数据集、补充数据集、来源与许可
│  ├─ smart_volunteer/   专业目录来源与映射
│  └─ school-logos/      校徽映射与许可元数据
├─ database/
│  ├─ init/schema.sql
│  ├─ migration/         V20261208_02 ～ V20261222_08
│  └─ backup/            V2 / 历史 Agent / staging 备份
├─ scripts/              start.ps1 / stop.ps1 / start.sh / stop.sh、benchmarks/
├─ deploy/               compose.yaml、.env.example
├─ runtime/              College_Navigation.jar、redis/、config/、logs/（不进 Git）
├─ archive/
│  ├─ V0-original/       原始未优化版本最小源码
│  └─ V1-stable/         V1 完整可执行 JAR 与配置模板
├─ pom.xml
├─ .gitignore
└─ README.md
```

- 统一包名：`com.lyh.collegenavigation`。
- Controller 不直接操作数据库；原 `Admin`、`index`、`Major_trend`、`Major_predict`、`Major_navigation`、`UserLogin` 的业务逻辑已下沉到 Service（`AdminService`、`HomeStatisticsService`、`MajorTrendService`、`AssessmentService`、`QuestionnaireService`、`UserAccountService`）。
- 配置统一在 `application.yml`，本地/生产差异在 `application-dev.yml`、`application-prod.yml`；私有配置在 `runtime/config/`（不进 Git）。
- 所有项目专属路径通过 `--college.home=<项目根目录>` 解析，兼容 Windows/Linux，不再硬编码用户目录或盘符。
- 工程整理结果：项目相关占用由约 3.29 GiB 精简至项目文件约 885 MiB（本地 `.git` 基线另约 148 MiB）；历史 reports、历史 MD、旧发布包、重复 JAR、临时中间件环境已清理；4 个 staging 数据库已备份并删除；本地 Redis 6389、正式数据库与 8080 正式服务保持可用。

## 4. MySQL 优化

- 两分支 UNION 分页计数改为 `select_COUNT` 标量计数，减少临时表物化。
- 院校地区筛选将小表 `province.id` 转为 CHAR，恢复 `school` 索引范围扫描。
- 评论表新增 `(major, good DESC, id DESC, emotion)` 联合索引，分页检查行数 205→10。
- 购物车多商品下单由逐条读取改为参数化 `IN` 批量读取（6 条 SQL→1 条）。
- 删除与主键重复的 `idx_username_unique`。
- 历史优化结果（规范化前实测，真实 MySQL 8.0.32）：
  - 指定年计数 P50 `13.520 → 10.248 ms`
  - 购物车读取 P50 `2.155 → 0.515 ms`
  - 院校地区独立谓词检查行数 `1,193 → 174`
  - 最终只读复测样例：`year_asc` 平均 10.76 ms、`deep`（OFFSET 200）平均 14.75 ms、`catalog_filter` 平均 0.49 ms。
- 口径：本机回环、短时采样；当前重构未重跑性能专项。

## 5. Redis 缓存及限流

- `QueryCache` 缓存列表/统计查询，缓存失败 fail-open，不阻塞业务。
- 用户维度 AI 请求使用 Redis Lua 滑动窗口限流；Redis 不可用时使用有界本地降级窗口。
- 历史对比（真实 Redis 5.0.14.1 / 6389，本机短时 2s×2 次闭环，含客户端开销）：并发 10/50/100 时 `/start_select` 缓存开启相对关闭吞吐约提升至 6.5 / 5.2 / 4.4 倍，P95 分别下降约 84.6% / 87.6% / 84.9%（约为关闭时的 1/6.5、1/8.0、1/6.6）。数字仅表示本机缓存收益，不代表生产容量。
- 本次规范化后已恢复本地 Redis 6389 便携服务并验证真实连接与缓存写入。

## 6. RabbitMQ、Outbox 与库存一致性

- 订单/超时等使用 Outbox 表持久化，RabbitMQ 使用 Publisher Confirm、消息 TTL、死信 `x-death` 与失败重试；数据库定时兜底处理过期订单。
- 生产/默认配置 `backend.rabbit.enabled=false`；Compose 模板在 `deploy/compose.yaml`。
- 历史真实 RabbitMQ 4.4.1（隔离端口 5673、H2 隔离库）验证 2/2 通过：Confirm、TTL/死信、Outbox 消费、过期回补、重复/失败消息安全。
- 真实 MySQL 并发下单验证（staging 一次性测试库）：20 并发 5 成功、15 个 409，库存不为负；同幂等键只生成一单、重复取消只回补一次、重复支付只记一次销售。
- 本次整理已按授权删除临时 RabbitMQ/Erlang 测试环境；`RabbitLiveTest` 仍保留，启用 `COLLEGE_RABBIT_TEST=true` 和外部 broker 后可运行。
- 当前云服务器演示实例未安装 RabbitMQ（无 Docker，约 1.8 GiB 内存且无 Swap），为不影响其他服务保持 `backend.rabbit.enabled=false`，订单超时使用数据库定时兜底；这不是 RabbitMQ 云端运行验收。

## 7. Spring Security、JWT、BCrypt

- Spring Security 过滤器支持 Session 与 `Authorization: Bearer <JWT>`；JWT HS256 密钥从 `runtime/config/jwt-secret.key` 或环境变量读取。
- 登录使用 BCrypt 校验，支持会话固定防护与 WebSocket 会话撤销；管理员/用户接口按角色与归属校验。
- 本次验证：匿名访问需登录接口 401；JWT 有效通过、非法 token 401；四个 `demo_*` 账号登录并读取资料成功。

## 8. 智能推荐算法

- 只使用 2025 年、本省、本人物理/历史类的真实录取记录；严格校验 12 位选科掩码。
- 分差 `d = 分数 - 历史最低分`：冲 `[-15,-1]`、稳 `[0,14]`、保 `[15,35]`。
- 基础六维（专业、地区、院校层次、分差、兴趣、性质）+ 收藏 + 足迹（按北京时间自然日衰减，近 30 天），策略支持 `COMPOSITE` 等；同校上限默认 3、按档配额与稳定排序。
- 支持锁定/移动/替换/删除/重算、多方案保存/复制/比较/删除；所有写操作从认证获取本人身份，版本冲突返回 409。
- 历史 A/B/C/D 评估（5 个画像平均值）：专业偏好命中率 `0.00/0.58/0.64/0.70`，兴趣维度均分 `0/0/75.05/76.35`，收藏关联命中率 `0/0/0/0.46`；地区偏好命中率并非单调（`0.00/0.48/0.40/0.34`），未调数据制造全指标提升；所有组选科违规 0、重复 0。20 次预览 P95 23.1 ms（历史 staging 实测）。

## 9. AI Agent、Tool Calling、Memory 与 RAG

- 云端 GLM Function Calling + SSE 流式输出；每轮最多 4 次模型调用、6 次工具执行，复用线程池、并发上限与 Redis 滑动窗口限流。
- 工具范围：已知/未知分数查询、2025 录取查询、政策知识检索、智能推荐预览、当前预览调序/锁定、方案诊断、长期偏好预览/确认；模型只操作预览，不持有直接写已存方案的工具。
- 服务端校验未调用修改/诊断工具时不得声称成功；方案保存需显式确认 + 预览令牌幂等 + 归属校验。
- Memory：Redis 保存最近 10 轮上下文与当前任务条件（30 分钟），MySQL 保存会话、消息、已确认长期偏好与工具日志；用户可查看/删除。
- RAG：51 份 2025 公开资料、701 个片段；BM25 + BGE 向量 + RRF + 省份/批次/类别/数量条款匹配规则；来源卡片带官方链接。BGE 模型通过 ONNX Runtime 在 Java 进程内加载（默认 `data/models/bge-small-zh-v1.5`）。
- 离线检索评估（30 题、文档级，不调用真实生成模型）：完整方案 Recall@3 `0.933`、Recall@5 `0.967`、MRR `0.925`、P95 `60.62 ms`；BM25 Recall@5 `1.000`、MRR `0.891`；BGE Recall@5 `0.833`。该结果不等同于真实 LLM 端到端答案准确率。
- 历史 Agent 评估（真实 GLM-4-Flash）：19 项 15 项通过（78.9%），16 个真实模型任务 12 通过（75%），平均 4.57 s、平均工具调用 0.68 次；曾观察到的失败包括模型未调用工具、院校对比 `AI_INVALID_RESPONSE`、个别政策检索偏差，属于已记录限制。

## 10. 情感预测

- 线上推理使用 Java 读取 classpath `sentiment/model.json`、词表和停用词，不依赖 Python 或 Spark；`SentimentParityTest` 与历史 263 条参考输入保持一致。
- `trained_bayes_classifier.pkl` 为离线训练来源材料，存放在 `data/models/legacy/`；离线导出脚本在 `python/sentiment/`。
- 本次验证：`/init_emotionmodel` 返回 1，模型加载正常。

## 11. 数据库及知识库规模

- MySQL 正式库 `college_navigation`：52 张基表 + 2 个视图（信息架构统计共 54），逻辑体积约 46 MiB。
- 录取事实 32,320 条（2025 年 29,527 + 2026 年补充 2,793）；院校 1,193；院校专业关系 19,302；学校档案 481；专业 1,275。
- 知识库：51 份文档、701 个片段。
- 用户 33 个，其中包含 5 个演示账号（`cc` 管理员，`demo_med`、`demo_law`、`demo_biz`、`demo_skill` 学生画像账号）；演示数据、AI 会话/记忆、方案、收藏与足迹均保留。
- 规范化后已删除 4 个 staging 测试库；备份在 `database/backup/`（V2 完整逻辑备份、Agent 上线前备份、staging/早期参考备份）。原始早期 schema 另存于 `archive/V0-original/database/`。

## 12. 关键性能指标及测试口径

> 下表除“本次规范化后测试”外，均为工程整理前在本机实测的历史数据，用于简历/面试回顾；本次包名与配置重构后未重新运行性能压测与全量评估。

| 项目 | 结果 | 口径与环境 |
| --- | --- | --- |
| 自动化测试（本次重构后） | `mvn -o clean package`：124 项，0 失败/错误，3 跳过；开启真实 Redis 后 `mvn -o test`：**133 项，0 失败/错误，1 跳过（Rabbit 可选）** | Windows 11、JDK 1.8.0_212、Maven 3.6.1、MySQL/Redis 实际测试 |
| 前端测试 | 9 个 `.test.cjs` 文件全部通过 | Node 24，`node --test src/test/frontend/*.test.cjs` |
| HTTP 接口性能（历史） | `/start_select` 开缓存 10/50/100 并发 QPS 743.6/839.2/846.5，P95 20.1/93.2/186.3 ms；`/api/catalog/schools` 约 998–1123 QPS；登录 bcrypt 约 114–121 QPS；0% 错误 | 本机回环，短时闭环 1.5–2 s × 2 次，非生产容量承诺 |
| MySQL 优化（历史） | 见第 4 节 | 真实 staging MySQL 8.0.32，30 次采样/5 次预热或配对测试 |
| Redis 缓存（历史） | 见第 5 节：并发 10/50/100 吞吐 ×6.5/×5.2/×4.4 | 本机真实 Redis 6389，2 s × 2 次 |
| RabbitMQ/并发（历史） | RabbitLiveTest 2/2；20 并发下单 5 成功/15 409、不超卖 | 隔离 5673 broker + H2；真实 MySQL staging 并发脚本 |
| RAG 离线评估（历史） | 完整方案 Recall@3 0.933、Recall@5 0.967、MRR 0.925 | Python 离线复现检索，不是 LLM 答案评估 |
| Agent（历史） | 19 项 15 通过；真实模型任务 12/16；平均 4.57 s | 免费 GLM，本机 staging，样组非全量 |

本次规范化后的实际冒烟（2026-12-24）：

- 8080 静态页面（Login/index/smart/JS/CSS）200；4 个 `demo_*` 账号登录成功（`cc` 保持原密码，未在自动化中重置或猜测）；JWT 有效/非法 token 行为正确；目录分页正常。
- 智能志愿：正式库只读预览成功；在临时恢复库上完成预览、保存方案、删除方案；临时库随后删除。
- 商城：在临时恢复库上完成 20 并发下单、幂等、取消、钱包支付、超时回补脚本，退出码 0。
- 情感模型加载返回 1；Redis 6389 `PONG` 且 DB1 有真实缓存键；计划任务 `CollegeNavigation-LocalProduction` 停止再启动后 8080 返回 200。
- 真实 GLM 政策问答通过：加载 51 文档/701 片段，调用 `searchKnowledge` 工具，回答“2025年贵州省普通类本科批可以填报96个专业（类）平行志愿”，引用 `gz-rules-4`，临时会话已清理。

## 13. 本地启动及云部署方法

### 本地（Windows）

```powershell
Set-Location <项目根目录>
# 方式一：脚本（自动启动项目内 Redis 6389 与 8080 服务）
.\scripts\start.ps1
# 停止
.\scripts\stop.ps1
# 方式二：手工构建/运行（Maven 产物在 target，需复制到 runtime 后才与运行 JAR 一致）
mvn -o clean package
Copy-Item target\College_Navigation-0.0.1-SNAPSHOT.jar runtime\College_Navigation.jar
java -jar runtime\College_Navigation.jar --college.home="$PWD" --spring.profiles.active=dev
```

- 本地地址：`http://127.0.0.1:8080/CN_Web/HTML/Login.html`
- 本地计划任务：`CollegeNavigation-LocalProduction`（项目根目录 JAR + `runtime/config`）；`CollegeNavigation-StagingAudit` 已停用。
- 私有配置：`runtime/config/local.properties`（数据库密码等）、`runtime/config/jwt-secret.key`、`runtime/config/ai-api-key.txt`；以上文件与 `runtime/`、`archive/` 均被 `.gitignore` 排除。

### Linux / 云服务器（JAR + systemd，通用说明）

- 目标运行结构：独立项目目录（例如 `<deploy-root>`）内放置 `runtime/College_Navigation.jar`、`data/models/bge-small-zh-v1.5/`、`runtime/config/`（私有配置，权限 600）及 `runtime/logs/`；MySQL 使用独立数据库和最小权限应用账号，Redis 使用独立逻辑数据库，禁止清空共享 Redis。
- 生产 profile：`--spring.profiles.active=prod`，默认端口 **8070**、`server.address=0.0.0.0`；`--college.home=<deploy-root>` 解析模型、日志与私有配置。
- systemd 参考：`User=collegenav`，`ExecStart=/usr/bin/java -Xms96m -Xmx288m -XX:MaxMetaspaceSize=112m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:MaxDirectMemorySize=64m -jar <deploy-root>/runtime/College_Navigation.jar --college.home=<deploy-root> --spring.profiles.active=prod`；`Restart=on-failure`、`SuccessExitStatus=143`。实际资源参数按服务器内存调整。
- 运维：`systemctl start|stop|restart college-navigation`，日志在 `runtime/logs/application.log`（或 `journalctl -u college-navigation`）。`scripts/start.sh`/`stop.sh` 可作为无 systemd 环境的替代方式。
- AI/RAG 依赖：`data/models/bge-small-zh-v1.5/`（ONNX、Tokenizer、词表、manifest）与 MySQL 中 51 份知识文档/701 片段；无需 Python 在线服务或 GPU。
- RabbitMQ 为可选增强：当前云端因内存/组件限制默认关闭并使用数据库兜底；资源充足时可复用 broker 或 `deploy/compose.yaml`，启用后需单独验收订单超时、死信与库存回补。
- 云服务器最小部署文件：`runtime/College_Navigation.jar`、`data/models/bge-small-zh-v1.5/`、MySQL 初始化/迁移 SQL 或数据库备份、必要的私有配置、启动脚本/systemd 单元与 `README.md`。
- 不需要上传：`archive/`、历史版本 JAR、原始采集数据、私有 `runtime/config/`、数据库备份、Windows Redis 可执行文件、Python 缓存和评估输出；`data/agent_knowledge` 仅在重建知识库时需要，数据库备份已包含已导入知识库。

## 14. 演示账号用途

- `cc`：管理员演示账号，保留原密码、余额与订单（不在仓库/README 记录密码）。
- `demo_med`：贵州物理类医学方向画像演示。
- `demo_law`：贵州历史类法律/公共管理方向画像演示。
- `demo_biz`：贵州历史类财经方向画像演示。
- `demo_skill`：贵州物理类技能应用方向画像演示。
- 演示账号用于受控本机演示；密码保存在私有配置 `runtime/config/demo-accounts.md`（已加入 `.gitignore`），公开 GitHub 版本不写入明文口令。初始化脚本 `python/data_processing/seed_demo_candidates.py` 可重建演示画像与足迹，不会删除其他历史行为。

## 15. V0、V1、V2 版本说明

| 版本 | 位置 | 大小/校验 | 说明 |
| --- | --- | --- | --- |
| V0 原始未优化版本 | `archive/V0-original/` | 约 130 MiB；1,690 个原始 src/pom/pkl 文件与源 zip SHA-256 一致 | 来自 `College_Navigation_backup_20261208_153040.zip`（解压校验后原 zip 已删除）；保留完整原始 `src/`、`pom.xml`（含 Spark/Hadoop/Hive/Kafka/Flume 依赖）、原始 `trained_bayes_classifier.pkl`；已删除旧 target/out/旧 JAR/venv/IDE。**原 zip 无完整数据库备份**；`archive/V0-original/database/` 是两个 2026-12-08 staging 的 schema 参考，不冒充原始数据库。 |
| V1 最终优化前稳定版本 | `archive/V1-stable/College_Navigation.jar` | 完整 JAR；SHA-256 `a3163a877ea67d1dfb51a3768f0e692995335deebaf359919b5c3c8bed8f1da9` | 2026-12-23 21:50 的 `release-ui-20261223-215021` 完整可执行 JAR；保留 `application.properties.example`；未采用差异归档。项目没有 Git 历史，也无 V1 独立源码快照。 |
| V2 当前最终版本 | 项目根目录 + `runtime/College_Navigation.jar` | 当前重构后 JAR；SHA-256 `c9c0ddf4a77b422533674b92487059b2a16b382fd4b901b10bb145c222f8a171`（约 263 MiB） | 唯一当前运行版本；包名与目录规范化后重新构建，获 `CollegeNavigation-LocalProduction` 任务运行。 |

## 16. 当前已知限制

- 免费 GLM 偶尔不主动调用工具或出现院校对比 `AI_INVALID_RESPONSE`；已对未调用工具的“声称修改/诊断”做服务端兜底，但上游工具协议异常仍可能偶发。
- 政策知识库固定为 2025 年公开资料，非实时招生政策；RAG 离线检索评估不等于真实 LLM 生成答案准确率。
- 性能数据为历史本机短时观测（非 JMeter/非生产长稳压测），重构后只做功能与连接回归。
- RabbitMQ 当前本地与云服务器默认关闭（云端资源不足，保留数据库定时兜底）；历史 RabbitMQ 验收在隔离 broker/H2 完成，需要时使用 Docker Compose 或重新准备 broker。
- 本地 `cc` 演示账号保持原密码，未在整理中重置；如忘记密码需通过受控方式重置。
- 历史版本 V1 只有编译 JAR，没有独立源码快照；项目自 2026-12-24 起建立本地 Git 基线（不包含远程）。
