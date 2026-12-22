package com.weiyou.mall.module.infra.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.order.mapper.OrderMapper;
import com.weiyou.mall.module.order.mapper.SeckillOrderMapper;
import com.weiyou.mall.module.user.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * B 端运营看板统计：聚合用户 / 商品 / 订单 / 销售额 / 分类占比 / 秒杀 / 库存预警。
 */
@Service
public class DashboardService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private GoodsMapper goodsMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    /** 总览数字：用户数、商品数、订单数、今日订单和销售额 */
    public Map<String, Object> overview() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("userCount", userMapper.selectCount(null));
        stats.put("goodsCount", goodsMapper.selectCount(null));
        stats.put("orderCount", orderMapper.selectCount(null));
        stats.put("todayOrderCount", orderMapper.selectCount(
                new LambdaQueryWrapper<Order>().ge(Order::getCreateTime, todayStart())));
        // 待发货是运营每天要处理的量
        stats.put("pendingShipCount", orderMapper.selectCount(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderStatus, 1)));
        BigDecimal totalSales = orderMapper.selectTotalSales();
        BigDecimal todaySales = orderMapper.selectTodaySales();
        stats.put("totalSales", totalSales != null ? totalSales : BigDecimal.ZERO);
        stats.put("todaySales", todaySales != null ? todaySales : BigDecimal.ZERO);
        return stats;
    }

    public List<Map<String, Object>> salesTrend(int days) {
        return orderMapper.selectSalesTrend(days);
    }

    public List<Map<String, Object>> categoryShare() {
        return goodsMapper.selectCategoryShare();
    }

    /** 订单状态分布（待支付/待发货/待收货/已完成/已关闭） */
    public List<Map<String, Object>> orderStatusDistribution() {
        return orderMapper.selectStatusDistribution();
    }

    public long seckillParticipation() {
        return seckillOrderMapper.selectCount(null);
    }

    public List<Map<String, Object>> lowStockTopN(int n) {
        return goodsMapper.selectLowStockTopN(n);
    }

    private Date todayStart() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }
}
