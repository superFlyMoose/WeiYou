package com.weiyou.mall.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 商品分类新增/更新入参。
 */
@Data
public class GoodsCategoryDTO {

    /** 更新时必填；新增时由数据库自增，客户端可不传 */
    private Long categoryId;

    /** 层级：1 一级，2 二级，3 三级 */
    @NotNull(message = "分类层级必填")
    @Min(value = 1, message = "分类层级不合法")
    @Max(value = 3, message = "分类层级不合法")
    private Integer categoryLevel;

    /** 父分类 id，一级分类为 0 */
    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 30, message = "分类名称过长")
    private String categoryName;

    /** 排序值，越小越靠前 */
    @Min(value = 0, message = "排序值不能为负")
    private Integer categoryRank;
}
