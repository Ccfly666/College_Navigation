# 智报未来 · College Navigation

基于 Spring Boot 与 AI Agent 的智能高考志愿填报平台，融合高考数据检索、个性化推荐、智能志愿规划、职业兴趣测评与大模型辅助决策，为考生提供从院校专业探索到志愿方案生成的一站式服务。

系统以 Java 后端为核心，结合 MySQL、Redis、RabbitMQ 构建业务服务，通过 Tool Calling、Memory 与 RAG 实现具备业务查询、政策检索和志愿规划能力的 AI 升学助手。

## 1. 技术栈

| 技术领域 | 技术选型 |
| --- | --- |
| 后端框架 | Java 8、Spring Boot 2.7.11、Spring MVC |
| 数据持久化 | MyBatis、PageHelper、MySQL 8.0 |
| 缓存与限流 | Redis、Lua、Cache Aside、滑动窗口 |
| 消息队列 | RabbitMQ、Transactional Outbox、TTL、DLX、Publisher Confirm |
| 认证授权 | Spring Security、JWT、BCrypt |
| 并发与通信 | ThreadPoolExecutor、WebSocket、SSE |
| AI Agent | GLM-4-Flash、Tool Calling、Memory、RAG |
| 混合检索 | BGE-small-zh-v1.5、BM25、RRF、ONNX Runtime |
| 推荐算法 | 多条件过滤、多维加权评分、Top-K、分档配额 |
| 前端  | Vue 2、Axios、ECharts |
| 数据处理 | Python、数据清洗、知识库构建、模型导出 |
| 工程与部署 | Maven、Git、Linux、systemd、Docker Compose |

## 2. 核心功能

| 功能模块 | 功能介绍 |
| --- | --- |
| 院校与专业查询 | 院校信息、专业目录、历年录取分数、多条件筛选及分页查询 |
| 智能选科匹配 | 支持新高考 3+1+2 模式，根据首选科目与再选科目匹配专业要求 |
| 个性化推荐 | 结合成绩、兴趣、专业偏好、地域偏好、收藏及查询足迹生成推荐结果 |
| 智能志愿规划 | 冲稳保分档、多套方案、志愿锁定、调序、替换、重算及方案对比 |
| AI 升学助手 | 多轮对话、政策问答、业务工具调用、推荐解释及志愿方案预览 |
| 用户画像 | 成绩档案、兴趣偏好、收藏管理、查询足迹及长期记忆 |
| 职业兴趣测评 | 霍兰德职业兴趣测评与六维兴趣画像分析 |
| 评论与情感分析 | 专业评论、点赞及基于机器学习模型的情感预测 |
| 商城与订单 | 商品管理、购物车、模拟钱包支付、订单管理及超时库存回补 |
| 后台管理 | 用户、院校、专业及业务数据管理 |

## 3. 系统架构

```mermaid
flowchart TD
    U[Vue 2 / Axios / ECharts] -->|HTTP / WebSocket| S[Spring Security / JWT]
    S --> C[Controller]
    C --> B[Service 业务层]
    B --> M[MyBatis Mapper]
    M --> DB[(MySQL)]
    B --> R[(Redis)]
    B --> O[Outbox / RabbitMQ]
    O --> B
    B --> REC[智能志愿推荐引擎]
    B --> A[AI Agent]
    A --> T[Tool Calling]
    T --> B
    A --> MEM[Memory]
    MEM --> R
    MEM --> DB
    A --> K[RAG 混合检索]
    K --> DB
    K --> E[BGE / BM25 / RRF]
    A --> L[GLM API]
```

采用 Spring Boot 单体分层架构，按照 Controller、Service、Mapper、Entity、DTO 组织核心业务，并将认证、缓存、消息队列、推荐引擎和 AI Agent 划分为独立功能模块。前后端资源统一打包为可执行 JAR，支持 Windows 与 Linux 环境运行。

## 4. 核心技术亮点

### 4.1 MySQL 查询优化

- 基于联合索引、查询执行计划与分页 SQL 优化高考录取数据检索。
- 优化 UNION 分页计数逻辑，减少临时表物化开销。
- 通过联合索引优化评论排序及分页查询。
- 使用参数化 IN 查询实现购物车商品批量读取，减少数据库交互次数。

### 4.2 Redis 高性能缓存与限流

- 采用 Cache Aside 模式缓存录取查询及统计结果。
- 结合空值缓存、TTL 随机化、互斥锁与 Lua 原子操作处理缓存穿透、击穿及集中失效。
- 基于缓存版本控制与 Outbox 失效机制处理数据库更新后的缓存一致性。
- 使用 Redis ZSet、Redis TIME 与 Lua 实现用户级滑动窗口限流。
- 提供缓存异常降级及本地限流机制，维持核心业务可用性。

### 4.3 RabbitMQ 与订单一致性

