package com.weiyou.mall.module.order.service;
import com.weiyou.mall.module.order.service.OrderService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.DistributedLock;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.common.mq.SeckillMessage;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.SeckillActivity;
import com.weiyou.mall.entity.SeckillOrder;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.order.mapper.SeckillActivityMapper;
import com.weiyou.mall.module.order.mapper.SeckillOrderMapper;
import com.weiyou.mall.module.infra.service.CacheService;
import com.weiyou.mall.module.infra.service.RedisCircuitBreaker;
import com.weiyou.mall.module.order.service.mq.SeckillMQSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀服务，负责活动预热、库存预扣、订单生成和超时回补。
 *
 * 库存优先走 Redis + Lua 原子扣减，成功后发 MQ 异步落库，支付时才扣商品真实库存；
 * Redis 不可用时降级到数据库原子预扣，MQ 未开启时同步落库，超时关单由调度兜底。
 */
@Service
public class SeckillService {

    private static final Logger log = LoggerFactory.getLogger(SeckillService.class);

    @Autowired
    private SeckillActivityMapper activityMapper;
    @Autowired
    private SeckillOrderMapper seckillOrderMapper;
    @Autowired
    private GoodsMapper goodsMapper;
    /** 库存和已抢用户集合都按字符串存，Lua 脚本里可以直接做数字判断 */
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisScript<Long> seckillDeductScript;
    @Autowired
    private RedisScript<Long> seckillReleaseScript;
    @Autowired
    private DistributedLock distributedLock;
    @Autowired
    private SeckillMQSender seckillMQSender;
    @Autowired
    private CacheService cacheService;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired(required = false)
    private RedisCircuitBreaker circuitBreaker;

    @Value("${app.mq.enabled:true}")
    private boolean mqEnabled;
    @Value("${app.seckill.rate-limit-per-second:200}")
    private int rateLimitPerSecond;
    @Value("${app.order.timeout-minutes:30}")
    private int timeoutMinutes;

    /** 活动元信息缓存 TTL（秒） */
    private static final long ACTIVITY_TTL = 60L;

