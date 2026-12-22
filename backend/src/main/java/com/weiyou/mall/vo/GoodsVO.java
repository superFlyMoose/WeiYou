package com.weiyou.mall.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 商品出参。
 * 字段和实体一致，但不直接返回实体，表结构变动不会透到接口上。
 */
@Data
public class GoodsVO {
    private Long goodsId;
    private String goodsName;
    private String goodsIntro;
    private Long goodsCategoryId;
    private String goodsCoverImg;
    private String goodsCarousel;
    private String goodsDetailContent;
    private BigDecimal originalPrice;
    private BigDecimal sellingPrice;
    private Integer stockNum;
    private String tag;
    private Integer goodsSales;
    /** 上架状态：0 下架，1 上架 */
    private Integer goodsStatus;
    private Date createTime;
}
