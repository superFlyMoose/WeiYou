# Redis 宕机降级演练报告

| 项目 | 内容 |
| --- | --- |
| 演练日期 | 2026-11-13 |
| 演练对象 | 秒杀链路 Redis → MySQL 降级设计 |
| 演练方式 | 隔离环境停掉 Redis 进程，观察请求结果、DB 库存与订单 |
| 环境 | Windows 11 / i5-1130G7（4C8T）/ 16GB；JDK 17、Spring Boot 3.5.15；MySQL 8.0.39（3307）、Redis 5.0.14（6381）、RabbitMQ 3.13.7（5673） |
| 数据 | 活动 99005 库存 50、99006 库存 5；商品 1 真实库存 100 |

---

## 一、结论摘要

| 场景 | 修复前 | 修复后 |
| --- | --- | --- |
| Redis 停机后的已登录请求 | **HTTP 500**，5 秒后超时，降级代码根本没执行 | 正常进入 DB 降级，返回业务结果 |
| 60 人抢 50 件库存 | — | 成功 50、售罄 10，DB **50 单 / 50 个不同用户**，库存 0 |
| 同一用户并发抢 5 次 | — | 成功 1、拒绝 4，DB **1 单**，库存 5→4 |
| Redis 恢复后重建缓存 | — | 预热取 DB 剩余库存（0 / 4 / 2），与订单数一致，未超卖 |

**结论**：原设计里"Redis 不可用降级到 DB"的代码是存在的，但**故障时请求在鉴权层就被 Redis 异常打断**，降级路径不可达；同时 DB 缺少 `(user_id, activity_id)` 唯一约束、Redis 路径未同步 DB 库存，Redis 重启预热会按旧库存重新开卖。本次演练修复了这三处，修复后停机场景功能可用、零超卖、零重复。

---

## 二、被测降级设计

秒杀主链路与故障点：

```
JWT 鉴权（TokenService 黑名单 / 令牌版本，依赖 Redis）   ← 问题点 1
→ @RateLimit 每用户 5 次/60s（Redis，异常时放行）
→ @Idempotent 幂等令牌（Redis，异常时放行）
→ 活动级限流（Redis，异常时放行）
→ Lua 原子扣库存 + 用户占坑（Redis）                      ← 异常进入降级
→ doSeckillByDb：分布式锁（Redis，拿不到则跳过）
                 + 查重 + 原子 UPDATE 扣库存 + 写订单      ← 问题点 2：缺唯一索引
→ MQ 异步建单 / DB 降级时同步建单
→ 预热：Redis 重启后按活动 stock_count 重建库存 key       ← 问题点 3：口径不一致
```

设计意图是：Redis 只做"高并发闸门"，MySQL 是最终事实来源；Redis 挂了就用条件更新兜住并发。

---

## 三、演练时间线

| 时间 | 操作 | 结果 |
| --- | --- | --- |
| 21:59 | 旧版本启动，预热 99005 库存 50 | 正常 |
| 22:00 | 正常抢购 1 单（Redis 在线） | 成功，Redis 库存 50→49 |
| 22:00 | **停 Redis**，同一令牌再发 1 次 | **HTTP 500**，`TokenService.isBlacklisted` 超时 |
| 22:02 | 应用修复并重新打包 | — |
| 22:03 | 重置数据：99005=50、99006=5、99007=2，启动预热 | Redis 库存 50 / 5 / 2 |
| 22:03 | 准备 60 个用户令牌、同一用户 5 个令牌（Redis 在线时领取） | 65 组 token+idem |
| 22:03 | **停 Redis** | — |
| 22:04 | 60 个用户并发抢 99005 | 50 成功、10 售罄，耗时 95s |
| 22:05 | 同一用户 5 并发抢 99006 | 1 成功、4 提示已参与，耗时 50s |
| 22:06 | 重启 Redis + 重启应用触发预热 | 99005=0、99006=4、99007=2 |
| 22:06 | Redis 在线后再抢 99006 | 成功，Redis 与 DB 均变为 3 |

---

## 四、修复前：降级路径不可达

停掉 Redis 后请求返回：

```json
{"timestamp":"2026-11-13T14:00:53.993+00:00","status":500,"error":"Internal Server Error","path":"/api/c/seckill/99005"}
```

服务端堆栈：

