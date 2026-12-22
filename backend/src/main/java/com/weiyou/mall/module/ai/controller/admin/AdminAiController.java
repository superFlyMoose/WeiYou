package com.weiyou.mall.module.ai.controller.admin;

import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.module.ai.service.GoodsAiService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * B 端（运营）AI 接口，敏感操作统一用 @PreAuthorize 限制 SUPER_ADMIN 角色。
 */
@RestController
@Tag(name = "B端 AI 管理", description = "B端（运营）AI 功能，敏感操作需 SUPER_ADMIN 角色")
@RequestMapping("/api/b/ai")
@RequiredArgsConstructor
public class AdminAiController {

    private final GoodsAiService goodsAiService;

    /** AIGC 商品文案生成：给定商品 ID，生成带货标题与卖点。 */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @RateLimit(key = "ai:copywriting", limit = 10, window = 60, perUser = true,
            message = "文案生成过于频繁，请稍后再试")
    @Operation(summary = "AIGC 商品文案生成", description = "生成带货标题与卖点，需 SUPER_ADMIN；限流 10/60s")
    @GetMapping("/copywriting")
    public Result<String> copywriting(@Parameter(description = "商品 ID") @RequestParam Long goodsId) {
        return Result.success(goodsAiService.generateCopywriting(goodsId));
    }

    /**
     * 全量重建商品向量索引，运营改价或批量上下架后用来刷新语义搜索和 RAG 召回。
     *
     * 会对所有在售商品重做 embedding，耗时且吃资源，限制 5 分钟 2 次；
     * 日常由商品增删改做增量同步，这个接口只作兜底。
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @RateLimit(key = "ai:index-rebuild", limit = 2, window = 300, perUser = true,
            message = "向量索引重建过于频繁，请 5 分钟后再试")
    @Operation(summary = "全量重建商品向量索引", description = "对全量在售商品重做 embedding，需 SUPER_ADMIN；严格限流 2/300s，日常由增删改自动增量同步")
    @PostMapping("/index/rebuild")
    public Result<Integer> rebuildIndex() {
        return Result.success(goodsAiService.rebuildIndex());
    }
}
