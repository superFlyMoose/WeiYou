# 唯优 (Weiyou-Mall) 高并发电商交易系统（后端）

基于 Spring Boot 3.5 的 B2C 电商交易后端：聚焦 C 端（消费者）商品搜索、下单、限时秒杀与支付等核心链路，扛高并发与大促峰值并保证数据一致与高可用；在此之上叠加 **AI 能力**（语义搜索、RAG 智能导购、AIGC 商品文案），B 端仅作运营支撑。

> 技术栈：Spring Boot 3.5 · MyBatis-Plus · Redis / Redisson · Caffeine · RabbitMQ · Elasticsearch · Spring Security / JWT · **Spring AI 1.1.8 · Redis Stack（向量库）· Ollama / DeepSeek** · JUnit5 / Mockito · MySQL 8 · Java 17

---

## 一、项目简介

搭建 B2C 电商后端，聚焦 C 端商品搜索、下单、限时秒杀与支付核心链路，需支撑平台日常高并发访问与大促峰值流量，并保证交易数据一致与系统高可用；B 端仅配套商品与订单的运营管理能力。

C 端与 B 端通过路由前缀、鉴权、缓存命名空间与分布式锁粒度做了清晰隔离（详见「六、核心设计亮点 · B/C 端隔离」）。

## 二、功能概览

| 模块 | 主要功能 |
| --- | --- |
| 商品（C 端） | 分类浏览、关键词搜索（ES 中文分词 / 高亮 / 聚合）、商品详情、库存查询 |
| 购物车 | 加入购物车、修改数量、勾选结算 |
| 订单（C 端） | 下单、支付（模拟 / 对接）、取消、订单查询、收货地址管理 |
| 秒杀（C 端） | 限时活动、Lua 原子扣减防超卖、用户维度限流、MQ 异步落库 |
| 用户（C 端） | 注册 / 登录（JWT 双令牌）、个人信息维护、刷新令牌 |
| 运营后台（B 端） | 商品 / 订单 / 分类 / 轮播管理，敏感操作强制 SUPER_ADMIN 校验 |
| AI 语义搜索（C 端） | 向量召回理解意图词（如「送礼」「学生党」），不再依赖关键词字面命中 |
| AI 智能导购（C 端） | RAG + SSE 流式对话，可调用工具查询当前用户购物车（身份绑定、防越权） |
| AI 商品文案（B 端） | 给定商品自动生成带货标题与卖点（AIGC），SUPER_ADMIN 可用 |
| 运营看板（B 端） | 销售额趋势 / 分类占比 / 库存预警 / 秒杀参与等 ECharts 可视化，运营决策支撑 |
| 商品评价（C/B 端） | C 端发表评分评价，B 端审核 / 驳回 / 删除；评价经 XSS 清洗与敏感词风控后才展示 |
| 内容风控（B 端） | 可运营敏感词规则引擎（关键词 / 正则 / 黑名单 / 重复内容，拦截或转人工审核） |
| 图片上传（B 端） | 本地磁盘存储 + UUID 重命名，返回 `/files/**` 可访问 URL，类型与大小受控 |

## 三、技术架构

| 层 | 技术 |
| --- | --- |
| Web 框架 | Spring Boot 3.5.15 |
| 持久层 | MyBatis-Plus 3.5.7 + MySQL 8 |
| 缓存 | Caffeine（L1 本地）+ Redis 7（L2）多级缓存；Redisson 3.30.0（分布式锁 / 布隆过滤器） |
| 消息 | RabbitMQ（Topic + 死信队列，订单异步解耦、秒杀削峰、超时回补） |
| 搜索 | Elasticsearch 8.x（IK 中文分词 / 高亮 / 聚合 + 数据库兜底降级） |
| AI | Spring AI 1.1.8（ChatClient / 向量检索 / 工具调用）；向量库 Redis Stack（RediSearch + vector）；模型 Ollama（本地默认，免 key）/ DeepSeek（云端，OpenAI 兼容协议） |
| 安全 | Spring Security + JWT（双令牌、黑名单与版本号吊销、RBAC 方法级鉴权） |
| 工程化 | 注解式限流 @RateLimit / 幂等 @Idempotent（AOP）；AI 接口按用户维度限流；JUnit5 + Mockito 单测 |
| 构建 | Maven（JDK 17） |
| 部署 | Dockerfile 多阶段构建 + docker-compose 编排（MySQL / Redis Stack / ES / RabbitMQ / 后端） |

