package com.weiyou.mall.module.ai.service;
import com.weiyou.mall.module.ai.service.ShoppingTools;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.search.GoodsSearchItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品相关的 AI 能力：语义搜索、RAG 导购、AIGC 文案。
 *
 * 语义搜索先走向量召回，再回查 DB 拿最新的价格和库存；RAG 导购把召回的商品拼成上下文，
 * 连同当前用户购物车（身份取自 SecurityContext）一起交给 LLM，用 SSE 流式返回；
 * 文案生成只给管理端用。向量库 @Lazy 注入，Redis Stack 不可用时接口返回结构化错误。
 */
@Service
public class GoodsAiService {

    private static final Logger log = LoggerFactory.getLogger(GoodsAiService.class);

    /** 向量库中的文档 ID 前缀，避免与其他业务文档混在同一个索引里。 */
    private static final String DOC_ID_PREFIX = "goods:";
    /** goodsStatus：1=在售（与 EsGoodsSearchService 的过滤口径一致）。 */
    private static final Integer ON_SALE = 1;

    private static final String RAG_SYSTEM = """
            你是 weiyou 商城的智能导购助手。请严格根据「已知商品信息」回答用户问题，不要编造不存在的商品、价格或活动。
            若已知信息不足以回答，就明确说明，并可以询问用户的预算、用途或偏好。
            涉及用户自身数据（如购物车）时，请调用可用工具查询，不要臆测。
            回答请简洁友好，控制在 200 字以内。
            """;

    private static final String COPY_SYSTEM = """
            你是资深电商文案策划。请为给定商品撰写一段有吸引力的带货文案。
            要求：突出卖点与适用场景；语气自然有感染力；不使用夸张绝对化用语（如“全网最低”“第一”）；
            输出 1 段标题 + 3 个卖点短句，总长度控制在 150 字以内，纯文本不要 Markdown。
            """;

    private final GoodsMapper goodsMapper;
    private final ChatClient chatClient;
    /** 购物车等用户侧工具（登录身份取自 SecurityContext，已绑定防越权）。 */
    private final ShoppingTools shoppingTools;

    /** 惰性注入：启动时不触碰 Redis Stack，首次调用 RAG/搜索时才实例化向量库。 */
    @Lazy
    @Autowired
    private VectorStore vectorStore;

    public GoodsAiService(GoodsMapper goodsMapper, ChatClient aiChatClient, ShoppingTools shoppingTools) {
        this.goodsMapper = goodsMapper;
        this.chatClient = aiChatClient;
        this.shoppingTools = shoppingTools;
    }

    /** 建立或更新单个商品的向量索引，下架商品从索引中删除，避免召回已下架商品。 */
    public void indexGoods(Goods goods) {
        if (goods == null || goods.getGoodsId() == null) {
            return;
        }
        if (!ON_SALE.equals(goods.getGoodsStatus())) {
            removeFromIndex(goods.getGoodsId());
            return;
        }
        try {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("goodsId", goods.getGoodsId());
            metadata.put("goodsStatus", goods.getGoodsStatus());
            vectorStore.add(List.of(new Document(DOC_ID_PREFIX + goods.getGoodsId(),
                    buildGoodsText(goods), metadata)));
        } catch (Exception e) {
            // 索引同步失败只告警，商品保存和上架照常成功
            log.warn("[ai] indexGoods failed, ensure Redis Stack(RediSearch) reachable: {}", e.getMessage());
        }
    }

    /** 从向量索引中删除指定商品。 */
    public void removeFromIndex(Long goodsId) {
        try {
            vectorStore.delete(List.of(DOC_ID_PREFIX + goodsId));
        } catch (Exception e) {
            log.warn("[ai] removeFromIndex failed, goodsId={}: {}", goodsId, e.getMessage());
        }
    }

