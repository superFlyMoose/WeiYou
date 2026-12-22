package com.weiyou.mall.module.ai.controller;

import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.module.ai.service.AiService;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 基础接口，免登录，用来验证大模型和向量库是否接通。
 *
 * 提供对话、写入向量库、向量检索三个接口，线上环境应当关闭或加网关鉴权。
 */
@RestController
@Tag(name = "AI 开放接口", description = "AI 能力验证接口（免登录）：纯对话 / 向量写入 / 语义检索")
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    @Autowired
    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    // 三个接口都免登录且直连大模型，必须做接口级限流，否则谁都能白用算力、把 Ollama 打满

    @RateLimit(key = "ai:demo-chat", limit = 10, window = 60,
            message = "演示接口请求过于频繁，请稍后再试")
    @Operation(summary = "AI 纯对话", description = "直连大模型（Ollama 本地 / DeepSeek 云端）的问答，免登录，限流 10/60s")
    @GetMapping("/chat")
    public Result<String> chat(@Parameter(description = "用户提问内容") @RequestParam String q) {
        return Result.success(aiService.chat(q));
    }

    @RateLimit(key = "ai:demo-ingest", limit = 20, window = 60)
    @Operation(summary = "写入向量库（RAG 建库）", description = "将文本写入 Redis Stack 向量索引，body: {id, text, meta?}；限流 20/60s")
    @PostMapping("/ingest")
    public Result<Void> ingest(@RequestBody Map<String, Object> body) {
        String id = (String) body.get("id");
        String text = (String) body.get("text");
        Object meta = body.get("meta");
        Map<String, Object> metadata = meta instanceof Map ? (Map<String, Object>) meta : Map.of();
        aiService.ingest(id, text, metadata);
        return Result.success();
    }

    @RateLimit(key = "ai:demo-search", limit = 20, window = 60)
    @Operation(summary = "向量语义检索", description = "基于向量的相似度 TopK 召回，限流 20/60s")
    @GetMapping("/search")
    public Result<List<Map<String, Object>>> search(@Parameter(description = "检索 query") @RequestParam String q,
                                                     @Parameter(description = "返回条数，默认 3") @RequestParam(defaultValue = "3") int topK) {
        return Result.success(aiService.search(q, topK).stream()
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", d.getId());
                    m.put("text", d.getText());
                    m.put("metadata", d.getMetadata());
                    m.put("score", d.getScore());
                    return m;
                })
                .collect(Collectors.toList()));
    }
}
