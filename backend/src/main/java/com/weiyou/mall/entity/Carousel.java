package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;

/**
 * 首页轮播图。
 */
@Data
@TableName("weiyou_carousel")
public class Carousel extends BaseEntity {
    @TableId
    private Long carouselId;
    private String carouselUrl;
    /** 点击跳转地址 */
    private String redirectUrl;
    /** 排序值，越小越靠前 */
    private Integer carouselRank;
}