    /** 全量重建向量索引，管理端手动触发，返回已索引的商品数。 */
    public int rebuildIndex() {
        try {
            List<Goods> goodsList = goodsMapper.selectList(
                    new LambdaQueryWrapper<Goods>().eq(Goods::getGoodsStatus, ON_SALE));
            List<Document> docs = new ArrayList<>();
            for (Goods g : goodsList) {
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("goodsId", g.getGoodsId());
                metadata.put("goodsStatus", g.getGoodsStatus());
                docs.add(new Document(DOC_ID_PREFIX + g.getGoodsId(), buildGoodsText(g), metadata));
            }
            if (!docs.isEmpty()) {
                vectorStore.add(docs);
            }
            return docs.size();
        } catch (Exception e) {
            // 重建失败只告警并返回 0，不中断运营操作
            log.warn("[ai] rebuildIndex failed, ensure Redis Stack(RediSearch) reachable: {}", e.getMessage());
            return 0;
        }
    }

    /** 拼接用于 embedding 的商品文本，语义字段都给上，召回质量更好。 */
    private String buildGoodsText(Goods g) {
        return "商品名称：" + g.getGoodsName()
                + "\n简介：" + (g.getGoodsIntro() == null ? "" : g.getGoodsIntro())
                + "\n标签：" + (g.getTag() == null ? "" : g.getTag())
                + "\n售价：" + g.getSellingPrice() + " 元";
    }

