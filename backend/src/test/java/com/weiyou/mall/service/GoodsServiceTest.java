package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.goods.service.GoodsService;
import com.weiyou.mall.module.infra.service.CacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * GoodsService 单元测试，验证缓存命中、回源、空值缓存和布隆过滤拦截逻辑。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GoodsServiceTest {

    @Mock
    private GoodsMapper goodsMapper;
    @Mock
    private CacheService cacheService;
    @Mock
    private com.weiyou.mall.common.DistributedLock distributedLock;
    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RBloomFilter bloomFilter;

    @InjectMocks
    private GoodsService goodsService;

    @BeforeEach
    void setUp() throws Exception {
        when(redissonClient.getBloomFilter(RedisKeys.BLOOM_GOODS)).thenReturn(bloomFilter);
        // 默认布隆过滤器认为商品可能存在
        when(bloomFilter.contains(anyLong())).thenReturn(true);
        when(distributedLock.tryLock(anyString(), anyLong(), anyLong())).thenReturn(true);
    }

    @Test
    void detailCacheHit() {
        Goods cached = new Goods();
        cached.setGoodsId(100L);
        when(cacheService.get(anyString(), eq(Goods.class))).thenReturn(cached);

        Goods result = goodsService.detail(100L);
        assertSame(cached, result);
        verify(goodsMapper, never()).selectById(anyLong());
    }

    @Test
    void detailCacheMissThenLoadFromDb() {
        Goods db = new Goods();
        db.setGoodsId(100L);
        when(cacheService.get(anyString(), eq(Goods.class))).thenReturn(null);
        when(goodsMapper.selectById(100L)).thenReturn(db);

        Goods result = goodsService.detail(100L);
        assertSame(db, result);
        verify(cacheService).set(anyString(), eq(db), anyLong());
    }

    @Test
    void detailNotFoundCachesNullAndThrows() {
        when(cacheService.get(anyString(), eq(Goods.class))).thenReturn(null);
        when(goodsMapper.selectById(100L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> goodsService.detail(100L));
        assertEquals(ResultCode.GOODS_NOT_EXIST.getCode(), ex.getCode());
        verify(cacheService).set(anyString(), any(), eq(RedisKeys.NULL_TTL));
    }

    @Test
    void detailBloomFilterBlocksNonExisting() {
        when(bloomFilter.contains(999L)).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> goodsService.detail(999L));
        assertEquals(ResultCode.GOODS_NOT_EXIST.getCode(), ex.getCode());
        verify(goodsMapper, never()).selectById(anyLong());
    }
}
