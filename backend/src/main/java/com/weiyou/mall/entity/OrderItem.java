package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细，商品信息在下单时快照，后续改价不影响历史订单。
 */
@Data
@TableName("weiyou_order_item")
public class OrderItem {
    @TableId
    private Long orderItemId;
    private String orderNo;
    private Long goodsId;
    /** 商品名称（快照） */
    private String goodsName;
    /** 商品主图（快照） */
    private String goodsCoverImg;
    /** 成交单价（快照） */
    private BigDecimal sellingPrice;
    private Integer goodsCount;
}