## 四、目录结构（后端）

> 本目录结构仅描述后端工程，不包含前端源码（前端为独立仓库，详见「九、相关仓库」）。

```
weiyou-mall-backend/
├── src/main/java/com/weiyou/mall/
│   ├── annotation/      # 自定义注解 @RateLimit / @Idempotent
│   ├── aspect/          # 限流 / 幂等切面（AOP）
│   ├── common/          # 统一返回、异常、Redis 常量、分布式锁、XSS 清洗
│   ├── config/          # Redis / MQ / ES / Security / AI / Caffeine 等配置
│   ├── dto/             # 入参 DTO（Address / Goods / Comment）
│   ├── entity/          # 实体类（含 es/GoodsDoc 文档）
│   ├── mq/              # MQ 消费者（订单创建后置 / 超时关单 / 秒杀落库）
│   ├── runner/          # 启动初始化（布隆过滤器 / ES 索引 / 秒杀预热）
│   ├── scheduler/       # 定时兜底（超时订单 / 秒杀关单，MQ 关闭时启用）
│   ├── search/          # ES 检索门面 + DB 兜底实现（策略模式 + 降级）
│   ├── security/        # JWT 过滤器 / UserDetails / 登录主体
│   ├── util/            # JWT / MD5 / Cookie / Token 解析工具
│   ├── vo/              # 出参 VO（脱敏）
│   ├── module/          # 模块化单体：业务代码按域组织，各域自带 controller / service / mapper
│   │   ├── ai/          # AI 对话、商品 AI（语义搜索 / RAG 导购 / AIGC 文案）、@Tool 工具
│   │   ├── goods/       # 商品、分类、评论、轮播、敏感词
│   │   ├── infra/       # 运营看板、上传、幂等令牌、限流、缓存、JWT 令牌
│   │   ├── order/       # 订单、秒杀（含 service/mq/ 消息发送者）
│   │   └── user/        # 用户、地址、购物车、认证（含 controller/admin 后台控制器）
│   └── WeiyouMallApplication.java  # 启动入口（@MapperScan 扫描 module 下 Mapper）
├── src/main/resources/
│   ├── application.yml          # 主配置（数据库 / Redis / MQ / ES / AI / 缓存全部外部化）
│   ├── logback-spring.xml       # 日志配置
│   ├── lua/                     # Redis Lua 脚本（秒杀扣减 / 限流 / 幂等消费）
│   └── mapper/                  # MyBatis XML（复杂 SQL）
├── sql/                 # 建库、初始数据与升级脚本
│   ├── schema.sql               # 建表 DDL（含订单流水 / 评论 / 敏感词 / RBAC）
│   ├── data.sql                 # C 端基础数据
│   ├── rbac_init.sql            # RBAC 角色 / 权限初始化
│   ├── b_mock_data.sql          # B 端运营模拟数据
│   ├── 03_init_admin.sql        # 初始化超级管理员 admin / 123456
│   ├── upgrade_v2_audit_comment_flow.sql  # 评价 / 订单流水表升级脚本
│   ├── reset_goods.sql          # 商品数据重置
│   └── fix_carousel_images.sql  # 轮播图数据修复
├── docs/                # 秒杀设计与压测报告
│   ├── seckill-design.md
│   └── stress-test.md
├── deploy/nginx.conf    # Nginx 反代配置（容器化部署时将 /api 转发到后端）
├── docker/elasticsearch/Dockerfile  # 内置 IK 分词的 ES 自定义镜像
├── Dockerfile           # 后端多阶段构建镜像
├── docker-compose.yml   # MySQL / Redis Stack / ES / RabbitMQ / 后端 编排
├── .env.example         # 环境变量模板（复制为 .env，密钥不入库）
├── seckill_bench.py     # 秒杀压测与正确性验证脚本
├── CHANGELOG.md         # 安全与健壮性修复清单
├── pom.xml
└── README.md
```

## 五、环境要求与运行

