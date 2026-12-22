package com.weiyou.mall.module.order.service;
import com.weiyou.mall.module.infra.service.CacheService;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.vo.OrderVO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.BeanUtils;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.entity.OrderItem;
import com.weiyou.mall.entity.ShoppingCart;
import com.weiyou.mall.entity.UserAddress;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.order.mapper.OrderItemMapper;
import com.weiyou.mall.module.order.mapper.OrderMapper;
import com.weiyou.mall.module.user.mapper.ShoppingCartMapper;
import com.weiyou.mall.module.user.mapper.UserAddressMapper;
import com.weiyou.mall.module.order.service.mq.OrderMQSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单服务，负责下单、支付、取消、发货、确认收货和超时关单。
 *
 * 下单在事务里预扣库存，关单时再回补；MQ 开启时销量累加和延迟关单交给消费者，
 * 未开启时同步执行，由 OrderTimeoutScheduler 兜底关单。
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderItemMapper orderItemMapper;
    @Autowired
    private ShoppingCartMapper cartMapper;
    @Autowired
    private GoodsMapper goodsMapper;
    @Autowired
    private UserAddressMapper addressMapper;
    @Autowired
    private OrderMQSender orderMQSender;
    @Autowired
    private CacheService cacheService;
    @Autowired
    private OrderFlowService orderFlowService;

    /** 是否启用 RabbitMQ，true 走死信队列关单，false 走调度扫描 */
    @Value("${app.mq.enabled:true}")
    private boolean mqEnabled;
    /** 支付超时时限（分钟），需与 application.yml 里 app.order.timeout-minutes 一致 */
    @Value("${app.order.timeout-minutes:30}")
    private int timeoutMinutes;

    /**
     * 下单：校验地址和商品后预扣库存、写订单和明细，返回订单号。
     */
    @Transactional(rollbackFor = Exception.class)
    public String create(Long userId, List<Long> cartItemIds, Long addressId, Integer payType, String extraInfo) {
        UserAddress addr = addressMapper.selectById(addressId);
        if (addr == null || !addr.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PARAM_ERROR, "收货地址不存在");
        }
        List<ShoppingCart> carts = cartMapper.selectByUser(userId).stream()
                .filter(c -> cartItemIds.contains(c.getCartItemId()))
                .collect(Collectors.toList());
        if (carts.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "购物车为空");
        }

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();
        for (ShoppingCart c : carts) {
            Goods g = goodsMapper.selectById(c.getGoodsId());
            if (g == null || g.getGoodsStatus() != 1) {
                throw new BizException(ResultCode.GOODS_NOT_EXIST);
            }
            if (g.getStockNum() < c.getGoodsCount()) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            // 下单即预扣库存，扣减失败直接抛异常，事务会把已扣的其他商品还原
            int decreased = goodsMapper.decrementStock(c.getGoodsId(), c.getGoodsCount());
            if (decreased == 0) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            // 库存已变，不清缓存前端还会显示旧库存
            cacheService.delayDoubleDelete(RedisKeys.goodsDetail(c.getGoodsId()));
            total = total.add(g.getSellingPrice().multiply(BigDecimal.valueOf(c.getGoodsCount())));
            OrderItem item = new OrderItem();
            item.setGoodsId(g.getGoodsId());
            item.setGoodsName(g.getGoodsName());
            item.setGoodsCoverImg(g.getGoodsCoverImg());
            item.setSellingPrice(g.getSellingPrice());
            item.setGoodsCount(c.getGoodsCount());
            items.add(item);
        }

        String orderNo = genOrderNo(userId);
        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setTotalPrice(total);
        order.setPayStatus(0);
        order.setOrderStatus(0);
        order.setPayType(payType == null ? 1 : payType);
        order.setUserName(addr.getUserName());
        order.setUserPhone(addr.getUserPhone());
        order.setAddress(addr.getProvinceName() + " " + addr.getCityName() + " " + addr.getDetailAddress());
        order.setExtraInfo(extraInfo == null ? "" : extraInfo);
        orderMapper.insert(order);
        orderFlowService.record(orderNo, "CREATE", "创建订单", String.valueOf(userId), "USER", null);

        for (OrderItem item : items) {
            item.setOrderNo(orderNo);
        }
        orderItemMapper.insertBatch(items);
        cartMapper.deleteByIds(userId, cartItemIds);

        // 事务提交后再发 MQ，否则消费者可能比订单先到库；没开 MQ 就直接同步做后置处理
        if (mqEnabled) {
            String no = orderNo;
            Long uid = userId;
            int minutes = timeoutMinutes;
            TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            orderMQSender.sendOrderCreated(no, uid);
                            orderMQSender.sendOrderCloseDelay(no, (long) minutes * 60_000L);
                        }
                    });
        } else {
            postOrderCreated(orderNo);
        }
        return orderNo;
    }

    /** 下单后的后置处理：累加商品销量并清掉商品详情缓存 */
    public void postOrderCreated(String orderNo) {
        List<OrderItem> items = orderItemMapper.selectByOrderNo(orderNo);
        for (OrderItem it : items) {
            goodsMapper.incrementSales(it.getGoodsId(), it.getGoodsCount());
            cacheService.delayDoubleDelete(RedisKeys.goodsDetail(it.getGoodsId()));
        }
    }

    /**
     * 关闭仍未支付的订单，超时关单和用户取消共用，关单成功时回补下单预扣的库存。
     * 回补与关单在同一事务里，任一商品回补失败整体回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public void closeIfUnpaid(String orderNo) {
        Order o = orderMapper.selectByOrderNo(orderNo);
        if (o == null) {
            return;
        }
        // CAS 只让状态仍为待支付(0)的订单关一次，返回 0 说明已被别的线程关掉
        int affected = orderMapper.updateStatusCas(orderNo, 0, 4, 0);
        if (affected > 0) {
            // 真正关单才回补库存，避免重复回补
            for (OrderItem item : orderItemMapper.selectByOrderNo(orderNo)) {
                goodsMapper.incrementStock(item.getGoodsId(), item.getGoodsCount());
                cacheService.delayDoubleDelete(RedisKeys.goodsDetail(item.getGoodsId()));
            }
            log.info("[order] closed unpaid/expired orderNo={}", orderNo);
            orderFlowService.record(orderNo, "CLOSE", "超时关闭(库存回补)", "SYSTEM", "SYSTEM", null);
        }
    }

    private String genOrderNo(Long userId) {
        return System.currentTimeMillis() + "" + (userId % 10000);
    }

    /** 支付订单，库存已在下单时预扣，这里只做状态流转 */
    @Transactional(rollbackFor = Exception.class)
    public void pay(String orderNo, Long userId) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        // CAS 只允许一次 0 转 1，重复支付的请求受影响行数为 0
        int affected = orderMapper.updateStatusCas(orderNo, 0, 1, 1);
        if (affected == 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单状态不可支付");
        }
        orderFlowService.record(orderNo, "PAY", "支付订单", String.valueOf(userId), "USER", null);
    }

    /** 用户取消待支付订单，关单的同时回补下单预扣的库存 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String orderNo, Long userId) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        if (order.getOrderStatus() != 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单不可取消");
        }
        // 同样用 CAS 关单，重复点击只有一个请求能走到回补
        int affected = orderMapper.updateStatusCas(orderNo, 0, 4, 0);
        if (affected > 0) {
            for (OrderItem item : orderItemMapper.selectByOrderNo(orderNo)) {
                goodsMapper.incrementStock(item.getGoodsId(), item.getGoodsCount());
                cacheService.delayDoubleDelete(RedisKeys.goodsDetail(item.getGoodsId()));
            }
            orderFlowService.record(orderNo, "CANCEL", "取消订单", String.valueOf(userId), "USER", null);
            log.info("[order] user cancelled unpaid orderNo={}", orderNo);
        }
    }

    /** 后台发货：待发货(1) 改为待收货(2) */
    public void ship(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (order.getOrderStatus() != 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单不可发货");
        }
        orderMapper.updateStatus(orderNo, 2);
        orderFlowService.record(orderNo, "SHIP", "发货", "ADMIN", "ADMIN", null);
    }

    /** 确认收货：待收货(2) 改为已完成(3)，CAS 保证重复点击只生效一次 */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(String orderNo, Long userId) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        int affected = orderMapper.updateStatusCas(orderNo, 2, 3, 1);
        if (affected == 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "订单不可确认收货");
        }
        orderFlowService.record(orderNo, "CONFIRM", "确认收货", String.valueOf(userId), "USER", null);
    }

    /** 实体转 VO，出参不带 userId */
    private OrderVO toVO(Order order) {
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(order, vo);
        return vo;
    }

    /** 我的订单列表，orderStatus 为空时查全部 */
    public List<Order> list(Long userId, Integer orderStatus) {
        return orderMapper.selectByUser(userId, orderStatus);
    }

    /** 订单详情，校验归属后返回订单和明细 */
    public Map<String, Object> detail(String orderNo, Long userId) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        List<OrderItem> items = orderItemMapper.selectByOrderNo(orderNo);
        Map<String, Object> map = new HashMap<>();
        map.put("order", toVO(order));
        map.put("items", items);
        return map;
    }

    /** 管理端按订单号查询，不做归属校验 */
    public Map<String, Object> detail(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        List<OrderItem> items = orderItemMapper.selectByOrderNo(orderNo);
        Map<String, Object> map = new HashMap<>();
        map.put("order", order);
        map.put("items", items);
        return map;
    }

    /** 后台订单列表，可按状态过滤 */
    public List<Order> listForAdmin(Integer orderStatus) {
        return orderMapper.selectAllForAdmin(orderStatus);
    }

    /** 后台订单分页，可按 orderStatus 过滤，按创建时间倒序 */
    public IPage<Order> pageForAdmin(Page<Order> page, Integer orderStatus) {
        LambdaQueryWrapper<Order> w = new LambdaQueryWrapper<>();
        if (orderStatus != null) {
            w.eq(Order::getOrderStatus, orderStatus);
        }
        w.orderByDesc(Order::getCreateTime);
        return orderMapper.selectPage(page, w);
    }

    /** 我的页待办数量：待付款、待发货、待收货，待评价指已完成但还没写评价的订单 */
    public Map<String, Long> statusCount(Long userId) {
        Map<String, Object> row = orderMapper.selectStatusCount(userId);
        Map<String, Long> result = new HashMap<>(4);
        result.put("pendingPayment", toLong(row.get("pendingPayment")));
        result.put("pendingShip", toLong(row.get("pendingShip")));
        result.put("pendingReceive", toLong(row.get("pendingReceive")));
        result.put("pendingReview", toLong(row.get("pendingReview")));
        return result;
    }

    private Long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return 0L;
        }
    }
}
