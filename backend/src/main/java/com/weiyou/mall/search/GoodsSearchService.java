package com.weiyou.mall.search;

import com.weiyou.mall.entity.Goods;

import java.util.List;

/**
 * 商品搜索服务。
 *
 * ES 实现提供分词、高亮和聚合，DB 实现用 LIKE 兜底，两者返回结构一致；
 * 由 {@link GoodsSearchFacade} 按配置选择实现，ES 异常时降级到 DB。
 */
public interface GoodsSearchService {

    /**
     * 按关键词和过滤条件搜索商品。
     *
     * @param query 搜索条件，包含关键词、分类、价格区间、分页和排序
     * @return 当页商品、命中总数、分类聚合及实际使用的引擎
     */
    GoodsSearchResult search(GoodsSearchQuery query);

    /**
     * 单条商品建索引或更新索引。
     *
     * @param goods 商品实体
     */
    void index(Goods goods);

    /**
     * 批量全量建索引，启动初始化和后台手动重建时调用。
     *
     * @param goodsList 商品列表
     */
    void indexAll(List<Goods> goodsList);

    /**
     * 删除商品索引文档。
     *
     * @param goodsId 商品 id
     */
    void delete(Long goodsId);

    /**
     * 引擎是否可用，ES 实现通过一次简单查询探测连通性。
     *
     * @return true 表示引擎可用
     */
    boolean available();
}
