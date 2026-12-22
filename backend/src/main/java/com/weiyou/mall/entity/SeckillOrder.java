package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 秒杀订单，与普通订单分开存，支付时才扣商品真实库存。
 */
@Data
@TableName("weiyou_seckill_order")
public class SeckillOrder {
    @TableId
    private Long id;
    private String orderNo;
    private Long userId;
    private Long activityId;
    private Long goodsId;
    /** 秒杀成交价 */
    private BigDecimal seckillPrice;
    /** 状态：0 未支付，1 已支付，4 已关闭 */
    private Integer status;
    private Date createTime;
}
