package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 购物车条目，同一用户同一商品只占一行，重复加购累加数量。
 */
@Data
@TableName("weiyou_shopping_cart")
public class ShoppingCart {
    @TableId
    private Long cartItemId;
    private Long userId;
    private Long goodsId;
    private Integer goodsCount;
    private Date createTime;
}
