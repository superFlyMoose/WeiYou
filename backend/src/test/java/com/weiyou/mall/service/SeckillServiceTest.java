package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.SeckillActivity;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.order.mapper.SeckillActivityMapper;
import com.weiyou.mall.module.order.mapper.SeckillOrderMapper;
import com.weiyou.mall.module.order.service.SeckillService;
import com.weiyou.mall.module.order.service.mq.SeckillMQSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SeckillService 单元测试，覆盖抢购成功、售罄、重复参与、活动未开启和 MQ 发送失败回补库存。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SeckillServiceTest {

    @Mock
    private SeckillActivityMapper activityMapper;
    @Mock
    private SeckillOrderMapper seckillOrderMapper;
    @Mock
    private GoodsMapper goodsMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisScript<Long> seckillDeductScript;
    @Mock
    private RedisScript<Long> seckillReleaseScript;
    @Mock
    private com.weiyou.mall.common.DistributedLock distributedLock;
    @Mock
    private SeckillMQSender seckillMQSender;
    @Mock
    private org.springframework.data.redis.core.ValueOperations<String, String> valueOps;

    @InjectMocks
    private SeckillService seckillService;

    private SeckillActivity activeActivity;

    @BeforeEach
    void setUp() {
        // 打开 MQ 开关，走预扣成功后发 MQ 的主路径
        ReflectionTestUtils.setField(seckillService, "mqEnabled", true);
        ReflectionTestUtils.setField(seckillService, "rateLimitPerSecond", 200);
        // SeckillService 的脚本字段是 @Autowired，@InjectMocks 不会注入 @Mock，需手动塞入
        ReflectionTestUtils.setField(seckillService, "seckillDeductScript", seckillDeductScript);
        ReflectionTestUtils.setField(seckillService, "seckillReleaseScript", seckillReleaseScript);

        activeActivity = new SeckillActivity();
        activeActivity.setId(1L);
        activeActivity.setGoodsId(100L);
        activeActivity.setSeckillPrice(new BigDecimal("99.00"));
        activeActivity.setStockCount(10);
        activeActivity.setStatus(1);
        activeActivity.setStartTime(new Date(System.currentTimeMillis() - 60_000));
        activeActivity.setEndTime(new Date(System.currentTimeMillis() + 60_000));

        // doSeckill 会校验商品在售且有库存，这里补齐商品查询的 stub
        Goods goods = new Goods();
        goods.setGoodsId(100L);
        goods.setGoodsStatus(1);
        goods.setStockNum(50);
        when(activityMapper.selectById(1L)).thenReturn(activeActivity);
        when(goodsMapper.selectById(100L)).thenReturn(goods);
        // 限流计数返回 2，不进入设置过期时间的分支
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(2L);
    }

    @Test
    void doSeckillSuccess() {
        // Lua 脚本返回 1 表示预扣成功
        when(stringRedisTemplate.execute(eq(seckillDeductScript), anyList(), any()))
                .thenReturn(1L);

        String orderNo = seckillService.doSeckill(42L, 1L);

        assertNotNull(orderNo);
        assertTrue(orderNo.startsWith("SK"));
        verify(seckillMQSender).sendSeckillCreated(eq(orderNo), eq(42L), eq(1L), eq(100L), eq(new BigDecimal("99.00")));
    }

    @Test
    void doSeckillReleaseStockWhenMqSendFails() {
        // Lua 脚本返回 1 表示预扣成功
        when(stringRedisTemplate.execute(eq(seckillDeductScript), anyList(), any()))
                .thenReturn(1L);
        doThrow(new IllegalStateException("mq down"))
                .when(seckillMQSender).sendSeckillCreated(anyString(), anyLong(), anyLong(), anyLong(), any());

        BizException ex = assertThrows(BizException.class, () -> seckillService.doSeckill(42L, 1L));

        assertEquals(ResultCode.FAIL.getCode(), ex.getCode());
        // 消息没发出去时必须回补 Redis 库存并移除用户占位
        verify(stringRedisTemplate).execute(eq(seckillReleaseScript), anyList(), anyString(), anyString());
    }

    @Test
    void doSeckillSoldOut() {
        // Lua 脚本返回 0 表示售罄
        when(stringRedisTemplate.execute(eq(seckillDeductScript), anyList(), any()))
                .thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> seckillService.doSeckill(42L, 1L));
        assertEquals(ResultCode.SECKILL_SOLD_OUT.getCode(), ex.getCode());
        verify(seckillMQSender, never()).sendSeckillCreated(any(), any(), any(), any(), any());
    }

    @Test
    void doSeckillRepeat() {
        // Lua 脚本返回 -1 表示用户已参与
        when(stringRedisTemplate.execute(eq(seckillDeductScript), anyList(), any()))
                .thenReturn(-1L);

        BizException ex = assertThrows(BizException.class, () -> seckillService.doSeckill(42L, 1L));
        assertEquals(ResultCode.SECKILL_REPEAT.getCode(), ex.getCode());
    }

    @Test
    void doSeckillActivityNotOpen() {
        activeActivity.setStatus(0);
        BizException ex = assertThrows(BizException.class, () -> seckillService.doSeckill(42L, 1L));
        assertEquals(ResultCode.SECKILL_ENDED.getCode(), ex.getCode());
    }
}
