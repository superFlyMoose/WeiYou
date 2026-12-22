# 秒杀系统设计：Lua 原子扣减 + DB CAS 两级防超卖

> 本文说明 weiyou-mall 秒杀链路的库存扣减设计，回答面试高频追问：**「Redis Lua 和数据库 CAS 两套机制不冲突吗？各自防什么？」**
> 核心代码：`SeckillService.java`、`seckillDeductScript`（Lua）、`SeckillOrderMapper.updateStatusCas`。

---

## 一、整体时序

```
客户端抢购
   │ ① Redis Lua 原子预扣（入口拦截，防超卖第一道闸）
   ▼
扣减成功 ──▶ ② 发 MQ（异步落库 / 削峰）  ──▶ 消费者建单 + 延迟关单消息
   │                                                │
   │ ③ 支付时                                       ▼
   │    DB CAS 状态流转(0→1)  ──▶ 扣商品真实库存(WHERE stock>0)  ──▶ 失效商品详情缓存
   │
   └─ 超时未支付：closeIfUnpaid CAS(0→4) ──▶ 仅成功一次才回补 Redis 库存
```

---

## 二、两级扣减的职责划分（为什么不冲突）

### 第 1 级：Redis + Lua 原子预扣（入口层，扛并发）

- **位置**：`SeckillService.redisDeduct()` 调用 `seckillDeductScript`。
- **作用**：在**抢购入口**用 Lua 单线程原子脚本判断「库存 > 0 才 `DECR`、并把 userId 加入用户集合」，一次性返回：
  - `1` 扣减成功 / `0` 售罄 / `-1` 重复参与 / `-2` 未预热。
- **防什么**：高并发下**绝大部分超卖在入口就被拦掉**，不穿透到数据库；同时用户集合天然防同一人重复抢。
- **为什么用 Lua 而不是分布式锁**：Lua 在 Redis 服务端单线程执行，是真正的原子操作，比「先 GET 再 SET + 锁」少了一次网络往返和锁竞争，性能最好。

### 第 2 级：数据库 CAS + 唯一约束（落库层，保最终一致）

- **位置**：`SeckillOrderMapper.updateStatusCas(orderNo, from, to)`（`WHERE order_status = #{from}`）。
- **作用**：支付 / 关单等**状态变更**用 CAS 乐观锁，并发下只有 1 个请求能把「待支付(0)→已支付(1)」改成功（返回影响行数 1），其余返回 0 直接拒绝。
- **防什么**：支付并发重复扣商品真实库存（`pay()` 中 CAS 成功后才 `goodsMapper.decrementStock(...,1)`，`WHERE stock>0` 二次兜底）；关单并发重复回补（`closeIfUnpaid` CAS 成功才 `releaseStock`）。
- **商品真实库存**：活动扣的是「活动库存」，商品真实库存直到**支付**才扣，且 `decrementStock WHERE stock>0` 原子，不足即抛异常、事务回滚把订单状态还原为待支付。

### 两级如何协作、不竞争

| 维度 | Lua（Redis） | CAS（DB） |
| --- | --- | --- |
| 阶段 | 抢购**入口** | 支付 / 关单**落库** |
| 保护对象 | 活动库存（预扣） | 订单状态 + 商品真实库存 |
| 并发模型 | 服务端单线程原子 | 乐观锁行级 CAS |
| 是否同一把锁 | 否 | 否 |

二者**作用于不同阶段、不同数据**，不存在「抢同一把锁」的冲突：Lua 先把 200 件在入口分光，DB CAS 只负责「抢到的这 200 单在支付/关单时不出并发错」。即使在 Lua 之后、DB 之前有极端并发，DB 层的 `WHERE stock>0` 与唯一约束 `user_id+activity_id` 仍兜最后一道。

---

## 三、防重复购买（三重保护）

1. **Lua 用户集合**：`seckillUsers` 集合记录已抢 userId，`-1` 直接拒绝重复参与；
2. **DB 唯一约束**：`seckill_order(user_id, activity_id)` 唯一索引，MQ 重投等导致重复 INSERT 时捕获 `DuplicateKeyException` 视为已成功；
3. **DB CAS 关单**：`closeIfUnpaid` 用 CAS 保证「待支付→已关闭」只成功一次，只回补一次库存。

---

## 四、库存回补与防泄漏

- **支付失败 / MQ 投递失败**：`doSeckill()` 中捕获异常即 `releaseStock()` 把 Redis 库存 `+1` 并移除用户集合，避免「扣了库存却没建单」造成库存永久泄漏；
- **超时未支付**：`SeckillTimeoutScheduler` 与 MQ 延迟关单并发触发，`closeIfUnpaid` 用 CAS 保证只回补一次；
- **预热封顶**：`preheat()` 用 `Math.min(stock, goods.stockNum)` 把活动库存封顶到商品真实库存，杜绝「抢到了却因商品无库存支付失败」。

---

## 五、降级路径（无中间件也能跑）

- **Redis 不可用** → `doSeckill()` catch 后走 `doSeckillByDb()`：分布式锁（best-effort）+ `decrementStock WHERE stock>0` 原子预扣 + 唯一约束三重保护；
- **MQ 未启用（`app.mq.enabled=false`）** → 同步建单，超时关单由 `SeckillTimeoutScheduler` 兜底。

---

## 六、限流

- 单活动固定窗口限流 `app.seckill.rate-limit-per-second`（默认 200/s），超过直接 `SECKILL_LIMIT` 拒绝，保护后端不被刷爆；
- Redis 不可限时降级放行（可用性优先）。
