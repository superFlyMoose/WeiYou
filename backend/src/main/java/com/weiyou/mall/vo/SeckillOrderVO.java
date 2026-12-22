package com.weiyou.mall.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 秒杀订单出参，不含 userId。
 */
@Data
public class SeckillOrderVO {
    private Long id;
    private String orderNo;
    private Long activityId;
    private Long goodsId;
    private BigDecimal seckillPrice;
    /** 状态：0 未支付，1 已支付，4 已关闭 */
    private Integer status;
    private Date createTime;
}
