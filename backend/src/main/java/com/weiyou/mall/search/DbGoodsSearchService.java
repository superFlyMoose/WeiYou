package com.weiyou.mall.search;

import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.goods.service.CategoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 基于数据库 LIKE 的降级搜索实现。
 *
 * engine=db 或 ES 调用异常时由 {@link GoodsSearchFacade} 切到这里，
 * 返回结构与 ES 实现一致，只是没有分词、高亮，聚合也在内存里算。
 */
@Service
public class DbGoodsSearchService implements GoodsSearchService {

    private static final Logger log = LoggerFactory.getLogger(DbGoodsSearchService.class);

    /** 单页最大条数，与 ES 实现一致，防止大 size 拖垮内存分页 */
    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private GoodsMapper goodsMapper;
    @Autowired
    private CategoryService categoryService;

    @Override
    public GoodsSearchResult search(GoodsSearchQuery q) {
        // 没有关键词就取全部在售商品
        List<Goods> base;
        if (q.getKeyword() == null || q.getKeyword().isBlank()) {
            base = goodsMapper.selectAllOnSale();
        } else {
            base = goodsMapper.search(q.getKeyword().trim());
        }

        // 补上 categoryName，保证和 ES 返回的字段一致
        Map<Long, String> catMap = categoryService.all().stream()
                .collect(Collectors.toMap(GoodsCategory::getCategoryId, GoodsCategory::getCategoryName, (a, b) -> a));

        // 关键词已经由 SQL LIKE 处理，这里只过滤分类和价格
        final List<Goods> filtered = base.stream()
                .filter(g -> q.getCategoryId() == null || g.getGoodsCategoryId().equals(q.getCategoryId()))
                .filter(g -> q.getMinPrice() == null
                        || (g.getSellingPrice() != null && g.getSellingPrice().compareTo(q.getMinPrice()) >= 0))
                .filter(g -> q.getMaxPrice() == null
                        || (g.getSellingPrice() != null && g.getSellingPrice().compareTo(q.getMaxPrice()) <= 0))
                .collect(Collectors.toList());

        Comparator<Goods> comparator = resolveSort(q.getSort());
        filtered.sort(comparator);

        int page = Math.max(q.getPage(), 1);
        int size = Math.min(MAX_PAGE_SIZE, Math.max(q.getSize(), 1));
        int from = (page - 1) * size;
        int to = Math.min(from + size, filtered.size());
        List<Goods> pageItems = from >= filtered.size() ? List.of() : filtered.subList(from, to);

        GoodsSearchResult result = new GoodsSearchResult();
        result.setEngine("database");
        result.setPage(page);
        result.setSize(size);
        result.setTotal(filtered.size());
        // 兜底实现没有高亮，highlightName 直接用商品名
        result.setItems(pageItems.stream().map(g -> toItem(g, catMap.get(g.getGoodsCategoryId()))).collect(Collectors.toList()));

        // 聚合按过滤后的全量计数，不是当前页
        Map<String, Long> facets = new HashMap<>();
        for (Goods g : filtered) {
            if (g.getGoodsCategoryId() == null) {
                continue;
            }
            String key = String.valueOf(g.getGoodsCategoryId());
            facets.merge(key, 1L, Long::sum);
        }
        result.setCategoryFacets(facets);
        return result;
    }

    private Comparator<Goods> resolveSort(String sort) {
        if (sort == null) {
            return Comparator.comparing(Goods::getGoodsSales, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        return switch (sort) {
            case "price_asc" -> Comparator.comparing(Goods::getSellingPrice, Comparator.nullsLast(Comparator.naturalOrder()));
            case "price_desc" -> Comparator.comparing(Goods::getSellingPrice, Comparator.nullsLast(Comparator.reverseOrder()));
            case "sales_desc" -> Comparator.comparing(Goods::getGoodsSales, Comparator.nullsLast(Comparator.reverseOrder()));
            case "newest" -> Comparator.comparing(Goods::getCreateTime, Comparator.nullsLast(Comparator.reverseOrder()));
            default -> Comparator.comparing(Goods::getGoodsSales, Comparator.nullsLast(Comparator.reverseOrder()));
        };
    }

    private GoodsSearchItem toItem(Goods g, String categoryName) {
        GoodsSearchItem item = new GoodsSearchItem();
        item.setGoodsId(g.getGoodsId());
        item.setGoodsName(g.getGoodsName());
        item.setGoodsIntro(g.getGoodsIntro());
        item.setGoodsCategoryId(g.getGoodsCategoryId());
        item.setCategoryName(categoryName);
        item.setGoodsCoverImg(g.getGoodsCoverImg());
        item.setSellingPrice(g.getSellingPrice());
        item.setOriginalPrice(g.getOriginalPrice());
        item.setStockNum(g.getStockNum());
        item.setTag(g.getTag());
        item.setGoodsSales(g.getGoodsSales());
        item.setGoodsStatus(g.getGoodsStatus());
        item.setHighlightName(g.getGoodsName());
        return item;
    }

    @Override
    public void index(Goods goods) {
        // 兜底模式不需要维护索引
    }

    @Override
    public void indexAll(List<Goods> goodsList) {
        // 兜底模式不需要维护索引
    }

    @Override
    public void delete(Long goodsId) {
        // 兜底模式不需要维护索引
    }

    @Override
    public boolean available() {
        return true;
    }
}
