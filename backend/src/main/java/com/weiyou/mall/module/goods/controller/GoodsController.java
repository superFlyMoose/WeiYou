package com.weiyou.mall.module.goods.controller;

import com.weiyou.mall.annotation.Idempotent;
import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.search.GoodsSearchQuery;
import com.weiyou.mall.search.GoodsSearchResult;
import com.weiyou.mall.search.GoodsSearchService;
import com.weiyou.mall.module.goods.service.CategoryService;
import com.weiyou.mall.module.goods.service.GoodsService;
import com.weiyou.mall.vo.GoodsVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 商品接口（C 端），提供分类列表、搜索和商品详情。
 */
@RestController
@RequestMapping("/api/c/goods")
public class GoodsController {

    @Autowired
    private GoodsService goodsService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private GoodsSearchService goodsSearch;

    @GetMapping("/list")
    public Result<Map<String, Object>> list(@RequestParam(required = false) Long categoryId,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return Result.success(goodsService.listByCategory(categoryId, page, size));
    }

    /** 搜索接口限流 20 次/秒，挡住刷接口的流量，保护 ES 和 DB */
    @RateLimit(key = "goods:search", limit = 20, window = 1)
    @GetMapping("/search")
    public Result<GoodsSearchResult> search(GoodsSearchQuery query) {
        return Result.success(goodsSearch.search(query));
    }

    @GetMapping("/categories")
    public Result<List<GoodsCategory>> categories() {
        return Result.success(categoryService.all());
    }

    /**
     * 商品详情，按用户限流 30 次/秒防刷。
     * 读接口不加 @Idempotent，幂等令牌只用于写操作。
     */
    @RateLimit(key = "goods:detail", limit = 30, window = 1, perUser = true)
    @GetMapping("/detail/{goodsId}")
    public Result<GoodsVO> detail(@PathVariable Long goodsId) {
        Goods goods = goodsService.detail(goodsId);
        GoodsVO vo = new GoodsVO();
        BeanUtils.copyProperties(goods, vo);
        return Result.success(vo);
    }
}
