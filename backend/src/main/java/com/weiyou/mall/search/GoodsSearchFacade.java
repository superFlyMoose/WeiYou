package com.weiyou.mall.search;

import com.weiyou.mall.entity.Goods;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 商品搜索门面，对外统一入口。
 *
 * engine=db 时直接查库，engine=es 时先走 Elasticsearch，ES 不可用时降级到数据库。
 * 写索引失败只告警，不阻塞商品写库。
 */
@Service
@Primary
public class GoodsSearchFacade implements GoodsSearchService {

    private static final Logger log = LoggerFactory.getLogger(GoodsSearchFacade.class);

    @Autowired
    private EsGoodsSearchService esGoodsSearchService;

    @Autowired
    private DbGoodsSearchService dbGoodsSearchService;

    @Value("${app.search.engine:es}")
    private String engine;

    @Value("${app.search.fallback-to-db:true}")
    private boolean fallbackToDb;

    /** 按配置路由到 ES 或 DB，ES 异常且允许降级时改查数据库 */
    @Override
    public GoodsSearchResult search(GoodsSearchQuery query) {
        if ("db".equalsIgnoreCase(engine)) {
            return dbGoodsSearchService.search(query);
        }
        try {
            return esGoodsSearchService.search(query);
        } catch (Exception e) {
            if (fallbackToDb) {
                log.warn("[search] Elasticsearch 查询异常，降级到数据库：{}", e.getMessage());
                return dbGoodsSearchService.search(query);
            }
            throw e;
        }
    }

    @Override
    public void index(Goods goods) {
        if (!"es".equalsIgnoreCase(engine)) {
            return;
        }
        try {
            esGoodsSearchService.index(goods);
        } catch (Exception e) {
            log.warn("[search] ES 建索引失败（不影响主流程）：{}", e.getMessage());
        }
    }

    @Override
    public void indexAll(List<Goods> goodsList) {
        if (!"es".equalsIgnoreCase(engine)) {
            return;
        }
        try {
            esGoodsSearchService.indexAll(goodsList);
        } catch (Exception e) {
            log.warn("[search] ES 全量建索引失败（不影响主流程）：{}", e.getMessage());
        }
    }

    @Override
    public void delete(Long goodsId) {
        if (!"es".equalsIgnoreCase(engine)) {
            return;
        }
        try {
            esGoodsSearchService.delete(goodsId);
        } catch (Exception e) {
            log.warn("[search] ES 删除索引失败（不影响主流程）：{}", e.getMessage());
        }
    }

    @Override
    public boolean available() {
        if ("db".equalsIgnoreCase(engine)) {
            return dbGoodsSearchService.available();
        }
        return esGoodsSearchService.available();
    }
}