    /** 把活动库存和元信息写进 Redis，启动预热和后台建活动时调用 */
    public void preheat(Long activityId) {
        SeckillActivity a = activityMapper.selectById(activityId);
        if (a == null) {
            return;
        }
        try {
            Runnable preheatTask = () -> {
                try {
                    // 活动库存取商品真实库存的较小值，否则会出现抢到了却付不了款
                    int stock = a.getStockCount();
                    Goods goods = goodsMapper.selectById(a.getGoodsId());
                    if (goods != null) {
                        stock = Math.min(stock, goods.getStockNum());
                    }
                    // 只在 key 不存在时初始化，覆盖写会把已扣减的库存重置回满额
                    stringRedisTemplate.opsForValue().setIfAbsent(
                            RedisKeys.seckillStock(activityId), String.valueOf(stock));
                    stringRedisTemplate.opsForValue().set(
                            RedisKeys.seckillActivity(activityId),
                            objectMapper.writeValueAsString(a), ACTIVITY_TTL, TimeUnit.SECONDS);
                    log.info("[seckill] preheat activityId={} stock={}", activityId, stock);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            };
            if (circuitBreaker == null) {
                preheatTask.run();
            } else {
                circuitBreaker.execute(preheatTask);
            }
        } catch (Exception e) {
            log.warn("[seckill] preheat failed activityId={}", activityId, e);
        }
    }

    /** 取活动信息，优先读 Redis，没命中或异常时查库并回写缓存 */
    public SeckillActivity getActivity(Long activityId) {
        try {
            String json = circuitBreaker == null
                    ? stringRedisTemplate.opsForValue().get(RedisKeys.seckillActivity(activityId))
                    : circuitBreaker.execute(() -> stringRedisTemplate.opsForValue()
                            .get(RedisKeys.seckillActivity(activityId)));
            if (json != null) {
                return objectMapper.readValue(json, SeckillActivity.class);
            }
        } catch (Exception ignored) {
            // Redis 不可用，走 DB
        }
        SeckillActivity a = activityMapper.selectById(activityId);
        if (a != null) {
            try {
                Runnable cacheActivity = () -> {
                    try {
                        stringRedisTemplate.opsForValue().set(RedisKeys.seckillActivity(activityId),
                                objectMapper.writeValueAsString(a), ACTIVITY_TTL, TimeUnit.SECONDS);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                };
                if (circuitBreaker == null) {
                    cacheActivity.run();
                } else {
                    circuitBreaker.execute(cacheActivity);
                }
            } catch (Exception ignored) {
            }
        }
        return a;
    }

    /** 单活动固定窗口限流，一秒内请求数超过 rateLimitPerSecond 直接拒绝 */
    private void rateLimit(Long activityId) {
        String key = RedisKeys.seckillRateLimit(activityId);
        try {
            Long count = circuitBreaker == null
                    ? stringRedisTemplate.opsForValue().increment(key)
                    : circuitBreaker.execute(() -> stringRedisTemplate.opsForValue().increment(key));
            if (count != null && count == 1) {
                stringRedisTemplate.expire(key, 1, TimeUnit.SECONDS);
            }
            if (count != null && count > rateLimitPerSecond) {
                throw new BizException(ResultCode.SECKILL_LIMIT);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // Redis 不可用时放行，宁可少限流也不能让秒杀整体不可用
            log.warn("[seckill] rate limit check failed, pass through, activityId={}", activityId);
        }
    }

    /** Lua 原子扣库存并占坑，返回 1 成功、0 售罄、-1 重复、-2 未预热 */
    private long redisDeduct(Long userId, Long activityId) {
            java.util.function.Supplier<Long> deduct = () -> stringRedisTemplate.execute(
                    seckillDeductScript,
                    List.of(RedisKeys.seckillStock(activityId), RedisKeys.seckillUsers(activityId)),
                    String.valueOf(userId));
            return circuitBreaker == null ? deduct.get() : circuitBreaker.execute(deduct);
    }

    /** 回补 Redis 库存并移除用户占坑，关单或建单失败时调用 */
    public void releaseStock(Long activityId, Long userId) {
        try {
            SeckillActivity activity = activityMapper.selectById(activityId);
            if (activity == null) {
                log.warn("[seckill] releaseStock activity missing activityId={}", activityId);
                return;
            }
            Runnable release = () -> stringRedisTemplate.execute(seckillReleaseScript,
                    List.of(RedisKeys.seckillStock(activityId), RedisKeys.seckillUsers(activityId)),
                    String.valueOf(activity.getStockCount()), String.valueOf(userId));
            if (circuitBreaker == null) {
                release.run();
            } else {
                circuitBreaker.execute(release);
            }
        } catch (Exception e) {
            log.warn("[seckill] releaseStock failed activityId={}", activityId, e);
        }
    }

    /**
     * 参与秒杀，预扣库存后创建订单，返回秒杀订单号。
     */
    public String doSeckill(Long userId, Long activityId) {
        SeckillActivity activity = getActivity(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST, "秒杀活动不存在");
        }
        Date now = new Date();
        if (activity.getStatus() != 1) {
            throw new BizException(ResultCode.SECKILL_ENDED, "活动未开启");
        }
        if (now.before(activity.getStartTime())) {
            throw new BizException(ResultCode.SECKILL_NOT_START, "秒杀未开始");
        }
        if (now.after(activity.getEndTime())) {
            throw new BizException(ResultCode.SECKILL_ENDED, "秒杀已结束");
        }

        // 活动扣的是活动库存，支付时才动商品真实库存，这里先拦掉下架和没库存的商品
        Goods goods = goodsMapper.selectById(activity.getGoodsId());
        if (goods == null || goods.getGoodsStatus() != 1) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST);
        }
        if (goods.getStockNum() <= 0) {
            throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
        }

        rateLimit(activityId);

        // 主路径：Lua 一次完成扣库存和用户占坑，返回 -2 说明活动没预热
        long r;
        try {
            r = redisDeduct(userId, activityId);
            if (r == -2) {
                // 补预热后再试一次，启动预热可能漏掉新建的活动
                preheat(activityId);
                r = redisDeduct(userId, activityId);
            }
        } catch (Exception e) {
            // Redis 不可用，降级走数据库原子预扣
            log.warn("[seckill] redis deduct failed, fallback to db, activityId={}", activityId, e);
            return doSeckillByDb(userId, activityId, activity);
        }

        if (r == -1) {
            throw new BizException(ResultCode.SECKILL_REPEAT, "您已参与过该秒杀");
        }
        if (r == 0) {
            throw new BizException(ResultCode.SECKILL_SOLD_OUT, "已售罄");
        }
        if (r != 1) {
            // 不应出现的返回值，兜底走 DB
            return doSeckillByDb(userId, activityId, activity);
        }

        // 预扣成功后建单，开了 MQ 就交给消费者异步落库
        String orderNo = genOrderNo(userId, activityId);
        if (mqEnabled) {
            try {
                seckillMQSender.sendSeckillCreated(orderNo, userId, activityId, activity.getGoodsId(), activity.getSeckillPrice());
            } catch (Exception e) {
                // 消息没发出去订单就不会落库，回补库存和用户占位后再向用户返回失败
                releaseStock(activityId, userId);
                throw new BizException(ResultCode.FAIL, "秒杀下单繁忙，请稍后重试");
            }
        } else {
            try {
                boolean created = createSeckillOrderLocal(orderNo, userId, activityId, activity.getGoodsId(), activity.getSeckillPrice());
                if (!created) {
                    // Redis 里的用户占坑被清空过（如重启丢了数据），DB 已存在订单，回补并让用户走重复提示
                    releaseStock(activityId, userId);
                    throw new BizException(ResultCode.SECKILL_REPEAT, "您已参与过该秒杀");
                }
                recordActivityStockDeducted(activityId);
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                // 落库失败同样要还库存，否则用户抢到了却没有订单
                releaseStock(activityId, userId);
                throw e;
            }
        }
        return orderNo;
    }