```
io.lettuce.core.RedisCommandTimeoutException: Command timed out after 5 second(s)
  at ...DefaultStringRedisConnection.exists(...)
  at RedisTemplate.hasKey(...)
  at TokenService.isBlacklisted(TokenService.java:108)
  at JwtAuthenticationFilter.doFilterInternal(JwtAuthenticationFilter.java:68)
```

原因：`JwtAuthenticationFilter` 的黑名单校验和令牌版本校验直接依赖 Redis，异常没有被捕获，请求在进入 Controller 之前就以 500 结束。限流、幂等两个切面都做了"Redis 异常放行"，鉴权层漏了。

**影响**：Redis 一旦不可用，不只是秒杀，所有需要登录的接口都会 500——降级设计等于不存在。

---

## 五、暴露的问题与修复

| # | 问题 | 修复 |
| --- | --- | --- |
| 1 | 鉴权层 Redis 异常导致全站 500，降级路径不可达 | `JwtAuthenticationFilter` 对黑名单、令牌版本校验做 fail-open：捕获 Redis 异常后记 WARN 放行；JWT 验签仍然生效 |
| 2 | DB 没有 `(user_id, activity_id)` 唯一索引，降级路径"先查再插"在并发下可重复下单；分布式锁本身也依赖 Redis，故障时等于没有锁 | 新增唯一索引 `uk_user_activity`；`createSeckillOrderLocal` 返回是否新建，降级路径遇到唯一冲突回补库存并提示"已参与" |
| 3 | Redis 路径不更新 DB `stock_count`，Redis 重启预热会按旧值重新开卖（50 库存 + 已有 1 单 → 能卖 51 件） | 把 `weiyou_seckill_activity.stock_count` 统一为**剩余库存**：MQ 建单成功后同步扣减，关单时同步回补；预热直接读它 |
| 4 | 排延迟关单失败会走 catch 分支回补库存，但订单实际已创建，造成库存虚增 | 将 `scheduleClose` 单独 try/catch，失败只记日志，交给定时任务兜底 |

改动文件：

- `security/JwtAuthenticationFilter.java`
- `module/order/service/SeckillService.java`
- `mq/SeckillOrderConsumer.java`
- `module/order/mapper/SeckillActivityMapper.java` + `resources/mapper/SeckillActivityMapper.xml`
- `sql/schema.sql` + 新增迁移脚本 `sql/upgrade_v3_seckill_unique.sql`

---

## 六、修复后演练结果

### 6.1 不同用户并发抢购（Redis 停机）

60 个用户各 1 次请求，活动 99005 库存 50：

| 结果 | 次数 |
| --- | --- |
| 成功下单 | 50 |
| 售罄（1009） | 10 |
| HTTP 5xx | 0 |

DB 校验：

| 指标 | 结果 |
| --- | --- |
| 订单数 | 50 |
| 去重用户数 | 50 |
| 活动剩余库存 `stock_count` | 0 |
| 超卖 | 无 |

日志证据：

```
[seckill] redis deduct failed, fallback to db, activityId=99005   ×65
[auth] redis unavailable, skip blacklist check, jti=...           ×65
[auth] redis unavailable, skip token version check, type=user...  ×65
```

### 6.2 同一用户并发抢购（Redis 停机）

同一用户 5 个请求并发打向 99006（库存 5）：

| 结果 | 次数 |
| --- | --- |
| 成功下单 | 1 |
| 已参与过该秒杀（1010） | 4 |

DB：99006 订单 1 条、去重用户 1 个、剩余库存 4。唯一索引把并发重复请求拦在 DB 层，且每次冲突都回补了预扣的库存，没有出现"扣了库存没订单"。

### 6.3 Redis 恢复

重启 Redis 与应用后，预热日志：

```
[seckill] preheat activityId=99005 stock=0
[seckill] preheat activityId=99006 stock=4
[seckill] preheat activityId=99007 stock=2
```

与 DB `stock_count` 完全一致。随后 Redis 在线路径再抢 99006 成功，等待 MQ 落库后：

| 存储 | 99006 剩余 | 说明 |
| --- | --- | --- |
| Redis | 3 | Lua 扣减 |
| MySQL `stock_count` | 3 | MQ 消费者同步扣减 |
| 订单数 | 2 | 两单来自不同用户 |

对已售罄的 99005 再次请求返回 `1009 已售罄`，没有因为缓存重建而多卖。

---

## 七、指标汇总

