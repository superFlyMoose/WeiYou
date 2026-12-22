package com.weiyou.mall.module.goods.service;
import com.weiyou.mall.module.ai.service.GoodsAiService;
import com.weiyou.mall.module.infra.service.CacheService;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.DistributedLock;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.search.GoodsSearchService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RSet;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 商品服务，负责商品查询、上下架和缓存维护。
 *
 * 详情查询先用布隆过滤器挡掉不存在的 id，回源时加分布式锁并缓存空值；
 * 写操作后延迟双删详情、推荐和列表缓存。Redis 不可用时直接查库。
 */
@Service
public class GoodsService {

    private static final Logger log = LoggerFactory.getLogger(GoodsService.class);

    @Autowired
    private GoodsMapper goodsMapper;

    @Autowired
    private CacheService cacheService;

    /** AI 向量索引服务，调用都在 syncAiIndex 里做了容错，失败不影响商品主流程 */
    @Autowired
    private GoodsAiService goodsAiService;

    @Autowired
    private DistributedLock distributedLock;

    @Autowired
    private RedissonClient redissonClient;

    /** 商品搜索服务，写库成功后同步 ES，异常在门面里已兜底 */
    @Autowired
    private GoodsSearchService goodsSearch;

    /** 同实例内合并同 key 回源，等待方共享一次 DB 查询结果。 */
    private final ConcurrentHashMap<Long, CompletableFuture<Goods>> goodsLoads = new ConcurrentHashMap<>();

    /** 空值占位对象，goodsId 为 -1 表示库里不存在，用于防缓存穿透 */
    private static final Goods NULL_GOODS = new Goods();

    static {
        NULL_GOODS.setGoodsId(-1L);
    }

    /** 商品详情，先查布隆过滤器和缓存，未命中再回源数据库 */
    public Goods detail(Long goodsId) {
        // 布隆过滤器和删除墓碑命中时直接返回，不查缓存和数据库
        try {
            RSet<Long> deleted = redissonClient.getSet(RedisKeys.GOODS_DELETED);
            if (deleted != null && deleted.contains(goodsId)) {
                throw new BizException(ResultCode.GOODS_NOT_EXIST);
            }
            RBloomFilter<Long> bloom = redissonClient.getBloomFilter(RedisKeys.BLOOM_GOODS);
            bloom.tryInit(100000L, 0.01);
            if (!bloom.contains(goodsId)) {
                throw new BizException(ResultCode.GOODS_NOT_EXIST);
            }
        } catch (BizException be) {
            throw be;
        } catch (Exception e) {
            log.warn("[cache] bloom unavailable, skip penetration check");
        }

        String key = RedisKeys.goodsDetail(goodsId);
        Goods cached = readCachedGoods(key);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<Goods> mine = new CompletableFuture<>();
        CompletableFuture<Goods> leader = goodsLoads.putIfAbsent(goodsId, mine);
        if (leader != null) {
            return awaitSharedLoad(leader);
        }
        try {
            Goods result = loadGoodsFromSource(goodsId, key);
            mine.complete(result);
            return result;
        } catch (RuntimeException | Error error) {
            mine.completeExceptionally(error);
            throw error;
        } finally {
            goodsLoads.remove(goodsId, mine);
        }
    }

    private Goods readCachedGoods(String key) {
        Goods cached = cacheService.get(key, Goods.class);
        if (cached == null) {
            return null;
        }
        if (cached.getGoodsId() != null && cached.getGoodsId() > 0) {
            return cached;
        }
        throw new BizException(ResultCode.GOODS_NOT_EXIST);
    }

