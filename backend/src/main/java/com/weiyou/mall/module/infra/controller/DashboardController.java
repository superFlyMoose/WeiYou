package com.weiyou.mall.module.infra.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.module.infra.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 运营看板接口，提供总览、销售趋势、分类占比、订单状态和库存预警等统计数据。
 */
@RestController
@RequestMapping("/api/b/dashboard")
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.success(dashboardService.overview());
    }

    /** 最近 days 天的销售额走势，默认 7 天 */
    @GetMapping("/sales-trend")
    public Result<List<Map<String, Object>>> salesTrend(@RequestParam(defaultValue = "7") int days) {
        return Result.success(dashboardService.salesTrend(days));
    }

    @GetMapping("/category-share")
    public Result<List<Map<String, Object>>> categoryShare() {
        return Result.success(dashboardService.categoryShare());
    }

    @GetMapping("/order-status")
    public Result<List<Map<String, Object>>> orderStatus() {
        return Result.success(dashboardService.orderStatusDistribution());
    }

    /** 秒杀订单总数 */
    @GetMapping("/seckill")
    public Result<Long> seckill() {
        return Result.success(dashboardService.seckillParticipation());
    }

    /** 库存最少的 topN 个商品，默认 10 个 */
    @GetMapping("/low-stock")
    public Result<List<Map<String, Object>>> lowStock(@RequestParam(defaultValue = "10") int topN) {
        return Result.success(dashboardService.lowStockTopN(topN));
    }
}