| 指标 | 修复前 | 修复后 |
| --- | --- | --- |
| Redis 停机时请求成功率 | 0（全部 500） | 正常业务响应 |
| 超卖 | 未验证（请求进不来） | 0（50 库存卖 50 单） |
| 重复下单 | 未验证 | 0（同用户 5 并发仅 1 单） |
| 缓存重建后库存 | 按旧值重开卖 | 与 DB 一致 |
| 单请求耗时（Redis 停机） | 5s 后 500 | 约 40–50s（多次 5s 超时叠加） |
| 降级期间数据一致性 | — | 订单数 = 去重用户数 = 库存扣减数 |

---

## 八、残留风险与建议

| 级别 | 风险 | 建议 |
| --- | --- | --- |
| 高 | 没有熔断：Redis 停机时每次 Redis 调用等 5s，一个请求要串行经历鉴权 2 次 + 限流 + 幂等 + 扣减，实测单请求 40–50s，请求会堆积 | 引入熔断（Resilience4j / Sentinel），Redis 连续失败后快速失败并直接走降级；或把 Redis 命令超时降到 500ms–1s |
| 中 | 鉴权 fail-open 意味着故障期间已吊销令牌仍可用 | 明确为可用性取舍，故障窗口内依靠网关层封禁；恢复后依赖 tv 版本校验自愈 |
| 中 | 降级期间去重与扣减全靠 MySQL，容量降到数据库写能力，未做压测 | 对 `doSeckillByDb` 单独做一轮 Redis 停机压测，给出降级容量 |
| 中 | Redis 恢复后只对启动时加载的活动预热，运行中新增活动若预热失败不会被自动重建 | 增加定时对账任务：按 DB `stock_count` 校正 Redis key，或接管理端预热接口 |
| 低 | `stock_count` 现在每单多一次 UPDATE（MQ 消费者内），写放大增加 | 当前只有抢中订单会写，量级可控；后续可合并进建单事务 |
| 低 | 关单时若 Redis key 不存在，`INCR` 会创建一个值为 1 的 key，与 DB 不一致 | 对账任务按 DB 覆盖写，或 release 前判断 key 是否存在 |

---

## 九、复现步骤

```bash
# 1. 隔离环境：MySQL 3307 + Redis 6381，导入 backend/sql/schema.sql 等
#    建活动：99005 库存 50、99006 库存 5
# 2. 启动后端（固定端口 28020）
SERVER_PORT=28020 DB_PASSWORD=<pwd> REDIS_PORT=6381 APP_SEARCH_ENGINE=db \
  java -jar target/weiyou-mall-1.0.0.jar

# 3. Redis 在线时准备令牌（每个用户 1 个幂等令牌）
python bench/redis_drill.py prepare drillb 60 users.csv 99005
python bench/redis_drill.py prepare_same drill_same 5 same.csv 99006

# 4. 停 Redis
redis-cli -p 6381 shutdown nosave

# 5. 并发抢购
python bench/redis_drill.py fire users.csv 99005
python bench/redis_drill.py same same.csv 99006

# 6. 校验
mysql -h127.0.0.1 -P3307 -u<user> -p weiyou_mall -e "
  SELECT activity_id, COUNT(*), COUNT(DISTINCT user_id) FROM weiyou_seckill_order GROUP BY activity_id;
  SELECT id, stock_count FROM weiyou_seckill_activity WHERE id IN (99005,99006);"

# 7. 重启 Redis + 应用，观察预热日志与库存是否一致
```

---

## 附录：演练数据

| 活动 | 初始库存 | 场景 | 成功 | 拒绝 | 最终订单 | 最终 DB 库存 |
| --- | --- | --- | --- | --- | --- | --- |
| 99005 | 50 | 60 用户并发（Redis 停机） | 50 | 10 售罄 | 50（50 用户） | 0 |
| 99006 | 5 | 同用户 5 并发（Redis 停机） | 1 | 4 已参与 | 1 | 4 |
| 99006 | 4 | Redis 恢复后 1 单 | 1 | 0 | 2（2 用户） | 3 |
| 99005 | 0 | Redis 恢复后再抢 | 0 | 1 售罄 | 50 | 0 |

> 说明：本轮只验证功能与一致性，未统计降级路径的吞吐；客户端与服务端同机，且每次 Redis 调用都要等 5 秒超时，耗时不代表生产表现。