    private Goods loadGoodsFromSource(Long goodsId, String key) {
        String lockKey = RedisKeys.goodsLock(goodsId);
        boolean locked = false;
        try {
            locked = distributedLock.tryLock(lockKey, 3, 10);
            if (!locked) {
                // 其他实例正在回源时直接读库，本实例不会递归或占用线程 sleep
                return loadGoodsFromDatabase(goodsId);
            }
            Goods cached = cacheService.get(key, Goods.class);
            if (cached != null) {
                if (cached.getGoodsId() != null && cached.getGoodsId() > 0) {
                    return cached;
                }
                throw new BizException(ResultCode.GOODS_NOT_EXIST);
            }
            Goods db = goodsMapper.selectById(goodsId);
            if (db == null) {
                // 库里也没有就缓存空值，TTL 短一些
                cacheService.set(key, NULL_GOODS, RedisKeys.NULL_TTL);
                throw new BizException(ResultCode.GOODS_NOT_EXIST);
            }
            // TTL 加随机抖动，避免同一时刻批量过期
            cacheService.set(key, db, RedisKeys.goodsTtlWithJitter());
            return db;
        } catch (BizException be) {
            throw be;
        } catch (Exception e) {
            // Redis 或锁不可用，降级直接查库
            log.warn("[cache] lock/redis unavailable, degrade to db, goodsId={}", goodsId);
            return loadGoodsFromDatabase(goodsId);
        } finally {
            if (locked) {
                distributedLock.unlock(lockKey);
            }
        }
    }

