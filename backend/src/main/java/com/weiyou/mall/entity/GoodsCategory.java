package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 商品分类，最多三级。
 */
@Data
@TableName("weiyou_goods_category")
public class GoodsCategory {
    @TableId
    private Long categoryId;
    /** 层级：1 一级，2 二级，3 三级 */
    private Integer categoryLevel;
    /** 父分类 id，一级分类为 0 */
    private Long parentId;
    private String categoryName;
    /** 排序值，越小越靠前 */
    private Integer categoryRank;
    private Date createTime;
    private Date updateTime;
}
