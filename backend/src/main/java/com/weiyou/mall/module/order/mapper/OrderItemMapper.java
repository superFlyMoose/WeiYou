package com.weiyou.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.OrderItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单明细 Mapper，对应 weiyou_order_item 表。
 */
public interface OrderItemMapper extends BaseMapper<OrderItem> {

    /**
     * 批量写入订单明细。
     *
     * @param items 订单明细列表
     * @return 影响行数
     */
    int insertBatch(@Param("items") List<OrderItem> items);

    /**
     * 查询某订单的全部明细。
     *
     * @param orderNo 订单号
     * @return 订单明细列表
     */
    List<OrderItem> selectByOrderNo(@Param("orderNo") String orderNo);
}
