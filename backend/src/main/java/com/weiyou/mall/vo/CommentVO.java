package com.weiyou.mall.vo;

import lombok.Data;

import java.util.Date;

/**
 * 商品评价出参，不含 userId。
 */
@Data
public class CommentVO {

    private Long commentId;

    private Long goodsId;

    private String userName;

    private String content;

    /** 评分：1-5 */
    private Integer rating;

    private Date createTime;
}
