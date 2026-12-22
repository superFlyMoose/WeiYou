package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单主表，收货信息在下单时快照进来。
 */
@Data
@TableName("weiyou_order")
public class Order extends BaseEntity {
    @TableId
    private Long orderId;
    private String orderNo;
    private Long userId;
    private BigDecimal totalPrice;
    /** 支付状态：0 未付，1 已付 */
    private Integer payStatus;
    /** 订单状态：0 待支付 / 1 待发货 / 2 已发货 / 3 已完成 / 4 已关闭 */
    private Integer orderStatus;
    /** 支付方式：1 支付宝，2 微信 */
    private Integer payType;
    /** 收货人 */
    private String userName;
    private String userPhone;
    /** 收货地址，省市和详细地址拼好的一行 */
    private String address;
    /** 订单备注 */
    private String extraInfo;
}