    private Goods loadGoodsFromDatabase(Long goodsId) {
        Goods db = goodsMapper.selectById(goodsId);
        if (db == null) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST);
        }
        return db;
    }

    private Goods awaitSharedLoad(CompletableFuture<Goods> future) {
        try {
            return future.get(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.FAIL, "查询商品失败");
        } catch (ExecutionException | TimeoutException e) {
            Throwable cause = e.getCause();
            if (cause instanceof BizException bizException) {
                throw bizException;
            }
            throw new BizException(ResultCode.FAIL, "查询商品失败");
        }
    }

    /** 按分类分页查询商品，结果按分类和页码缓存 */
    public Map<String, Object> listByCategory(Long categoryId, int page, int size) {
        String key = RedisKeys.goodsList(categoryId, page, size);
        Map<String, Object> cached = cacheService.get(key, Map.class);
        if (cached != null) {
            return cached;
        }
        int offset = (page - 1) * size;
        List<Goods> list = goodsMapper.selectByCategoryId(categoryId, offset, size);
        int total = goodsMapper.countByCategoryId(categoryId);
        Map<String, Object> map = new HashMap<>();
        map.put("list", list);
        map.put("total", total);
        map.put("page", page);
        map.put("size", size);
        cacheService.set(key, map, RedisKeys.indexTtlWithJitter());
        return map;
    }

    /** 简单的 LIKE 查询，检索接口已经改用 GoodsSearchService */
    public List<Goods> search(String keyword) {
        return goodsMapper.search(keyword);
    }

    /** 推荐商品，取在售商品前 N 条并缓存 */
    public List<Goods> recommend(int limit) {
        String key = RedisKeys.goodsRecommend();
        List<Goods> cached = cacheService.get(key, new TypeReference<List<Goods>>() {});
        if (cached != null) {
            return cached;
        }
        List<Goods> list = goodsMapper.selectOnSale(limit);
        cacheService.set(key, list, RedisKeys.indexTtlWithJitter());
        return list;
    }

    /** 新增商品，写入布隆过滤器并同步 ES 和 AI 向量库 */
    public void add(Goods goods) {
        goodsMapper.insert(goods);
        // 新增商品必须写入布隆过滤器，否则后续查详情会被判为不存在
        try {
            redissonClient.getBloomFilter(RedisKeys.BLOOM_GOODS).add(goods.getGoodsId());
            redissonClient.getSet(RedisKeys.GOODS_DELETED).remove(goods.getGoodsId());
        } catch (Exception e) {
            log.warn("[bloom] add failed, skip");
        }
        // 门面内部已兜底 ES 异常，这里不重复捕获
        goodsSearch.index(goods);
        syncAiIndex(goods);
    }

    /** 修改商品，清缓存后同步 ES 和 AI 向量库 */
    public void update(Goods goods) {
        goodsMapper.updateById(goods);
        try {
            redissonClient.getSet(RedisKeys.GOODS_DELETED).remove(goods.getGoodsId());
        } catch (Exception e) {
            log.warn("[bloom] remove deleted tombstone failed, goodsId={}", goods.getGoodsId());
        }
        // 延迟双删详情、推荐和列表缓存，列表按前缀批量删，不用枚举分页 key
        cacheService.delayDoubleDelete(RedisKeys.goodsDetail(goods.getGoodsId()));
        cacheService.delayDoubleDelete(RedisKeys.goodsRecommend());
        cacheService.delayDoubleDeleteByPattern(RedisKeys.NS_C + "goods:list:");
        goodsSearch.index(goods);
        // 下架商品会在同步时移出向量索引
        syncAiIndex(goods);
    }

    /** 上下架商品，缓存失效后按最新数据重建索引 */
    public void updateStatus(Long goodsId, Integer status) {
        goodsMapper.updateStatus(goodsId, status);
        try {
            RSet<Long> deleted = redissonClient.getSet(RedisKeys.GOODS_DELETED);
            if (status == 1) {
                deleted.remove(goodsId);
            }
        } catch (Exception e) {
            log.warn("[bloom] update deleted tombstone failed, goodsId={}", goodsId);
        }
        // 延迟双删详情、推荐和列表缓存
        cacheService.delayDoubleDelete(RedisKeys.goodsDetail(goodsId));
        cacheService.delayDoubleDelete(RedisKeys.goodsRecommend());
        cacheService.delayDoubleDeleteByPattern(RedisKeys.NS_C + "goods:list:");
        // 重新查一次再建索引，保证 ES 里是最新状态
        Goods latest = goodsMapper.selectById(goodsId);
        if (latest != null) {
            goodsSearch.index(latest);
            // 下架后从向量索引移除，语义搜索不再召回
            syncAiIndex(latest);
        }
    }

    /** 删除商品，清缓存并从 ES、AI 向量库移除 */
    public void delete(Long goodsId) {
        goodsMapper.deleteById(goodsId);
        try {
            redissonClient.getSet(RedisKeys.GOODS_DELETED).add(goodsId);
        } catch (Exception e) {
            log.warn("[bloom] add deleted tombstone failed, goodsId={}", goodsId);
        }
        // 延迟双删详情、推荐和列表缓存
        cacheService.delayDoubleDelete(RedisKeys.goodsDetail(goodsId));
        cacheService.delayDoubleDelete(RedisKeys.goodsRecommend());
        cacheService.delayDoubleDeleteByPattern(RedisKeys.NS_C + "goods:list:");
        goodsSearch.delete(goodsId);
        removeAiIndex(goodsId);
    }

    /** 同步 AI 向量索引，失败只告警，不影响商品写库 */
    private void syncAiIndex(Goods goods) {
        try {
            goodsAiService.indexGoods(goods);
        } catch (Exception e) {
            log.warn("[ai] sync vector index failed, goodsId={}, msg={}", goods.getGoodsId(), e.getMessage());
        }
    }

    private void removeAiIndex(Long goodsId) {
        try {
            goodsAiService.removeFromIndex(goodsId);
        } catch (Exception e) {
            log.warn("[ai] remove vector index failed, goodsId={}, msg={}", goodsId, e.getMessage());
        }
    }

    public List<Goods> listForAdmin() {
        return goodsMapper.selectAllForAdmin();
    }

    /** 商品分页，按商品 ID 倒序 */
    public IPage<Goods> pageForAdmin(Page<Goods> page) {
        return goodsMapper.selectPage(page, new LambdaQueryWrapper<Goods>().orderByDesc(Goods::getGoodsId));
    }
}
