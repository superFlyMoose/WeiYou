package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.entity.OrderItem;
import com.weiyou.mall.entity.ShoppingCart;
import com.weiyou.mall.entity.UserAddress;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.infra.service.CacheService;
import com.weiyou.mall.module.order.mapper.OrderItemMapper;
import com.weiyou.mall.module.order.mapper.OrderMapper;
import com.weiyou.mall.module.order.service.OrderFlowService;
import com.weiyou.mall.module.order.service.OrderService;
import com.weiyou.mall.module.order.service.mq.OrderMQSender;
import com.weiyou.mall.module.user.mapper.ShoppingCartMapper;
import com.weiyou.mall.module.user.mapper.UserAddressMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * OrderService 单元测试，覆盖下单预扣库存、支付、取消和超时关单等流程。
 *
 * 单测未启动 Spring 事务，setUp 中关闭 mqEnabled 以走同步后置处理分支。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderItemMapper orderItemMapper;
    @Mock
    private ShoppingCartMapper cartMapper;
    @Mock
    private GoodsMapper goodsMapper;
    @Mock
    private UserAddressMapper addressMapper;
    @Mock
    private OrderMQSender orderMQSender;
    @Mock
    private CacheService cacheService;
    @Mock
    private OrderFlowService orderFlowService;

    @InjectMocks
    private OrderService orderService;

    private final Long USER_ID = 42L;
    private final Long OTHER_USER = 99L;
    private final Long GOODS_ID = 100L;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "mqEnabled", false);
    }

    private ShoppingCart cartItem(Long id, Long goodsId, int count) {
        ShoppingCart c = new ShoppingCart();
        c.setCartItemId(id);
        c.setUserId(USER_ID);
        c.setGoodsId(goodsId);
        c.setGoodsCount(count);
        return c;
    }

    private Goods onShelfGoods(int stock) {
        Goods g = new Goods();
        g.setGoodsId(GOODS_ID);
        g.setGoodsName("测试商品");
        g.setGoodsStatus(1);
        g.setStockNum(stock);
        g.setSellingPrice(new java.math.BigDecimal("99.00"));
        return g;
    }

    private Order pendingOrder(Long userId) {
        Order o = new Order();
        o.setOrderNo("ON123");
        o.setUserId(userId);
        o.setOrderStatus(0);
        o.setPayStatus(0);
        return o;
    }

    // 下单

    @Test
    void createSuccessPreDeductsAndBuildsOrder() {
        UserAddress addr = new UserAddress();
        addr.setUserId(USER_ID);
        when(addressMapper.selectById(anyLong())).thenReturn(addr);
        when(cartMapper.selectByUser(USER_ID)).thenReturn(List.of(cartItem(1L, GOODS_ID, 2)));
        when(goodsMapper.selectById(GOODS_ID)).thenReturn(onShelfGoods(10));
        when(goodsMapper.decrementStock(GOODS_ID, 2)).thenReturn(1);
        OrderItem createdItem = new OrderItem();
        createdItem.setGoodsId(GOODS_ID);
        createdItem.setGoodsCount(2);
        when(orderItemMapper.selectByOrderNo(anyString())).thenReturn(List.of(createdItem));

        String orderNo = orderService.create(USER_ID, List.of(1L), 7L, 1, "");

        assertNotNull(orderNo);
        // 下单即预扣库存
        verify(goodsMapper).decrementStock(GOODS_ID, 2);
        verify(orderMapper).insert((Order) any());
        verify(orderItemMapper).insertBatch(anyList());
        verify(cartMapper).deleteByIds(eq(USER_ID), anyList());
        // mqEnabled=false 走同步后置处理
        verify(orderMQSender, never()).sendOrderCreated(anyString(), anyLong());
        verify(goodsMapper).incrementSales(eq(GOODS_ID), anyInt());
    }

    @Test
    void createThrowsWhenStockNotEnough() {
        UserAddress addr = new UserAddress();
        addr.setUserId(USER_ID);
        when(addressMapper.selectById(anyLong())).thenReturn(addr);
        when(cartMapper.selectByUser(USER_ID)).thenReturn(List.of(cartItem(1L, GOODS_ID, 5)));
        when(goodsMapper.selectById(GOODS_ID)).thenReturn(onShelfGoods(10));
        // 预扣失败
        when(goodsMapper.decrementStock(GOODS_ID, 5)).thenReturn(0);

        BizException ex = assertThrows(BizException.class,
                () -> orderService.create(USER_ID, List.of(1L), 7L, 1, ""));
        assertEquals(ResultCode.STOCK_NOT_ENOUGH.getCode(), ex.getCode());
        verify(orderMapper, never()).insert((Order) any());
    }

    @Test
    void createThrowsWhenGoodsOffShelf() {
        UserAddress addr = new UserAddress();
        addr.setUserId(USER_ID);
        when(addressMapper.selectById(anyLong())).thenReturn(addr);
        when(cartMapper.selectByUser(USER_ID)).thenReturn(List.of(cartItem(1L, GOODS_ID, 1)));
        Goods off = onShelfGoods(10);
        off.setGoodsStatus(0);
        when(goodsMapper.selectById(GOODS_ID)).thenReturn(off);

        BizException ex = assertThrows(BizException.class,
                () -> orderService.create(USER_ID, List.of(1L), 7L, 1, ""));
        assertEquals(ResultCode.GOODS_NOT_EXIST.getCode(), ex.getCode());
    }

    @Test
    void createThrowsWhenAddressNotOwned() {
        UserAddress addr = new UserAddress();
        // 地址属于其他用户
        addr.setUserId(OTHER_USER);
        when(addressMapper.selectById(anyLong())).thenReturn(addr);

        BizException ex = assertThrows(BizException.class,
                () -> orderService.create(USER_ID, List.of(1L), 7L, 1, ""));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        verify(cartMapper, never()).selectByUser(anyLong());
    }

    // 支付

    @Test
    void paySuccess() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(pendingOrder(USER_ID));
        when(orderMapper.updateStatusCas("ON1", 0, 1, 1)).thenReturn(1);

        assertDoesNotThrow(() -> orderService.pay("ON1", USER_ID));
        verify(orderMapper).updateStatusCas("ON1", 0, 1, 1);
    }

    @Test
    void payRejectsDuplicate() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(pendingOrder(USER_ID));
        // CAS 未命中说明订单已是其他状态
        when(orderMapper.updateStatusCas("ON1", 0, 1, 1)).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> orderService.pay("ON1", USER_ID));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    @Test
    void payRejectsOtherUser() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(pendingOrder(OTHER_USER));

        BizException ex = assertThrows(BizException.class, () -> orderService.pay("ON1", USER_ID));
        assertEquals(ResultCode.PERMISSION_DENIED.getCode(), ex.getCode());
        verify(orderMapper, never()).updateStatusCas(any(), anyInt(), anyInt(), anyInt());
    }

    // 取消

    @Test
    void cancelRestoresStockAtomically() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(pendingOrder(USER_ID));
        when(orderMapper.updateStatusCas("ON1", 0, 4, 0)).thenReturn(1);
        OrderItem item = new OrderItem();
        item.setGoodsId(GOODS_ID);
        item.setGoodsCount(2);
        when(orderItemMapper.selectByOrderNo("ON1")).thenReturn(List.of(item));

        orderService.cancel("ON1", USER_ID);

        verify(orderMapper).updateStatusCas("ON1", 0, 4, 0);
        // 关单后回补预扣库存
        verify(goodsMapper).incrementStock(GOODS_ID, 2);
        verify(cacheService).delayDoubleDelete(anyString());
    }

    @Test
    void cancelRejectsNonPending() {
        Order paid = pendingOrder(USER_ID);
        // 非待支付状态
        paid.setOrderStatus(1);
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(paid);

        BizException ex = assertThrows(BizException.class, () -> orderService.cancel("ON1", USER_ID));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        verify(goodsMapper, never()).incrementStock(anyLong(), anyInt());
    }

    // 后台超时关单

    @Test
    void closeIfUnpaidRestoresStockWhenCasHit() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(pendingOrder(USER_ID));
        when(orderMapper.updateStatusCas("ON1", 0, 4, 0)).thenReturn(1);
        OrderItem item = new OrderItem();
        item.setGoodsId(GOODS_ID);
        item.setGoodsCount(3);
        when(orderItemMapper.selectByOrderNo("ON1")).thenReturn(List.of(item));

        orderService.closeIfUnpaid("ON1");

        // 超时关单同样需要回补库存
        verify(goodsMapper).incrementStock(GOODS_ID, 3);
    }

    @Test
    void closeIfUnpaidNoopWhenOrderMissing() {
        when(orderMapper.selectByOrderNo("ON1")).thenReturn(null);

        assertDoesNotThrow(() -> orderService.closeIfUnpaid("ON1"));
        verify(goodsMapper, never()).incrementStock(anyLong(), anyInt());
    }
}
