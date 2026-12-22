package com.weiyou.mall.search;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.entity.es.GoodsDoc;
import com.weiyou.mall.module.goods.mapper.GoodsCategoryMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.client.elc.NativeQueryBuilder;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.HighlightQuery;
import org.springframework.data.elasticsearch.core.query.highlight.Highlight;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightField;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightFieldParameters;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 基于 Elasticsearch 的商品搜索实现。
 *
 * 商品名、简介、详情走分词检索（装 IK 后按中文词切分），分类和价格走 filter；
 * 返回命中高亮和分类聚合。方法内部不吞 ES 异常，由 {@link GoodsSearchFacade} 决定降级。
 */
@Service
public class EsGoodsSearchService implements GoodsSearchService {

    private static final Logger log = LoggerFactory.getLogger(EsGoodsSearchService.class);

    /** 单页最大条数，挡掉 size=10000 这类把 ES 拖垮的请求 */
    private static final int MAX_PAGE_SIZE = 100;
    /** 分类聚合最多扫描的文档数，数据量大了应该改成 terms 聚合 */
    private static final int FACET_LIMIT = 1000;

    @Autowired
    private ElasticsearchOperations operations;

    /** 建索引时回填 categoryName，商品写路径的调用方不用自己组装 ES 文档 */
    @Autowired
    private GoodsCategoryMapper categoryMapper;

