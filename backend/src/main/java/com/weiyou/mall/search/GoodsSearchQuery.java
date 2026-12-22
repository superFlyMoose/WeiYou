package com.weiyou.mall.search;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 商品搜索请求参数（C 端 /api/c/goods/search 的查询条件）。
 * Spring MVC 会自动把同名 query param 绑定到这些字段。
 */
@Data
public class GoodsSearchQuery {

    /** 关键词：匹配商品名 / 简介 / 详情（ES 走分词；DB 兜底走 LIKE） */
    private String keyword;

    /** 分类过滤（可选） */
    private Long categoryId;

    /** 价格区间下限（可选） */
    private BigDecimal minPrice;

    /** 价格区间上限（可选） */
    private BigDecimal maxPrice;

    /** 排序方式：default(销量降序) / price_asc / price_desc / sales_desc / newest */
    private String sort = "default";

    /** 页码，从 1 开始 */
    private int page = 1;

    /** 每页条数 */
    private int size = 10;
}
