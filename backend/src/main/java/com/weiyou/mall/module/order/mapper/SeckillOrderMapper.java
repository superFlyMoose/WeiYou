package com.weiyou.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.SeckillOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 秒杀订单 Mapper，对应 weiyou_seckill_order 表。
 */
@Mapper
public interface SeckillOrderMapper extends BaseMapper<SeckillOrder> {

    /**
     * 按订单号查询秒杀订单。
     *
     * @param orderNo 秒杀订单号
     * @return 秒杀订单，不存在时返回 null
     */
    SeckillOrder selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 查询同一用户同一活动的订单，配合唯一索引兜住重复购买。
     *
     * @param userId     用户 id
     * @param activityId 活动 id
     * @return 秒杀订单，不存在时返回 null
     */
    SeckillOrder selectByUserActivity(@Param("userId") Long userId, @Param("activityId") Long activityId);

    /**
     * 直接修改订单状态，不做 CAS，供后台操作使用。
     *
     * @param orderNo 秒杀订单号
     * @param status  目标状态
     * @return 影响行数
     */
    int updateStatus(@Param("orderNo") String orderNo, @Param("status") Integer status);

    /**
     * 原子修改订单状态，where 条件带 fromStatus 做 CAS。
     *
     * 支付和关单都靠它保证并发下只生效一次。
     *
     * @param orderNo    秒杀订单号
     * @param fromStatus 期望的原状态
     * @param toStatus   目标状态
     * @return 影响行数，1 表示修改成功，0 表示状态已变化
     */
    int updateStatusCas(@Param("orderNo") String orderNo,
                        @Param("fromStatus") Integer fromStatus,
                        @Param("toStatus") Integer toStatus);

    /**
     * 查询超时未支付的秒杀订单，供调度兜底和死信关单扫描。
     *
     * @param timeoutMinutes 超时分钟数
     * @return 未支付订单列表
     */
    List<SeckillOrder> selectExpiredUnpaid(@Param("timeoutMinutes") int timeoutMinutes);
}
