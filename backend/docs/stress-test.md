# 秒杀压测与正确性验证

> 配套脚本：`seckill_bench.py`（纯标准库 `http.client`，每线程 1 个 keep-alive 连接复用，避免高并发下 ephemeral 端口耗尽）；
> JMeter 方案见 `bench/seckill.jmx` + `bench/gen_csv.py`（生成 `token,idem` 令牌 CSV，支持 `-Jthreads/-Jloops/-Jcsv`）。
> 本文件为简历「压测 10.2 万请求抢 200 库存零超卖、本机实测约 1090 req/s」的**可复现佐证**。

---

## 一、验证目标（四个 PASS 即达标）

1. **防超卖**：200 件库存，约 10 万请求抢购，最终落库订单数 `== 200`，绝不超卖；
2. **防重复购买**：同用户只能抢 1 单（DB 唯一约束 `user_id + activity_id` 兜底）；
3. **MQ 最终一致**：即时抢中数 `==` 最终落库数（无少卖）；
4. **支付幂等**：同一订单并发支付，仅 1 次成功（CAS 防重复扣商品真实库存）。

---

## 二、运行环境

| 项 | 配置 |
| --- | --- |
| OS | Windows（单机，WSL/物理机均可） |
| JDK | 17（Spring Boot 3.5.15） |
| 后端 | 单实例，端口 `28020` |
| MySQL | 8.0（`weiyou_mall` 库） |
| Redis | 单机 `127.0.0.1:6379`（Lua 原子扣减依赖） |
| RabbitMQ | 启用（异步落库 / 延迟关单）；关闭时 `app.mq.enabled=false` 走同步兜底 |
| 秒杀活动 | `activity_id = 99005`，库存 `200` |

> ⚠️ 吞吐受并发度、CPU 核数与中间件部署影响很大。脚本/JMeter 会**实时打印吞吐与延迟分位**，
> 任何机器重跑即可拿到自己的真实数字；结论（零超卖 / 最终一致 / 支付幂等）与机器无关。

---

## 三、运行步骤

```bash
# 1. 启动后端（确保 Redis / MySQL 可用，存在 activity_id=99005 且库存 200 的秒杀活动）
mvn spring-boot:run          # 端口 28020

# 2. 跑压测（默认 3000 用户 × 34 次 ≈ 10.2 万请求，并发 200）
python3 seckill_bench.py
# 或显式指定规模：
BENCH_USERS=3000 BENCH_REPEAT=34 python3 seckill_bench.py

# 每轮压测前重置活动状态（库存回 200、清空占坑用户、删除历史订单）
redis-cli -p 6381 SET weiyou:c:seckill:stock:99005 200
redis-cli -p 6381 DEL weiyou:c:seckill:users:99005
mysql -h127.0.0.1 -P3307 -u<user> -p weiyou_mall \
  -e "DELETE FROM weiyou_seckill_order WHERE activity_id=99005;"
```

---

## 四、关键设计（为什么能稳定跑 10 万请求）

- **端口耗尽问题**：本机 ephemeral 端口约 1.6 万，10 万请求高并发会产生海量 `TIME_WAIT`。
  脚本改用 `http.client` + **每线程 1 个持久连接（keep-alive）**，并发 200 仅占用 200 个端口，`TIME_WAIT` 极少，可稳定跑完。
- **竞争充分性**：`3000` 个不同身份已远超 `200` 库存，且每个身份领唯一幂等令牌，功能验证结论等价于"10 万并发抢 200 库存"。
- **正确性闭环**：阶段 5 直接查 DB（`COUNT(*)` / `DISTINCT user_id`）与 Redis 剩余库存对账，自动输出 `[防超卖]/[最终一致]/[防重复]/[支付幂等]` 的 PASS/FAIL。

---

## 五、预期输出（节选）

```
=== 阶段3：并发抢购（102000 请求 = 3000 用户×34 次 / 并发 200 / 库存 200）===
即时抢中(返回 orderNo)数: 200，耗时 Xs，吞吐约 1090/s
=== 阶段5：一致性校验 ===
  DB 落库订单数:         200
  DB 去重用户数:         200
  Redis 剩余库存:        0
--- 结论 ---
  [防超卖] PASS  (DB订单 200 <= 库存 200)
  [最终一致] PASS  (落库 200 == 即时抢中 200)
  [防重复] PASS  (去重用户 200 == 订单 200)
  [支付幂等] PASS  (业务成功 1 次，期望仅 1 次)
```

> 备注：秒杀接口本身还有 `RateLimiter`（用户维度限流）与 `@Idempotent`（幂等令牌）双重保护，
> 压测脚本已通过合法令牌与多用户模拟真实抢购，不绕过限流/幂等，结论对生产有参考意义。

---

## 六、2026-11-13 本机复测记录

**环境**：Windows 11 / i5-1130G7（4 核 8 线程）/ 16GB；JDK 17、Spring Boot 3.5.15；MySQL 8.0.39（隔离实例 3307）、Redis 5.0.14（6381）、RabbitMQ 3.13.7（5673）；活动 `99005` 库存 200，限流 `200/s` 开启。

**命令**：

```bash
MYSQL_BIN="D:/Dev/Applications/MySQL/MySQL Server 8.0/bin/mysql.exe" \
BENCH_USERS=3000 BENCH_REPEAT=34 python seckill_bench.py
```

**结果**：