- 使用数据库事务与条件更新实现库存原子扣减。
- 基于 Transactional Outbox 与 Publisher Confirm 实现可靠消息投递。
- 通过 TTL 与死信交换机实现订单延迟关闭及库存回补。
- 使用幂等键、订单状态校验与事务控制处理重复下单、重复支付及重复消费。
- 支持消息失败重试与数据库定时补偿机制。

### 4.4 用户认证与权限管理

- Spring Security 统一认证与接口权限管理。
- JWT 实现令牌认证，BCrypt 实现密码哈希存储与校验。
- 支持 HTTP 与 WebSocket 会话认证、角色授权及业务数据归属校验。
- 通过全局异常处理与统一响应结构规范接口交互。

### 4.5 AI 并发处理与流式通信

- 基于 ThreadPoolExecutor 构建独立 AI 任务执行器，管理核心线程、最大线程、任务队列及拒绝策略。
- 通过 Semaphore 控制模型请求并发，结合 Redis 滑动窗口实现用户级流量管理。
- 解析模型 SSE 流式响应，通过 WebSocket 实时推送生成内容及工具执行状态。
- 支持任务取消、请求超时及连接生命周期管理。

## 5. 智能志愿推荐引擎

推荐引擎采用“条件过滤 → 多维评分 → 分档排序 → Top-K 推荐 → 志愿方案生成”的处理流程。

```mermaid
flowchart LR
    A[成绩与用户画像] --> B[省份 / 年份 / 选科过滤]
    B --> C[八维加权评分]
    C --> D[冲稳保分档]
    D --> E[Top-K 与同校配额]
    E --> F[个性化志愿方案]
```

### 多维评分

| 评分维度 | 综合推荐权重 |
| --- | --- |
| 专业偏好 | 30% |
| 地域偏好 | 15% |
| 院校层次 | 15% |
| 历史分差 | 15% |
| 职业兴趣 | 10% |
| 院校性质 | 5%  |
| 收藏行为 | 7%  |
| 查询足迹 | 3%  |

系统根据有效画像维度动态归一化权重，结合近 30 天查询行为的时间衰减机制，实现个性化排序。支持综合优先、专业优先、院校优先及地域优先等推荐策略。

以 2025 年历史录取记录为基础，根据考生分数与历史最低分的差值进行冲、稳、保分档，并结合档位配额、同校数量约束和稳定排序生成志愿方案。

## 6. AI Agent 与 RAG

### Agent 工作流程

```mermaid
flowchart TD
    A[用户自然语言请求] --> B[上下文与用户画像]
    B --> C[GLM Agent]
    C --> D{Tool Calling}
    D --> E[院校与录取查询]
    D --> F[智能志愿推荐]
    D --> G[志愿预览与方案诊断]
    D --> H[政策知识检索]
    D --> I[长期偏好管理]
    E --> J[工具结果]
    F --> J
    G --> J
    H --> J
    I --> J
    J --> C
    C --> K[流式回答与业务结果展示]
```

Agent 通过 Function Calling 将自然语言需求转换为结构化业务工具调用，复用 Java 服务层完成真实数据查询、推荐计算、志愿预览及政策检索。志愿方案通过预览与确认机制完成持久化。

### Memory 记忆机制

- **短期记忆：** Redis 保存最近 10 轮对话及当前任务上下文，支持连续追问和多轮志愿调整。
- **长期记忆：** MySQL 持久化历史会话、消息及用户确认的长期偏好。
- **业务画像：** 结合成绩档案、职业兴趣、收藏及查询足迹提供个性化服务。

### RAG 混合检索

```mermaid
flowchart LR
    A[用户问题] --> B[BM25 关键词检索]
    A --> C[BGE 语义向量检索]
    B --> D[RRF 融合排序]
    C --> D
    D --> E[省份 / 批次 / 类别匹配]
    E --> F[知识片段与来源]
    F --> G[GLM 生成回答]
```

知识库收录 2025 年高考政策、招生章程及相关公开资料。使用 BGE-small-zh-v1.5 生成 512 维语义向量，结合 BM25 关键词检索与 RRF 排名融合，并通过省份、批次及类别匹配提升政策检索相关性。

BGE 模型通过 ONNX Runtime 在 Java 进程内完成推理，支持官方来源引用及知识卡片展示，无需独立 Python 在线推理服务。

## 7. 数据规模

| 数据类型 | 数量  |
| --- | --- |
| 高考录取记录 | 32,320 条 |
| 2025 年录取记录 | 29,527 条 |
| 2026 年补充记录 | 2,793 条 |
| 院校  | 1,193 所 |
| 专业  | 1,275 个 |
| 院校专业关系 | 19,302 条 |
| 学校档案 | 481 份 |
| 数据库基表 / 视图 | 52 / 2 |
| RAG 知识文档 | 51 篇 |
| RAG 知识片段 | 701 个 |

