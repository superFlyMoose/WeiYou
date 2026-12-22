package com.weiyou.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.OrderFlow;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单流转流水 Mapper，对应 weiyou_order_flow 表。
 */
@Mapper
public interface OrderFlowMapper extends BaseMapper<OrderFlow> {
}
