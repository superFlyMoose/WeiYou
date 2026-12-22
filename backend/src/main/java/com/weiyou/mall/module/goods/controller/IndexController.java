package com.weiyou.mall.module.goods.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Carousel;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.vo.GoodsVO;
import org.springframework.beans.BeanUtils;
import com.weiyou.mall.module.goods.service.CarouselService;
import com.weiyou.mall.module.goods.service.CategoryService;
import com.weiyou.mall.module.goods.service.GoodsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 首页接口（C 端），提供轮播图、一级分类和推荐商品。
 */
@RestController
@RequestMapping("/api/c/index")
public class IndexController {

    @Autowired
    private CarouselService carouselService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private GoodsService goodsService;

    @GetMapping("/carousels")
    public Result<List<Carousel>> carousels() {
        return Result.success(carouselService.list());
    }

    @GetMapping("/categories")
    public Result<List<GoodsCategory>> categories() {
        return Result.success(categoryService.listByParent(0L));
    }

    /** 首页推荐位商品，固定取 8 条 */
    @GetMapping("/recommend")
    public Result<List<GoodsVO>> recommend() {
        // 统一转 VO 返回，不把实体直接暴露给前端
        return Result.success(goodsService.recommend(8).stream()
                .map(g -> {
                    GoodsVO vo = new GoodsVO();
                    BeanUtils.copyProperties(g, vo);
                    return vo;
                })
                .collect(Collectors.toList()));
    }
}
