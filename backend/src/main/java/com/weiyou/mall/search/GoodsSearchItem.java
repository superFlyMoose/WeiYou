package com.weiyou.mall.search;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 搜索结果中的单个商品条目。
 *
 * highlightName 是命中关键词的高亮片段，ES 返回带 em 标签，DB 兜底时等于商品名。
 */
@Data
public class GoodsSearchItem {

    private Long goodsId;
    private String goodsName;
    private String goodsIntro;
    private Long goodsCategoryId;
    private String categoryName;
    private String goodsCoverImg;
    private BigDecimal sellingPrice;
    private BigDecimal originalPrice;
    private Integer stockNum;
    private String tag;
    private Integer goodsSales;
    private Integer goodsStatus;

    /** 高亮后的商品名（含 em 高亮标签），前端直接渲染即可 */
    private String highlightName;
}