## 8. 性能优化与测试

### 代表性优化结果

| 优化项目 | 优化前 | 优化后 | 收益  |
| --- | --- | --- | --- |
| 指定年份分页计数 P50 | 13.520 ms | 10.248 ms | 降低 24.2% |
| 购物车商品读取 P50 | 2.155 ms | 0.515 ms | 降低 76.1% |
| 购物车商品读取 SQL 次数 | 6   | 1   | 减少 83.3% |
| 评论分页检查行数 | 205 | 10  | 减少 95.1% |
| 院校地区筛选检查行数 | 1,193 | 174 | 减少 85.4% |

### Redis 缓存收益

| 并发数 | 吞吐量提升至 | P95 延迟下降 |
| --- | --- | --- |
| 10  | 6.49 倍 | 84.6% |
| 50  | 5.23 倍 | 87.6% |
| 100 | 4.37 倍 | 84.9% |

以上为本地真实 MySQL / Redis 环境的优化对比结果，Redis 使用 2 秒 × 2 次短时闭环测试。

### 推荐、检索与业务测试

| 测试项目 | 结果  |
| --- | --- |
| 智能志愿推荐 | 20 次预览 P95 为 23.1 ms |
| RAG 文档级离线检索（30 题） | Recall@3 93.3%，Recall@5 96.7%，MRR 0.925 |
| 并发库存扣减 | 20 并发竞争 5 件库存，5 单成功，无超卖 |
| RabbitMQ 集成测试 | 2/2 通过，覆盖 Confirm、TTL、死信及库存回补 |
| Java 自动化测试 | 132 项通过 |
| 前端自动化测试 | 9/9 通过 |

## 9. 工程目录

```text
College_Navigation/
├── src/
│   ├── main/
│   │   ├── java/com/lyh/collegenavigation/
│   │   │   ├── controller/       # 接口层
│   │   │   ├── service/          # 业务层
│   │   │   ├── mapper/           # 数据访问层
│   │   │   ├── entity/           # 数据实体
│   │   │   ├── dto/              # 数据传输对象
│   │   │   ├── common/           # 公共组件
│   │   │   ├── exception/        # 全局异常处理
│   │   │   ├── config/           # 系统配置
│   │   │   ├── security/         # 认证与授权
│   │   │   ├── cache/            # 缓存与限流
│   │   │   ├── mq/               # 消息队列
│   │   │   ├── recommendation/   # 推荐引擎
│   │   │   ├── agent/            # Tool / Memory / RAG
│   │   │   ├── ai/               # 模型客户端与任务执行器
│   │   │   └── websocket/        # 实时通信
│   │   └── resources/            # 配置、模型与前端资源
│   └── test/                     # 自动化测试
├── python/                       # 数据处理、知识库构建与模型导出
├── data/                         # 数据及模型资源
├── database/                     # 数据库初始化与迁移
├── scripts/                      # 启停与性能测试脚本
├── deploy/                       # 部署配置模板
├── pom.xml
└── README.md
```

## 10. 快速启动

### 环境准备

- JDK 8、Maven 3.6+、MySQL 8.0、Redis
- RabbitMQ（消息队列模块）
- GLM API Key 与 BGE ONNX 模型（AI 助手模块）

```bash
git clone https://github.com/Ccfly666/College_Navigation.git
cd College_Navigation
mvn clean package
```

使用 `database/init/schema.sql` 及 `database/migration/` 初始化数据库，按项目配置准备业务数据、知识库与模型资源。通过 `application-dev.yml`、`application-prod.yml` 及环境变量配置数据库、中间件和模型服务。

BGE 模型来源：[BAAI/bge-small-zh-v1.5](https://huggingface.co/BAAI/bge-small-zh-v1.5)。运行时使用与项目检索实现匹配的 ONNX 模型、Tokenizer、词表及 manifest，存放于 `data/models/bge-small-zh-v1.5/`。

### Windows

```powershell
New-Item -ItemType Directory -Force runtime | Out-Null
Copy-Item target/College_Navigation-0.0.1-SNAPSHOT.jar runtime/College_Navigation.jar
java -jar runtime/College_Navigation.jar --college.home="$PWD" --spring.profiles.active=dev
```

本地入口：`http://127.0.0.1:8080/CN_Web/HTML/Login.html`

### Linux

```bash
mkdir -p runtime
cp target/College_Navigation-0.0.1-SNAPSHOT.jar runtime/College_Navigation.jar
java -jar runtime/College_Navigation.jar --college.home="$PWD" --spring.profiles.active=prod
```

项目支持 JAR + systemd 服务化部署，并提供 Docker Compose 配置模板。当前云端实例采用 JAR + systemd、MySQL、Redis 及数据库订单补偿机制，应用端口为 8070。

## 11. 项目地址

GitHub：[Ccfly666/College_Navigation](https://github.com/Ccfly666/College_Navigation)
