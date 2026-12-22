package com.weiyou.mall.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 购物车列表项，带商品的名称、价格和库存。
 */
@Data
public class CartVO {
    private Long cartItemId;
    private Long goodsId;
    private String goodsName;
    private String goodsCoverImg;
    private BigDecimal sellingPrice;
    private Integer goodsCount;
    private Integer stockNum;
    /** 上架状态：0 下架，1 上架 */
    private Integer goodsStatus;
}
