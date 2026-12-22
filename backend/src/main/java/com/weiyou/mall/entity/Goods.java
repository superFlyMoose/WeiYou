package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 商品主表。
 */
@Data
@TableName("weiyou_goods")
public class Goods extends BaseEntity {
    @TableId
    private Long goodsId;
    private String goodsName;
    private String goodsIntro;
    private Long goodsCategoryId;
    private String goodsCoverImg;
    /** 轮播图，多张用逗号分隔 */
    private String goodsCarousel;
    /** 商品详情（HTML） */
    private String goodsDetailContent;
    private BigDecimal originalPrice;
    private BigDecimal sellingPrice;
    private Integer stockNum;
    private String tag;
    /** 销量，下单后累加 */
    private Integer goodsSales;
    /** 上架状态：0 下架，1 上架 */
    private Integer goodsStatus;
}
