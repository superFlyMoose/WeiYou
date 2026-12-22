package com.weiyou.mall.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 商品评价提交入参。
 */
@Data
public class CommentDTO {

    @NotNull(message = "商品id不能为空")
    private Long goodsId;

    /** 关联订单号，可不填 */
    private String orderNo;

    @NotBlank(message = "评论内容不能为空")
    private String content;

    @NotNull(message = "评分不能为空")
    @Min(1)
    @Max(5)
    private Integer rating;
}
