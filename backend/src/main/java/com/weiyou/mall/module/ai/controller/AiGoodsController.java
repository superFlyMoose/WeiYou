package com.weiyou.mall.module.ai.controller;

import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.search.GoodsSearchItem;
import com.weiyou.mall.module.ai.service.GoodsAiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * C 端 AI 接口，需登录，走 /api/** 鉴权。
 *
 * 浏览器的 EventSource 不能自定义请求头，流式接口的令牌只能用 ?token= 传，
 * 由 JwtAuthenticationFilter 统一从 Header、Query、Cookie 三处解析。
 */
@RestController
@Tag(name = "C端 AI 导购", description = "C端 AI 功能（需登录）：语义搜索 / RAG 流式导购。SSE 接口通过 ?token= 传递令牌")
@RequestMapping("/api/c/ai")
@RequiredArgsConstructor
public class AiGoodsController {

    private final GoodsAiService goodsAiService;

    /**
     * 语义搜索，按意图词召回商品并按相关性排序。
     *
     * 每次查询都要做一次 embedding 加向量检索，按用户限流，防止被刷把 Ollama 和 Redis 打满。
     */
    @RateLimit(key = "ai:semantic-search", limit = 20, window = 60, perUser = true,
            message = "搜索太频繁了，请稍后再试")
    @Operation(summary = "语义搜索", description = "理解意图词（如“送礼”“学生党”）做向量召回并排序返回；按用户维度限流 20/60s")
    @GetMapping("/search")
    public Result<List<GoodsSearchItem>> semanticSearch(@Parameter(description = "自然语言查询，如“送闺蜜的生日礼物”") @RequestParam String q,
                                                        @Parameter(description = "返回条数，默认 5") @RequestParam(defaultValue = "5") int topK) {
        return Result.success(goodsAiService.semanticSearch(q, topK));
    }

    /**
     * RAG 导购，向量召回真实商品后由 LLM 流式作答，过程中可调工具查当前登录用户的购物车。
     *
     * 召回、生成、工具调用都在一次请求里，单次耗时以秒计，按用户限流，超限返回 1012 且不再触达大模型。
     */
    @RateLimit(key = "ai:guide-stream", limit = 10, window = 60, perUser = true,
            message = "导购助手有点忙，请稍后再问")
    @Operation(summary = "RAG 智能导购（SSE 流式）", description = "向量召回真实商品 + LLM 流式作答，可经工具查当前用户购物车。注意：EventSource 不能带 Authorization 头，须用 ?token= 传令牌")
    @GetMapping(value = "/guide/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> guideStream(@Parameter(description = "导购问题；令牌走 ?token= 查询参数（SSE 限制）") @RequestParam String q) {
        return goodsAiService.guideStream(q);
    }
}
