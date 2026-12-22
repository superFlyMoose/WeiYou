package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 商品评价。
 * 提交时先过敏感词规则，命中后按规则转审核或直接拦截。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("weiyou_comment")
public class Comment extends BaseEntity {

    @TableId
    private Long commentId;

    private Long goodsId;

    private Long userId;

    /** 评价人昵称，提交时取的快照 */
    private String userName;

    /** 关联订单号 */
    private String orderNo;

    /** 评价内容，入库前已做 XSS 净化 */
    private String content;

    /** 评分：1-5 */
    private Integer rating;

    /** 审核状态：0 待审核 / 1 通过 / 2 驳回 */
    private Integer status;
}
