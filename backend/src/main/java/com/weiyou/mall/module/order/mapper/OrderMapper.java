package com.weiyou.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 订单 Mapper，包含用户查询、后台列表和运营看板统计。
 */
public interface OrderMapper extends BaseMapper<Order> {

    /**
     * 按订单号查询订单。
     *
     * @param orderNo 订单号
     * @return 订单，不存在时返回 null
     */
    Order selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 查询用户的订单列表。
     *
     * @param userId      用户 id
     * @param orderStatus 订单状态，为空时查全部
     * @return 订单列表
     */
    List<Order> selectByUser(@Param("userId") Long userId, @Param("orderStatus") Integer orderStatus);

    /**
     * 查询后台订单列表。
     *
     * @param orderStatus 订单状态，为空时查全部
     * @return 订单列表
     */
    List<Order> selectAllForAdmin(@Param("orderStatus") Integer orderStatus);

    /**
     * 查询超过指定分钟数仍未支付的订单，供超时关单调度使用。
     *
     * @param minutes 超时分钟数
     * @return 未支付订单列表
     */
    List<Order> selectExpiredUnpaid(@Param("minutes") int minutes);

    /**
     * 直接修改订单状态，不做 CAS，供后台操作使用。
     *
     * @param orderNo     订单号
     * @param orderStatus 目标状态
     * @return 影响行数
     */
    int updateStatus(@Param("orderNo") String orderNo, @Param("orderStatus") Integer orderStatus);

    /**
     * 原子修改订单状态，where 条件带 fromStatus 做 CAS。
     *
     * 支付用它保证并发下只有一个请求能把待支付改成已支付。
     *
     * @param orderNo     订单号
     * @param fromStatus  期望的原状态
     * @param toStatus    目标状态
     * @param payStatus   目标支付状态
     * @return 影响行数，1 表示修改成功，0 表示订单状态已变化
     */
    int updateStatusCas(@Param("orderNo") String orderNo,
                        @Param("fromStatus") Integer fromStatus,
                        @Param("toStatus") Integer toStatus,
                        @Param("payStatus") Integer payStatus);

    /**
     * 运营看板：近 N 天每日销售额与订单数，仅统计已支付订单。
     *
     * @param days 统计天数
     * @return 日期、销售额和订单数的聚合结果
     */
    @Select("SELECT DATE(create_time) AS date, COALESCE(SUM(total_price),0) AS sales, COUNT(*) AS orderCount " +
            "FROM weiyou_order WHERE pay_status = 1 AND is_deleted = 0 " +
            "AND create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY) " +
            "GROUP BY DATE(create_time) ORDER BY date")
    List<Map<String, Object>> selectSalesTrend(@Param("days") int days);

    /**
     * 运营看板：累计销售额，仅统计已支付订单。
     *
     * @return 累计销售额
     */
    @Select("SELECT COALESCE(SUM(total_price),0) FROM weiyou_order WHERE pay_status = 1 AND is_deleted = 0")
    BigDecimal selectTotalSales();

    /**
     * 运营看板：今日销售额，仅统计已支付订单。
     *
     * @return 今日销售额
     */
    @Select("SELECT COALESCE(SUM(total_price),0) FROM weiyou_order WHERE pay_status = 1 AND is_deleted = 0 " +
            "AND DATE(create_time) = CURDATE()")
    BigDecimal selectTodaySales();

    /**
     * 运营看板：各订单状态的订单数量。
     *
     * @return 状态和数量的聚合结果
     */
    @Select("SELECT order_status AS orderStatus, COUNT(*) AS cnt FROM weiyou_order " +
            "WHERE is_deleted = 0 GROUP BY order_status ORDER BY order_status")
    List<Map<String, Object>> selectStatusDistribution();

    /**
     * 我的页待办角标统计：待付款、待发货、待收货和待评价数量。
     *
     * 待评价指已完成(3) 且 weiyou_comment 里还没有对应评价的订单。
     *
     * @param userId 用户 id
     * @return 各待办状态的统计结果
     */
    @Select("SELECT " +
            "  (SELECT COUNT(*) FROM weiyou_order WHERE is_deleted = 0 AND user_id = #{userId} AND order_status = 0) AS pendingPayment, " +
            "  (SELECT COUNT(*) FROM weiyou_order WHERE is_deleted = 0 AND user_id = #{userId} AND order_status = 1) AS pendingShip, " +
            "  (SELECT COUNT(*) FROM weiyou_order WHERE is_deleted = 0 AND user_id = #{userId} AND order_status = 2) AS pendingReceive, " +
            "  (SELECT COUNT(*) FROM weiyou_order o WHERE o.is_deleted = 0 AND o.user_id = #{userId} AND o.order_status = 3 " +
            "     AND NOT EXISTS (SELECT 1 FROM weiyou_comment c WHERE c.order_no = o.order_no)) AS pendingReview " +
            "FROM DUAL")
    Map<String, Object> selectStatusCount(@Param("userId") Long userId);
}