    @Override
    public GoodsSearchResult search(GoodsSearchQuery q) {
        int page = Math.max(q.getPage(), 1);
        int size = clampSize(q.getSize());

        // 关键词命中分类名时展开子孙分类，主查询和聚合共用这一份 id
        Set<Long> matchedCategoryIds = resolveCategoryIdsByKeyword(q.getKeyword());
        NativeQuery query = buildQuery(q, page, size, true, matchedCategoryIds);
        SearchHits<GoodsDoc> hits = operations.search(query, GoodsDoc.class);

        GoodsSearchResult result = new GoodsSearchResult();
        result.setEngine("elasticsearch");
        result.setPage(page);
        result.setSize(size);
        result.setTotal(hits.getTotalHits());

        List<GoodsSearchItem> items = new ArrayList<>();
        for (SearchHit<GoodsDoc> hit : hits.getSearchHits()) {
            GoodsDoc doc = hit.getContent();
            GoodsSearchItem item = toItem(doc);
            List<String> nameHl = hit.getHighlightField("goodsName");
            if (nameHl != null && !nameHl.isEmpty()) {
                item.setHighlightName(nameHl.get(0));
            }
            items.add(item);
        }
        result.setItems(items);

        // 聚合失败只影响筛选侧边栏，不影响主结果
        try {
            result.setCategoryFacets(buildCategoryFacets(q, matchedCategoryIds));
        } catch (Exception e) {
            log.warn("[es] category facet failed, skip: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 构建商品查询：关键词匹配商品名、简介和详情，关键词命中分类名时按分类低权重召回，
     * 状态、分类和价格走 filter 不参与打分。
     */
    private NativeQuery buildQuery(GoodsSearchQuery q, int page, int size, boolean highlight,
                                   Set<Long> matchedCategoryIds) {
        BoolQuery.Builder bool = buildFilterBool(q);
        String kw = q.getKeyword() == null ? null : q.getKeyword().trim();
        if (kw != null && !kw.isBlank()) {
            final String keyword = kw;
            // 不用 Criteria 的 or 链：它生成的 DSL 会让关键词条件失效，搜手机返回全部商品
            bool.must(m -> m.bool(k -> {
                k.should(s -> s.matchPhrase(mp -> mp.field("goodsName").query(keyword).boost(3.0f)))
                        .should(s -> s.matchPhrase(mp -> mp.field("goodsIntro").query(keyword).boost(2.0f)))
                        .should(s -> s.matchPhrase(mp -> mp.field("goodsDetailContent").query(keyword)))
                        .should(s -> s.multiMatch(mm -> mm
                                .query(keyword)
                                .fields("goodsName", "goodsIntro", "goodsDetailContent")
                                .operator(Operator.And)));
                // 分类名命中（含父分类展开子孙），低权重召回
                if (matchedCategoryIds != null && !matchedCategoryIds.isEmpty()) {
                    final List<FieldValue> catValues = matchedCategoryIds.stream()
                            .map(id -> FieldValue.of(fv -> fv.stringValue(String.valueOf(id))))
                            .collect(Collectors.toList());
                    k.should(s -> s.terms(t -> t.field("goodsCategoryId")
                            .terms(tv -> tv.value(catValues))
                            .boost(0.5f)));
                }
                return k.minimumShouldMatch("1");
            }));
        }

        NativeQueryBuilder builder = NativeQuery.builder()
                .withQuery(bool.build()._toQuery())
                .withPageable(PageRequest.of(page - 1, size))
                .withSort(resolveSort(q.getSort()));

        if (highlight) {
            HighlightFieldParameters hlParams = HighlightFieldParameters.builder()
                    .withPreTags("<em class=\"hl\">")
                    .withPostTags("</em>")
                    .build();
            Highlight hl = new Highlight(List.of(
                    new HighlightField("goodsName", hlParams),
                    new HighlightField("goodsIntro", hlParams)
            ));
            builder.withHighlightQuery(new HighlightQuery(hl, GoodsDoc.class));
        }
        return builder.build();
    }

    /** 公共过滤条件：仅上架 + 分类 + 价格区间（filter 上下文）。 */
    private BoolQuery.Builder buildFilterBool(GoodsSearchQuery q) {
        BoolQuery.Builder bool = new BoolQuery.Builder();
        bool.filter(f -> f.term(t -> t.field("goodsStatus").value(v -> v.longValue(1))));
        if (q.getCategoryId() != null) {
            // goodsCategoryId 映射为 keyword，索引值为字符串形式的数字
            bool.filter(f -> f.term(t -> t.field("goodsCategoryId")
                    .value(v -> v.stringValue(String.valueOf(q.getCategoryId())))));
        }
        if (q.getMinPrice() != null) {
            bool.filter(f -> f.range(r -> r.number(n -> n.field("sellingPrice")
                    .gte(q.getMinPrice().doubleValue()))));
        }
        if (q.getMaxPrice() != null) {
            bool.filter(f -> f.range(r -> r.number(n -> n.field("sellingPrice")
                    .lte(q.getMaxPrice().doubleValue()))));
        }
        return bool;
    }

    private SortOptions resolveSort(String sort) {
        String field;
        SortOrder order;
        if (sort == null) {
            field = "goodsSales";
            order = SortOrder.Desc;
        } else {
            switch (sort) {
                case "price_asc" -> { field = "sellingPrice"; order = SortOrder.Asc; }
                case "price_desc" -> { field = "sellingPrice"; order = SortOrder.Desc; }
                case "newest" -> { field = "createTime"; order = SortOrder.Desc; }
                // default / sales_desc 均为销量降序
                default -> { field = "goodsSales"; order = SortOrder.Desc; }
            }
        }
        final String f = field;
        final SortOrder o = order;
        return SortOptions.of(s -> s.field(sf -> sf.field(f).order(o)));
    }

    /** 取前 FACET_LIMIT 条命中在内存里按分类计数，数据量大时应改成 terms 聚合 */
    private Map<String, Long> buildCategoryFacets(GoodsSearchQuery q, Set<Long> matchedCategoryIds) {
        NativeQuery facetQuery = buildQuery(q, 1, FACET_LIMIT, false, matchedCategoryIds);
        SearchHits<GoodsDoc> hits = operations.search(facetQuery, GoodsDoc.class);
        Map<String, Long> facets = new HashMap<>();
        for (SearchHit<GoodsDoc> hit : hits.getSearchHits()) {
            GoodsDoc doc = hit.getContent();
            if (doc.getGoodsCategoryId() == null) {
                continue;
            }
            String key = String.valueOf(doc.getGoodsCategoryId());
            facets.merge(key, 1L, Long::sum);
        }
        return facets;
    }

    private int clampSize(int size) {
        return Math.min(MAX_PAGE_SIZE, Math.max(size, 1));
    }

    private GoodsSearchItem toItem(GoodsDoc doc) {
        GoodsSearchItem item = new GoodsSearchItem();
        item.setGoodsId(doc.getGoodsId());
        item.setGoodsName(doc.getGoodsName());
        item.setGoodsIntro(doc.getGoodsIntro());
        item.setGoodsCategoryId(doc.getGoodsCategoryId());
        item.setCategoryName(doc.getCategoryName());
        item.setGoodsCoverImg(doc.getGoodsCoverImg());
        item.setSellingPrice(doc.getSellingPrice());
        item.setOriginalPrice(doc.getOriginalPrice());
        item.setStockNum(doc.getStockNum());
        item.setTag(doc.getTag());
        item.setGoodsSales(doc.getGoodsSales());
        item.setGoodsStatus(doc.getGoodsStatus());
        item.setHighlightName(doc.getGoodsName());
        return item;
    }

    @Override
    public void index(Goods goods) {
        if (goods == null || goods.getGoodsId() == null) {
            return;
        }
        operations.save(GoodsDoc.from(goods, resolveCategoryName(goods.getGoodsCategoryId())));
    }

    @Override
    public void indexAll(List<Goods> goodsList) {
        if (goodsList == null || goodsList.isEmpty()) {
            return;
        }
        // 批量写减少网络往返，分类名一次查全表，避免逐条查库
        Map<Long, String> catMap = loadCategoryMap();
        List<GoodsDoc> docs = goodsList.stream()
                .filter(g -> g.getGoodsId() != null)
                .map(g -> GoodsDoc.from(g, catMap.get(g.getGoodsCategoryId())))
                .collect(Collectors.toList());
        operations.save(docs);
    }

    /** 查分类名，出错返回 null；分类名只用于展示和分类召回，不能阻断写库 */
    private String resolveCategoryName(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        try {
            GoodsCategory category = categoryMapper.selectById(categoryId);
            return category == null ? null : category.getCategoryName();
        } catch (Exception e) {
            log.warn("[es] resolveCategoryName failed, categoryId={}: {}", categoryId, e.getMessage());
            return null;
        }
    }

    private Map<Long, String> loadCategoryMap() {
        try {
            return categoryMapper.selectAll().stream()
                    .collect(Collectors.toMap(GoodsCategory::getCategoryId, GoodsCategory::getCategoryName, (a, b) -> a));
        } catch (Exception e) {
            log.warn("[es] loadCategoryMap failed, docs will be indexed without categoryName: {}", e.getMessage());
            return Map.of();
        }
    }

    /**
     * 关键词命中分类名时，返回命中分类及其全部子孙分类的 id。
     *
     * 商品只挂在叶子分类上，搜一级分类名（如数码）时需要展开成子孙分类才能召回；
     * 分类表很小，直接全量读入内存建树，查询出错时返回空集合。
     */
    private Set<Long> resolveCategoryIdsByKeyword(String keyword) {
        String kw = keyword == null ? null : keyword.trim();
        if (kw == null || kw.isBlank()) {
            return Set.of();
        }
        try {
            List<GoodsCategory> all = categoryMapper.selectAll();
            Map<Long, List<Long>> childrenMap = all.stream()
                    .filter(c -> c.getParentId() != null && c.getParentId() != 0L && c.getCategoryId() != null)
                    .collect(Collectors.groupingBy(GoodsCategory::getParentId,
                            Collectors.mapping(GoodsCategory::getCategoryId, Collectors.toList())));

            Set<Long> matched = new HashSet<>();
            Deque<Long> stack = new ArrayDeque<>();
            for (GoodsCategory c : all) {
                if (c.getCategoryId() != null && c.getCategoryName() != null
                        && c.getCategoryName().contains(kw) && matched.add(c.getCategoryId())) {
                    stack.push(c.getCategoryId());
                }
            }
            while (!stack.isEmpty()) {
                Long id = stack.pop();
                for (Long childId : childrenMap.getOrDefault(id, List.of())) {
                    if (matched.add(childId)) {
                        stack.push(childId);
                    }
                }
            }
            return matched;
        } catch (Exception e) {
            log.warn("[es] resolveCategoryIdsByKeyword failed, keyword={}: {}", kw, e.getMessage());
            return Set.of();
        }
    }

    @Override
    public void delete(Long goodsId) {
        if (goodsId == null) {
            return;
        }
        try {
            operations.delete(goodsId.toString(), GoodsDoc.class);
        } catch (Exception e) {
            log.warn("[es] delete doc failed, goodsId={}: {}", goodsId, e.getMessage());
        }
    }

    @Override
    public boolean available() {
        try {
            NativeQuery probe = NativeQuery.builder()
                    .withQuery(Query.of(q -> q.term(t -> t.field("goodsStatus").value(v -> v.longValue(1)))))
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            operations.search(probe, GoodsDoc.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