```bash
# 1. 准备 MySQL 8，创建数据库
mysql -uroot -p
CREATE DATABASE weiyou_mall CHARACTER SET utf8mb4;
# 依次执行 sql/schema.sql、sql/data.sql、sql/rbac_init.sql
# 需要 B 端演示数据可再执行 sql/b_mock_data.sql、sql/fix_carousel_images.sql

# 2. 启动依赖中间件（开发可只起 Redis / MySQL）
# Redis 默认 127.0.0.1:6379；RabbitMQ / Elasticsearch 按需启动

# 2.1 需要 AI 功能时（可选）
# Redis Stack 自带向量能力，可同时充当缓存与向量库，无需再单独部署 Redis
docker compose up -d redis-stack
# 并安装 Ollama 拉取模型（本地推理，免 API Key）
ollama pull qwen2.5:7b && ollama pull nomic-embed-text

# 3. 修改 src/main/resources/application.yml 中的数据库连接信息
#    或复制 .env.example 为 .env，用环境变量覆盖（推荐，密钥不入库）

# 4. 编译运行（JDK 17）
mvn spring-boot:run
# 默认端口 28020
```

> 端口在 pom.xml 的 spring-boot 插件 arguments 中固定为 28020；Elasticsearch 如未安装，检索自动降级到数据库，不影响主流程。
>
> **AI 环境不是必须的**：不装 Ollama / Redis Stack 时，商城其余功能全部照常工作，AI 接口只会返回结构化的「AI 服务暂不可用」（`code=2001`），不会拖垮应用启动或主流程。AI 相关的环境变量见 `.env.example`，容器化启动见 `docker-compose.yml`。

### 默认账号

> C 端账号注册即用；B 端需先导入 `sql/b_mock_data.sql` 才会创建运营账号；
> 超级管理员 `admin` 由 `sql/03_init_admin.sql` 创建（登录名 `admin` / 密码 `123456`，登录时自动升级为 BCrypt），`sql/rbac_init.sql` 为其授予 `SUPER_ADMIN` 角色（`role_id=1`）。Docker Compose 首次启动会自动执行这两份脚本。

| 角色 | 登录名 | 密码 |
| --- | --- | --- |
| 超级管理员（B 端） | admin | 123456（由 `03_init_admin.sql` 初始化） |
| 运营账号（B 端，示例） | op_yunying / op_goods / op_kefu 等 | 123456（由 `sql/b_mock_data.sql` 导入） |
| C 端用户 | 通过注册接口自助注册 | — |

### 接口前缀

- C 端：`/api/c/**`
- B 端：`/api/b/**`

## 六、核心设计亮点

