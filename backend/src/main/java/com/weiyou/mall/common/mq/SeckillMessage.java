package com.weiyou.mall.common.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 秒杀消息，用于异步落库和超时关单。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillMessage implements Serializable {
    private String orderNo;
    private Long userId;
    private Long activityId;
    private Long goodsId;
    private BigDecimal seckillPrice;
}
