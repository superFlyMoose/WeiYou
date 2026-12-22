package com.weiyou.mall.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 订单出参，不含 userId。
 */
@Data
public class OrderVO {
    private Long orderId;
    private String orderNo;
    private BigDecimal totalPrice;
    /** 支付状态：0 未付，1 已付 */
    private Integer payStatus;
    /** 订单状态：0 待支付 / 1 待发货 / 2 已发货 / 3 已完成 / 4 已关闭 */
    private Integer orderStatus;
    /** 支付方式：1 支付宝，2 微信 */
    private Integer payType;
    private String userName;
    private String userPhone;
    private String address;
    private String extraInfo;
    private Date createTime;
    private Date updateTime;
}
