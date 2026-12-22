package com.weiyou.mall.runner;

import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.entity.es.GoodsDoc;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.goods.service.CategoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.document.Document;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;

import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 启动时按配置的分词器建 ES 商品索引，并把数据库商品全量同步进去。
 * ES 没装或没启动时只告警不阻断，搜索会降级到数据库。
 */
@Component
public class EsIndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EsIndexInitializer.class);

    @Value("${app.search.engine:es}")
    private String engine;

    /** ES 商品索引名，对应配置项 app.search.es-index */
    @Value("${app.search.es-index:weiyou_goods}")
    private String indexName;

    @Value("${app.search.chinese-analyzer:standard}")
    private String analyzer;

    /** ES 节点地址，只用来通过 HTTP 探测 IK 插件有没有装 */
    @Value("${spring.elasticsearch.uris:http://localhost:9200}")
    private List<String> esUris;

    @Autowired
    private ElasticsearchOperations operations;

    @Autowired
    private GoodsMapper goodsMapper;

    @Autowired
    private CategoryService categoryService;

    @Override
    public void run(ApplicationArguments args) {
        if (!"es".equalsIgnoreCase(engine)) {
            log.info("[es] engine=db，跳过 Elasticsearch 索引初始化");
            return;
        }
        try {
            // 配了 ik 但节点没装插件就回退 standard，否则 putMapping 直接失败，索引建出来是空 mapping
            String effectiveAnalyzer = analyzer;
            if (analyzer != null && analyzer.startsWith("ik") && !isIkPluginInstalled()) {
                log.warn("[es] 配置分词器={}，但节点未安装 analysis-ik 插件，自动回退 standard（中文按单字切分）。"
                        + "安装 IK（bin/elasticsearch-plugin install analysis-ik，版本须与 ES 一致）并删除索引 {} 后重启即可生效。",
                        analyzer, indexName);
                effectiveAnalyzer = "standard";
            }

            IndexOperations indexOps = operationIndexOps();
            if (!indexOps.exists()) {
                indexOps.create();
                Document mapping = Document.parse(buildMapping(effectiveAnalyzer));
                indexOps.putMapping(mapping);
                log.info("[es] 索引 {} 创建成功，分词器={}", indexName, effectiveAnalyzer);
            } else {
                log.info("[es] 索引 {} 已存在，跳过创建", indexName);
            }

            // 索引就绪后全量同步一次商品
            List<Goods> all = goodsMapper.selectAllForAdmin();
            Map<Long, String> catMap = categoryService.all().stream()
                    .collect(Collectors.toMap(GoodsCategory::getCategoryId, GoodsCategory::getCategoryName, (a, b) -> a));
            List<GoodsDoc> docs = all.stream()
                    .filter(g -> g.getGoodsId() != null)
                    .map(g -> GoodsDoc.from(g, catMap.get(g.getGoodsCategoryId())))
                    .collect(Collectors.toList());
            if (!docs.isEmpty()) {
                operationSave(docs);
                log.info("[es] 全量商品已同步到 ES，共 {} 条", docs.size());
            }
        } catch (Exception e) {
            log.error("[es] 索引初始化失败（ES 可能未安装/未启动），搜索将自动降级到数据库：{}", e.getMessage());
        }
    }

    private IndexOperations operationIndexOps() {
        return operations.indexOps(GoodsDoc.class);
    }

    /**
     * 请求 GET /_cat/plugins 看节点上有没有 analysis-ik，地址不通或超时都按未安装处理，保证启动不中断。
     */
    private boolean isIkPluginInstalled() {
        if (esUris == null || esUris.isEmpty()) {
            return false;
        }
        try {
            String baseUrl = esUris.get(0).replaceAll("/+$", "");
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/_cat/plugins?h=component&format=txt"))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> response = HttpClient.newBuilder()
                    // 强制直连：Windows 开了系统代理（如 Clash）时 JDK HttpClient 会走代理，探测请求会被拦掉
                    .proxy(ProxySelector.of(null))
                    .build()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return response.statusCode() == 200 && response.body() != null
                    && response.body().contains("analysis-ik");
        } catch (Exception e) {
            log.warn("[es] 探测 IK 插件失败，按未安装处理：{}", e.getMessage());
            return false;
        }
    }

    private void operationSave(List<GoodsDoc> docs) {
        operations.save(docs);
    }

    /** 按分词器生成字段 mapping JSON */
    private String buildMapping(String analyzer) {
        String searchAnalyzer = analyzer.startsWith("ik") ? "ik_smart" : analyzer;
        return "{"
                + "\"properties\":{"
                + "\"goodsId\":{\"type\":\"keyword\"},"
                + "\"goodsName\":{\"type\":\"text\",\"analyzer\":\"" + analyzer + "\",\"search_analyzer\":\"" + searchAnalyzer + "\"},"
                + "\"goodsIntro\":{\"type\":\"text\",\"analyzer\":\"" + analyzer + "\",\"search_analyzer\":\"" + searchAnalyzer + "\"},"
                + "\"goodsDetailContent\":{\"type\":\"text\",\"analyzer\":\"" + analyzer + "\",\"search_analyzer\":\"" + searchAnalyzer + "\"},"
                + "\"goodsCategoryId\":{\"type\":\"keyword\"},"
                + "\"categoryName\":{\"type\":\"keyword\"},"
                + "\"goodsCoverImg\":{\"type\":\"keyword\"},"
                + "\"sellingPrice\":{\"type\":\"double\"},"
                + "\"originalPrice\":{\"type\":\"double\"},"
                + "\"stockNum\":{\"type\":\"integer\"},"
                + "\"tag\":{\"type\":\"keyword\"},"
                + "\"goodsSales\":{\"type\":\"integer\"},"
                + "\"goodsStatus\":{\"type\":\"integer\"},"
                + "\"createTime\":{\"type\":\"date\"}"
                + "}}";
    }
}