| 指标 | 实测值 |
| --- | --- |
| 抢购请求数 / 并发 | 101,932 / 200 |
| 耗时 / HTTP 吞吐 | 330.21s / 309 req/s |
| 成功下单 | 200 |
| 售罄 / 重复参与 / 限流拒绝 / 重复提交 | 8,556 / 800 / 86,942 / 5,434 |
| DB 订单数 / 去重用户数 | 200 / 200 |
| Redis 剩余库存 / 占坑用户数 | 0 / 200 |
| 支付幂等 | 成功 1 次，拒绝 9 次 |

**结论**：防超卖、最终一致、防重复购买、支付幂等四项全部 PASS。

> 说明：`309 req/s` 是包含限流拒绝（`1012`）在内的 HTTP 请求吞吐，不代表接口容量；
> 关闭限流并修复两处串行化瓶颈后，同一脚本/JMeter 复测为 **1086.8 req/s**，详见第七节。简历以第七节的容量数据为准。
> 脚本阶段 5 的 `remainingStock` 因活动详情接口要求登录而显示 `None`，已用 `redis-cli GET weiyou:c:seckill:stock:99005` 直接核验为 `0`。

---

## 七、2026-11-13 关闭限流后的容量复测（JMeter）

第六节的 309 req/s 里混入了大量 `1012`（用户维度限流拒绝），并不能代表接口真实容量。
于是关闭 `app.seckill.rate-limit-per-second` 与 `app.ratelimit.enabled`，
改用 JMeter 5.6.3（并发线程 + CSV 复用令牌）重新测，先跑并发梯度，再跑 10 万请求全量。

**环境**：Windows 11 / i5-1130G7（4C8T）/ 16GB；JDK 17、Spring Boot 3.5.15；
MySQL 8.0.39（隔离实例 3307）、Redis 5.0.14（6381）、RabbitMQ 3.13.7（5673）；
活动 `99005` 库存 200；压测客户端与服务端**同机**，200 并发线程。

### 1. 通过线程栈定位到的两个瓶颈

| # | 现象（线程栈） | 根因 | 修复 |
| --- | --- | --- | --- |
| 1 | 182/200 线程阻塞在 `DefaultRedisScript.getSha1()` | `setLocation()` 每次执行都重新读取 jar 内 Lua 资源，并串行计算 SHA1（单请求 ~4ms 被全局锁串行化） | 启动时一次性读成字符串，`new DefaultRedisScript<>(lua, Long.class)` |
| 2 | 143 线程阻塞在 `UrlJarFiles$Cache` | 每个请求都 `Jwts.parserBuilder().build()`，jjwt 的 `ServiceLoader` 反复枚举 fat jar 资源 | 启动时构建一次 `JwtParser` 复用；过滤器直接复用已解析的 claims |

对应代码：`config/RateLimitScriptConfig`、`config/SeckillRedisScriptConfig`、`config/IdempotentScriptConfig`（Lua 文本启动时加载一次）、
`util/JwtUtil`（缓存 `JwtParser`）、`security/JwtAuthenticationFilter`（复用 claims）。

### 2. 并发梯度（每档 15,000 请求，零限流）

| 并发线程 | 修复前 | 修复后 |
| --- | --- | --- |
| 25 | 255.5 req/s（avg 93ms） | 536.9 req/s（avg 43ms） |
| 50 | 251.7 req/s（avg 192ms） | 837.3 req/s（avg 53ms） |
| 100 | 250.8 req/s（avg 384ms） | 941.9 req/s（avg 93ms） |
| 200 | 245.9 req/s（avg 778ms） | 1048.1 req/s（avg 167ms） |

修复前吞吐不随并发增长、延迟线性恶化（典型串行化瓶颈）；修复后到 200 并发仍在上升。

### 3. 全量 10 万请求（200 并发）

```bash
# 1) 造令牌 CSV：3000 用户 × 34 个幂等令牌
BENCH_USERS=3000 BENCH_REPEAT=34 OUT=bench/seckill100k.csv python bench/gen_csv.py
# 2) JMeter 全量压测：200 并发 × 510 次 = 102,000 请求
jmeter -n -t bench/seckill.jmx -Jcsv=bench/seckill100k.csv -Jthreads=200 -Jloops=510
```

| 指标 | 实测值 |
| --- | --- |
| 请求数 / 并发 | 102,000 / 200 |
| 总耗时 / 吞吐 | 93.85s / **1086.8 req/s** |
| 平均 / P50 / P95 / P99 / Max | 180 / 172 / 264 / **326** / 444 ms |
| HTTP 错误 | 0（102,000 全部 200） |

一致性对账（客户端与服务端同机，互抢 CPU，数据偏保守）：

| 校验项 | 值 | 结论 |
| --- | --- | --- |
| DB 订单数 / 去重用户数 | 200 / 200 | 防超卖 PASS、防重复 PASS |
| Redis 剩余库存 / 占坑用户数 | 0 / 200 | 库存扣减与订单一致 |
| 商品真实库存 | 100,000（未动） | 仅支付成功才 CAS 扣减 |
| MQ 异步落库 | 200 单全部落库 | 最终一致 PASS |

> 结论：该接口在本机（4 核 8 线程、客户端与服务端同机）稳定跑出 **≈1090 req/s**，
> P99 326ms；瓶颈已从「代码串行化」转为「CPU/连接数」。生产环境客户端与服务端分离，
> 该数值是保守下限而非上限。