    /**
     * 语义搜索，向量召回后回查 DB，按相关性顺序返回。
     *
     * 回查 DB 才能拿到最新价格和库存；Redis Stack 不可用时降级为 MySQL LIKE 关键词匹配。
     */
    public List<GoodsSearchItem> semanticSearch(String query, int topK) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        // 先走向量召回，需要 Redis Stack 的 RediSearch
        try {
            List<Document> docs = vectorStore.similaritySearch(
                    SearchRequest.builder().query(query).topK(topK).build());
            List<Long> goodsIds = docs.stream()
                    .map(this::parseGoodsIdFromDoc)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            if (!goodsIds.isEmpty()) {
                Map<Long, Goods> goodsMap = goodsMapper.selectBatchIds(goodsIds).stream()
                        .collect(Collectors.toMap(Goods::getGoodsId, Function.identity(), (a, b) -> a));
                return goodsIds.stream()
                        .map(goodsMap::get)
                        .filter(Objects::nonNull)
                        .filter(g -> ON_SALE.equals(g.getGoodsStatus()))
                        .map(this::toSearchItem)
                        .toList();
            }
        } catch (Exception e) {
            log.warn("[ai] vectorStore unavailable, falling back to DB keyword search: {}", e.getMessage());
        }
        // 向量库不可用时按关键词 LIKE 兜底，保证接口还能出结果
        try {
            String kw = "%" + query + "%";
            return goodsMapper.selectList(
                    new LambdaQueryWrapper<Goods>()
                            .eq(Goods::getGoodsStatus, ON_SALE)
                            .and(w -> w.like(Goods::getGoodsName, kw)
                                    .or().like(Goods::getGoodsIntro, kw)
                                    .or().like(Goods::getTag, kw))
                            .last("LIMIT " + topK)
            ).stream().map(this::toSearchItem).toList();
        } catch (Exception e2) {
            log.warn("[ai] semanticSearch DB fallback also failed: {}", e2.getMessage());
            return List.of();
        }
    }

    /** 召回相关商品拼成上下文，让 LLM 流式作答。 */
    public Flux<String> guideStream(String question) {
        String context = recallContext(question, 4);
        // 购物车在请求线程里先查好：后续流式发射跑在 Reactor 线程上，拿不到 SecurityContext
        String cartContext = "";
        try {
            cartContext = shoppingTools.queryMyCart();
        } catch (BizException ignored) {
            // 未登录或非 C 端用户，购物车上下文留空，只按商品信息作答
        }
        String userPrompt = "已知商品信息：\n" + context
                + (cartContext.isEmpty() ? "" : "\n\n当前登录用户的购物车：" + cartContext)
                + "\n\n用户问题：" + question;
        return chatClient.prompt()
                .system(RAG_SYSTEM)
                .user(userPrompt)
                .stream()
                .content()
                .onErrorResume(e -> {
                    log.warn("[ai] guideStream LLM unavailable, returning context-based fallback: {}", e.getMessage());
                    // LLM 不可用时用召回结果拼一段回答，比直接返回错误友好
                    String fallback;
                    if (context.contains("暂无匹配商品")) {
                        fallback = "抱歉，我没有找到与「" + question + "」直接相关的商品。你可以试试换个关键词，比如描述具体用途或预算范围。";
                    } else {
                        fallback = "根据你的需求「" + question + "」，我为你找到了以下相关商品：\n\n" + context
                                + "\n\n💡 提示：AI 大模型当前未连接（需启动 Ollama），以上为关键词匹配推荐。启动 Ollama 后可获得更智能的个性化导购服务。";
                    }
                    return Flux.just(fallback);
                });
    }

    /** 召回 TopK 商品并拼成上下文文本。 */
    private String recallContext(String question, int topK) {
        List<GoodsSearchItem> items;
        try {
            items = semanticSearch(question, topK);
        } catch (Exception e) {
            // 召回失败不中断导购，LLM 会按系统提示说明信息不足
            log.warn("[ai] recallContext failed: {}", e.getMessage());
            items = List.of();
        }
        if (items.isEmpty()) {
            return "（暂无匹配商品）";
        }
        return items.stream()
                .map(g -> String.format("商品：%s，价格：%s 元，简介：%s",
                        g.getGoodsName(), g.getSellingPrice(), g.getGoodsIntro()))
                .collect(Collectors.joining("\n"));
    }

    /** 生成商品带货文案，商品不存在时抛业务异常。 */
    public String generateCopywriting(Long goodsId) {
        Goods goods = goodsMapper.selectById(goodsId);
        if (goods == null) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST);
        }
        try {
            return chatClient.prompt()
                    .system(COPY_SYSTEM)
                    .user("商品名称：" + goods.getGoodsName()
                            + "\n简介：" + Objects.toString(goods.getGoodsIntro(), "")
                            + "\n标签：" + Objects.toString(goods.getTag(), "")
                            + "\n售价：" + goods.getSellingPrice() + " 元")
                    .call()
                    .content();
        } catch (Exception e) {
            log.warn("[ai] generateCopywriting failed, ensure Ollama/DeepSeek reachable: {}", e.getMessage());
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
        }
    }

    private GoodsSearchItem toSearchItem(Goods g) {
        GoodsSearchItem item = new GoodsSearchItem();
        item.setGoodsId(g.getGoodsId());
        item.setGoodsName(g.getGoodsName());
        item.setGoodsIntro(g.getGoodsIntro());
        item.setGoodsCategoryId(g.getGoodsCategoryId());
        item.setGoodsCoverImg(g.getGoodsCoverImg());
        item.setSellingPrice(g.getSellingPrice());
        item.setOriginalPrice(g.getOriginalPrice());
        item.setStockNum(g.getStockNum());
        item.setTag(g.getTag());
        item.setGoodsSales(g.getGoodsSales());
        item.setGoodsStatus(g.getGoodsStatus());
        return item;
    }

    /**
     * 从文档 ID（goods:&lt;goodsId&gt;）解析商品 id，解析不出来再试 metadata。
     *
     * RedisVectorStore 没声明 metadataFields 时检索结果拿不到 metadata，
     * 只靠 metadata 会静默解析失败，所以以文档 ID 为准。
     */
    private Long parseGoodsIdFromDoc(Document doc) {
        String id = doc.getId();
        if (id != null && id.startsWith(DOC_ID_PREFIX)) {
            try {
                return Long.parseLong(id.substring(DOC_ID_PREFIX.length()));
            } catch (NumberFormatException ignored) {
                // 文档 ID 解析失败时回退到 metadata
            }
        }
        return parseGoodsId(doc.getMetadata().get("goodsId"));
    }

    /** 兼容 goodsId 在 Redis 往返后变成 String、Integer 或 Long 的情况，避免强转失败。 */
    private Long parseGoodsId(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(raw));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
