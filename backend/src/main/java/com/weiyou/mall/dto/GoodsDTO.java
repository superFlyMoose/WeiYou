package com.weiyou.mall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 商品新增/更新入参。
 * 只放客户端能改的字段，商品 id、销量、时间这些由服务端维护。
 */
@Data
public class GoodsDTO {

    /** 更新时必填；新增时由数据库自增，客户端可不传 */
    private Long goodsId;

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 64, message = "商品名称过长")
    private String goodsName;

    @Size(max = 200, message = "商品简介过长")
    private String goodsIntro;

    @NotNull(message = "请选择商品分类")
    private Long goodsCategoryId;

    /** 主图地址 */
    private String goodsCoverImg;

    /** 轮播图，多张用逗号分隔 */
    private String goodsCarousel;

    @Size(max = 2000, message = "商品详情过长")
    private String goodsDetailContent;

    @DecimalMin(value = "0", inclusive = true, message = "原价不能为负")
    private BigDecimal originalPrice;

    @NotNull(message = "销售价格必填")
    @DecimalMin(value = "0.01", inclusive = true, message = "销售价格必须大于 0")
    private BigDecimal sellingPrice;

    @NotNull(message = "库存必填")
    @Min(value = 0, message = "库存不能为负")
    private Integer stockNum;

    @Size(max = 30, message = "标签过长")
    private String tag;

    /** 上架状态：0 下架，1 上架 */
    @Min(value = 0, message = "状态不合法")
    private Integer goodsStatus;
}