    /** Redis 不可用时的降级路径：分布式锁 + 原子 UPDATE + user/activity 唯一约束，兜住超卖和重复 */
    private String doSeckillByDb(Long userId, Long activityId, SeckillActivity activity) {
        String lockKey = "seckill:db:" + activityId;
        boolean locked = false;
        try {
            locked = distributedLock.tryLock(lockKey, 1, 2);
        } catch (Exception e) {
            log.warn("[seckill] distributed lock unavailable (redis down?), proceed without lock, activityId={}", activityId);
        }
        try {
            SeckillOrder exist = seckillOrderMapper.selectByUserActivity(userId, activityId);
            if (exist != null) {
                throw new BizException(ResultCode.SECKILL_REPEAT, "您已参与过该秒杀");
            }
            int affected = activityMapper.decrementStock(activityId, 1);
            if (affected == 0) {
                throw new BizException(ResultCode.SECKILL_SOLD_OUT, "已售罄");
            }
            String orderNo = genOrderNo(userId, activityId);
            boolean created;
            try {
                created = createSeckillOrderLocal(orderNo, userId, activityId, activity.getGoodsId(), activity.getSeckillPrice());
            } catch (RuntimeException e) {
                // 落库异常要把刚扣的库存还回去，否则库存凭空少一件
                activityMapper.incrementStock(activityId, 1);
                throw e;
            }
            if (!created) {
                // 同一用户并发请求在这里被 (user_id, activity_id) 唯一索引拦住，回补库存后提示重复
                activityMapper.incrementStock(activityId, 1);
                throw new BizException(ResultCode.SECKILL_REPEAT, "您已参与过该秒杀");
            }
            return orderNo;
        } finally {
            if (locked) {
                distributedLock.unlock(lockKey);
            }
        }
    }

    /** Redis 扣减成功后同步一份到 DB 剩余库存，Redis 宕机重建缓存时以 DB 为准 */
    public void recordActivityStockDeducted(Long activityId) {
        int affected = activityMapper.decrementStock(activityId, 1);
        if (affected == 0) {
            log.warn("[seckill] activity stock already zero when recording deduction, activityId={}", activityId);
        }
    }

    /** 写秒杀订单，返回 true 表示新建成功，false 表示同一用户对该活动已有订单 */
    public boolean createSeckillOrderLocal(String orderNo, Long userId, Long activityId, Long goodsId, BigDecimal price) {
        SeckillOrder o = new SeckillOrder();
        o.setOrderNo(orderNo);
        o.setUserId(userId);
        o.setActivityId(activityId);
        o.setGoodsId(goodsId);
        o.setSeckillPrice(price);
        o.setStatus(0);
        try {
            seckillOrderMapper.insert(o);
            return true;
        } catch (DuplicateKeyException e) {
            // (user_id, activity_id) 或 order_no 冲突：MQ 重投、并发重复请求都走这里
            log.warn("[seckill] duplicate seckill order, ignore. userId={} activityId={}", userId, activityId);
            return false;
        }
    }