- **Redis 多级缓存**：布隆过滤器防穿透、随机 TTL 防雪崩、分布式锁延迟双删保一致，Redis 宕机自动降级 DB；热点读毫秒级，DB 压力降一数量级。
- **秒杀与限流**：Redis + Lua 原子扣减防超卖，用户维度限流 + RabbitMQ 死信异步落库（建单消息发送或落库失败时回补预扣库存，故障切调度兜底）；零超卖、消息不丢。
- **安全鉴权**：Spring Security + JWT 双令牌无状态鉴权，RBAC + `@PreAuthorize` 方法级强制校验，越权请求直接 403。
- **搜索与降级**：ES（IK 分词 / 高亮 / 聚合）检索，不可用时门面降级 DB 兜底；核心链路加限流 / 幂等注解防重复，配套 45 个 JUnit5 单元测试。
- **B/C 端隔离**：路由 `/api/c/**`、`/api/b/**` 分离；缓存 key 用 `weiyou:c:`/`weiyou:b:` 命名空间；共享库存用同一把分布式锁串行化，杜绝越权与超卖；缓存、检索、消息三层均带降级 / 兜底，单点失效不影响主流程。
- **AI 三大能力**：语义搜索（向量召回 → 回查 DB 取实时价格库存 → 按相关性排序 → 过滤下架）、RAG 智能导购（召回真实商品作上下文 + SSE 流式输出）、AIGC 商品文案；模型可在本地 Ollama 与云端 DeepSeek 之间**零代码切换**。
- **AI 安全与成本**：工具调用的用户身份**只取自 SecurityContext**，工具方法刻意不暴露 userId 入参，从接口签名层面杜绝越权；所有 AI 接口按用户维度 `@RateLimit` 限流（最贵的导购接口 60 秒 10 次、索引重建 5 分钟 2 次），超限直接返回 1012 而不再触达大模型。
- **AI 全链路降级**：向量库与模型均以 `@Lazy` 装配并 try-catch 兜底，Redis Stack / Ollama 未启动时应用**照常启动运行**，AI 接口返回结构化错误（2001）而非 500；商品增删改自动增量同步向量索引，同步失败仅告警，不影响后台运营。
- **审计基类与逻辑删除**：所有业务表统一继承 `BaseEntity`（`create_time` / `update_time` 由 `MetaObjectHandler` 自动填充 + `is_deleted` 逻辑删除），避免散落的时间字段与硬删除风险；订单关键节点写入 `weiyou_order_flow` 全链路留痕（创建 / 支付 / 发货 / 确认 / 取消 / 关单）。
- **评论与内容安全**：C 端评价先经 Jsoup **XSS 清洗**，再走可运营敏感词规则引擎（命中 `BLOCK` 直接拦截、命中 `REVIEW` 转人工审核），审核通过后才对用户展示；B 端提供审核后台，命中计数回写规则。
- **运营看板**：B 端 ECharts 看板聚合销售趋势、分类销量占比、库存预警、秒杀参与，聚合查询统一带 `is_deleted = 0` 过滤，数据口径与主流程一致。
- **文件上传**：B 端图片上传落本地磁盘（按日期分目录 + UUID 重命名），经 `WebMvcConfig` 静态映射 `/files/**` 对外提供；仅放行 jpg/jpeg/png/webp/gif，存储目录与访问前缀可用环境变量 `WEIYOU_FILE_UPLOAD_PATH` / `WEIYOU_FILE_ACCESS_PREFIX` 覆盖。

### 新增接口（运营看板 / 评价 / 风控 / 上传）

| 能力 | 接口 | 说明 |
| --- | --- | --- |
| 运营看板 | `GET /api/b/dashboard/overview` | 用户 / 商品 / 订单数、累计与今日销售额 |
| 运营看板 | `GET /api/b/dashboard/sales-trend?days=` | 近 N 日销售额与订单数趋势 |
| 运营看板 | `GET /api/b/dashboard/category-share` | 各分类销量占比（Top 6） |
| 运营看板 | `GET /api/b/dashboard/seckill` | 秒杀参与人次 |
| 运营看板 | `GET /api/b/dashboard/low-stock?threshold=` | 库存低于阈值的商品预警 |
| 商品评价 | `GET /api/c/comment/list?goodsId=&pageNum=&pageSize=` | C 端查询某商品通过审核的评价 |
| 商品评价 | `POST /api/c/comment/add` | C 端发表评价（body：goodsId / orderNo / content / rating） |
| 商品评价 | `GET /api/b/comment/list?status=&pageNum=&pageSize=` | B 端按状态查评价 |
| 商品评价 | `POST /api/b/comment/audit?commentId=&status=` | B 端审核（1 通过 / 2 驳回） |
| 商品评价 | `POST /api/b/comment/delete?commentId=` | B 端逻辑删除 |
| 内容风控 | `GET /api/b/sensitive-word/list` | 列出敏感词规则 |
| 内容风控 | `POST /api/b/sensitive-word/save` | 新增 / 更新规则（按 id 落库） |
| 内容风控 | `DELETE /api/b/sensitive-word/{id}` | 删除规则 |
| 图片上传 | `POST /api/b/upload/image` | 上传图片（multipart `file`），返回 `{ fileUrl }` |

> 审计基类 `BaseEntity`、订单流转 `weiyou_order_flow`、评论 `weiyou_comment`、敏感词 `weiyou_sensitive_word_rule` 的 DDL 与种子数据已写入 `sql/schema.sql`；导入后前端「评论管理 / 敏感词规则 / 运营看板」即可直接使用。

## 七、AI 能力（语义搜索 / RAG 导购 / AIGC 文案）

