package com.weiyou.mall.common;

import java.util.Random;

/**
 * Redis key 统一在这里定义，避免各处手拼字符串。
 *
 * C 端数据 key 统一 weiyou:c: 前缀，B 端保留 weiyou:b: 与读缓存隔离，
 * 分布式锁统一 weiyou:lock:，两端写同一商品时共用同一把锁。
 * 缓存 TTL 带随机抖动防雪崩，不存在的数据缓存空值（60 秒）防穿透，热点 key 回源加锁防击穿。
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** C 端数据 key 前缀 */
    public static final String NS_C = "weiyou:c:";
    /** B 端 key 前缀，B 端操作不使用 C 端读缓存命名空间 */
    public static final String NS_B = "weiyou:b:";

    /** 商品详情缓存 TTL（秒） */
    public static final long GOODS_TTL = 1800L;
    /** 空值缓存 TTL（秒） */
    public static final long NULL_TTL = 60L;
    /** 首页和列表缓存 TTL（秒） */
    public static final long INDEX_TTL = 300L;

    /** 商品布隆过滤器，拦截不存在的商品 id */
    public static final String BLOOM_GOODS = NS_C + "goods:bloom";
    /** 已删除商品墓碑，弥补布隆过滤器不支持删除 */
    public static final String GOODS_DELETED = NS_C + "goods:deleted";

    /** 商品详情缓存 */
    public static String goodsDetail(Long id) {
        return NS_C + "goods:detail:" + id;
    }

    /** 分类商品列表缓存，按分页维度区分 */
    public static String goodsList(Long catId, int page, int size) {
        return NS_C + "goods:list:cat:" + catId + ":" + page + ":" + size;
    }

    /** 首页推荐位 */
    public static String goodsRecommend() {
        return NS_C + "goods:recommend";
    }

    /** 首页轮播图 */
    public static String indexCarousel() {
        return NS_C + "index:carousel";
    }

    /** 首页分类 */
    public static String indexCategory() {
        return NS_C + "index:category";
    }

    /** 商品锁，B 端改库存和 C 端抢购共用，保证两端互斥 */
    public static String goodsLock(Long id) {
        return "weiyou:lock:goods:" + id;
    }

    private static long jitter(int max) {
        return new Random().nextInt(max);
    }

    /** 商品详情 TTL，基础值加 0~300 秒随机抖动 */
    public static long goodsTtlWithJitter() {
        return GOODS_TTL + jitter(300);
    }

    /** 首页列表 TTL，基础值加 0~60 秒随机抖动 */
    public static long indexTtlWithJitter() {
        return INDEX_TTL + jitter(60);
    }

    /** 秒杀库存，Lua 原子递减 */
    public static String seckillStock(Long activityId) {
        return NS_C + "seckill:stock:" + activityId;
    }

    /** 已参拍用户集合，防同一用户重复购买 */
    public static String seckillUsers(Long activityId) {
        return NS_C + "seckill:users:" + activityId;
    }

    /** 秒杀活动元信息 */
    public static String seckillActivity(Long activityId) {
        return NS_C + "seckill:activity:" + activityId;
    }

    /** 秒杀接口限流计数 */
    public static String seckillRateLimit(Long activityId) {
        return NS_C + "seckill:ratelimit:" + activityId;
    }

    /** 秒杀降级路径的锁，与 C 端抢购共用 */
    public static String seckillLock(Long activityId) {
        return "weiyou:lock:seckill:" + activityId;
    }

    /** 限流计数，@RateLimit 使用 */
    public static String rateLimit(String key) {
        return NS_C + "ratelimit:" + key;
    }

    /** 幂等令牌，@Idempotent 用 SET NX EX 占坑 */
    public static String idempotentToken(String token) {
        return NS_C + "idempotent:token:" + token;
    }
}