    /**
     * MQ 消费者专用：订单落库与 DB 剩余库存扣减在同一事务中，失败时一起回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean createSeckillOrderWithStock(String orderNo, Long userId, Long activityId,
                                               Long goodsId, BigDecimal price) {
        boolean created = createSeckillOrderLocal(orderNo, userId, activityId, goodsId, price);
        if (!created) {
            return false;
        }
        int affected = activityMapper.decrementStock(activityId, 1);
        if (affected == 0) {
            throw new BizException(ResultCode.SECKILL_SOLD_OUT, "秒杀库存同步失败");
        }
        return true;
    }

    /** 支付秒杀订单，扣商品真实库存，库存不足抛异常并回滚状态 */
    @Transactional(rollbackFor = Exception.class)
    public void pay(String orderNo, Long userId) {
        SeckillOrder o = seckillOrderMapper.selectByOrderNo(orderNo);
        if (o == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!o.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        // CAS 只让一次 0 转 1 生效，避免重复支付把真实库存扣两次
        int paid = seckillOrderMapper.updateStatusCas(orderNo, 0, 1);
        if (paid == 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单状态不可支付");
        }
        // 扣库存失败就抛异常，事务把状态退回待支付
        int affected = goodsMapper.decrementStock(o.getGoodsId(), 1);
        if (affected == 0) {
            throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
        }
        // 不清缓存，商品页还会显示秒杀前的库存
        cacheService.delayDoubleDelete(RedisKeys.goodsDetail(o.getGoodsId()));
    }

    /**
     * 超时未支付关单并回补 Redis 库存。
     *
     * MQ 延迟消息和调度可能同时触发，靠 CAS 只让一次 0 转 4 成功，库存也只还一次。
     */
    public void closeIfUnpaid(String orderNo) {
        SeckillOrder o = seckillOrderMapper.selectByOrderNo(orderNo);
        if (o == null) {
            return;
        }
        int affected = seckillOrderMapper.updateStatusCas(orderNo, 0, 4);
        if (affected == 1) {
            // DB 是库存事实源：先回补 DB，再用新值作为 Redis 回补上限
            activityMapper.incrementStock(o.getActivityId(), 1);
            releaseStock(o.getActivityId(), o.getUserId());
            log.info("[seckill] closed unpaid orderNo={}, stock released", orderNo);
        }
    }

    /** 发延迟关单消息，TTL 到期后进死信队列 */
    public void scheduleClose(String orderNo) {
        seckillMQSender.sendSeckillCloseDelay(orderNo, (long) timeoutMinutes * 60_000L);
    }

    /** 进行中的活动列表，带商品信息和剩余库存 */
    public List<Map<String, Object>> listActivities() {
        List<SeckillActivity> activities = activityMapper.selectActive(new Date());
        List<Map<String, Object>> result = new ArrayList<>();
        for (SeckillActivity a : activities) {
            Map<String, Object> m = toActivityView(a);
            if (m != null) {
                result.add(m);
            }
        }
        return result;
    }

    /** 活动详情，带剩余库存 */
    public Map<String, Object> activityDetail(Long activityId) {
        SeckillActivity a = getActivity(activityId);
        if (a == null) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST, "秒杀活动不存在");
        }
        return toActivityView(a);
    }

    /** 秒杀订单详情，校验归属 */
    public SeckillOrder orderDetail(String orderNo, Long userId) {
        SeckillOrder o = seckillOrderMapper.selectByOrderNo(orderNo);
        if (o == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!o.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        return o;
    }

    private Map<String, Object> toActivityView(SeckillActivity a) {
        Goods g = goodsMapper.selectById(a.getGoodsId());
        if (g == null) {
            return null;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("activityId", a.getId());
        m.put("goodsId", a.getGoodsId());
        m.put("seckillPrice", a.getSeckillPrice());
        m.put("originalPrice", g.getSellingPrice());
        m.put("goodsName", g.getGoodsName());
        m.put("goodsCoverImg", g.getGoodsCoverImg());
        m.put("startTime", a.getStartTime());
        m.put("endTime", a.getEndTime());
        m.put("totalStock", a.getStockCount());
        m.put("remainingStock", getRemainingStock(a.getId(), a.getStockCount()));
        return m;
    }

    /** 剩余库存优先读 Redis，没预热过就用数据库的库存数 */
    private int getRemainingStock(Long activityId, int dbStock) {
        try {
            String v = circuitBreaker == null
                    ? stringRedisTemplate.opsForValue().get(RedisKeys.seckillStock(activityId))
                    : circuitBreaker.execute(() -> stringRedisTemplate.opsForValue()
                            .get(RedisKeys.seckillStock(activityId)));
            if (v != null) {
                return Integer.parseInt(v);
            }
        } catch (Exception ignored) {
        }
        return dbStock;
    }

    private String genOrderNo(Long userId, Long activityId) {
        return "SK" + System.currentTimeMillis() + (userId % 10000) + (activityId % 100);
    }
}