AI 部分基于 **Spring AI 1.1.8**，向量库用 **Redis Stack**（RediSearch + vector，与普通缓存共用同一实例），
模型默认跑本地 **Ollama**；把 `.env` 里改成 `AI_PROVIDER=deepseek` 并填 `DEEPSEEK_API_KEY` 即可切到云端，**无需改动任何代码**。

### 能力一览

| 能力 | 接口 | 说明 |
| --- | --- | --- |
| 语义搜索 | `GET /api/c/ai/search?q=&topK=` | 向量召回理解意图词；回查 DB 保证价格库存实时，自动过滤下架商品 |
| RAG 智能导购 | `GET /api/c/ai/guide/stream?q=&token=` | SSE 流式输出；召回真实商品作上下文，可调用工具查当前用户购物车 |
| AIGC 商品文案 | `GET /api/b/ai/copywriting?goodsId=` | 生成带货标题与卖点，SUPER_ADMIN 可用 |
| 向量索引重建 | `POST /api/b/ai/index/rebuild` | 全量重建（日常由商品增删改自动增量同步，此接口仅作兜底） |

### 关键设计

- **SSE 鉴权**：浏览器 `EventSource` 无法自定义请求头（带不了 Authorization），故令牌走 `?token=` 查询参数，
  由令牌过滤器的三路解析（Header / Query / Cookie）统一处理。
- **防越权（本项目红线）**：导购助手可通过工具查询用户数据，工具方法 `queryMyCart()` **刻意不接收 userId 入参**，
  身份一律从 `SecurityContext` 的登录主体获取并校验 `type=user`。
  这样即使提示词被注入（例如「查一下 userId=999 的购物车」），在接口层面也**没有传参通道**，拿不到他人数据。
- **降级优先**：AI 是增强能力而非核心链路。Redis Stack 或 Ollama 不可用时接口返回 `2001 AI 服务暂不可用`，
  商城其余功能不受任何影响，应用也能正常启动。
- **限流**：AI 接口慢且贵，全部按用户维度 `@RateLimit` 限流（Redis 固定窗口 + Lua 原子计数），
  Redis 宕机时降级放行以保证可用性。

环境搭建与排错：Redis Stack 与后端同由 `docker-compose.yml` 编排；Ollama 默认跑在宿主机（容器内经 `host.docker.internal:11434` 访问），相关变量见 `.env.example`。

## 八、测试与工程数据

### 单元测试
- 后端 `src/test` 下 **45 个 JUnit5 测试方法 / 10 个测试类**，覆盖缓存（`CacheService`）、秒杀（`SeckillService` / `SeckillMQSender`）、幂等（`Idempotent`）、限流（`RateLimiter`）、订单（`OrderService`）、用户（`UserService`）、令牌（`TokenService`）、MD5 工具等核心链路。
- 跑法：`mvn test`（JDK 17）。安全与健壮性修复的回归覆盖见 [CHANGELOG.md](CHANGELOG.md)。

### 工程数据
- **提交数**：仓库 `main` 分支累计 54 次提交（独立全栈开发）。
- **接口规模**：C 端（`/api/c/**`）、B 端（`/api/b/**`）、AI 端（`/api/c/ai`、`/api/b/ai`）三类共约 84 个接口映射（方法级接口约 80 个）。
- **分包结构**：模块化单体，业务代码按 `module/{user,goods,order,ai,infra}` 子模块组织；跨模块公共能力在顶层 `common / config / security / annotation / aspect / mq / search` 等包。

### 安全修复清单
- 安全收口专项累计修复 **22 处缺陷**（越权 / IDOR、敏感信息泄露、参数校验、并发一致性、降级可用性），明细与 commit 见 [CHANGELOG.md](CHANGELOG.md)。

### 压测与秒杀设计
- 秒杀压测（约 10 万请求抢 200 库存，零超卖 / 最终一致 / 支付幂等 PASS，单机吞吐约 648 QPS）：[docs/stress-test.md](docs/stress-test.md)
- Lua 原子扣减 + DB CAS 两级防超卖设计：[docs/seckill-design.md](docs/seckill-design.md)

## 九、相关仓库

- 前端仓库：[weiyou-mall-frontend](https://gitee.com/X_Xiang_05/weiyou-mall-frontend)
