package com.weiyou.mall.search;

import lombok.Data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品搜索结果，包含当页商品、命中总数、分类聚合和实际使用的引擎。
 */
@Data
public class GoodsSearchResult {

    private List<GoodsSearchItem> items = new ArrayList<>();

    private long total;

    private int page;

    private int size;

    /** 分类聚合：categoryId(String) -> 命中数 */
    private Map<String, Long> categoryFacets = new HashMap<>();

    /** 实际数据源：elasticsearch 或 database（兜底） */
    private String engine;
}
