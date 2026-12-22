package com.weiyou.mall.module.goods.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.dto.GoodsCategoryDTO;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.module.goods.service.CategoryService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * 分类管理接口（B 端），提供分类的增删改查。
 */
@RestController
@RequestMapping("/api/b/categories")
@PreAuthorize("hasAuthority('PERM_CATEGORY_MANAGE')")
public class AdminCategoryController {

    @Autowired
    private CategoryService categoryService;

    @GetMapping("/list")
    public Result<List<GoodsCategory>> list() {
        return Result.success(categoryService.all());
    }

    /** 分类分页，按层级、排序升序 */
    @GetMapping("/page")
    public Result<IPage<GoodsCategory>> page(@RequestParam(defaultValue = "1") long pageNum,
                                             @RequestParam(defaultValue = "10") long pageSize) {
        return Result.success(categoryService.pageForAdmin(new Page<>(pageNum, pageSize)));
    }

    @PostMapping("/add")
    public Result<Void> add(@Valid @RequestBody GoodsCategoryDTO dto) {
        GoodsCategory category = new GoodsCategory();
        BeanUtils.copyProperties(dto, category);
        categoryService.add(category);
        return Result.success();
    }

    @PostMapping("/update")
    public Result<Void> update(@Valid @RequestBody GoodsCategoryDTO dto) {
        GoodsCategory category = new GoodsCategory();
        BeanUtils.copyProperties(dto, category);
        categoryService.update(category);
        return Result.success();
    }

    @PostMapping("/delete")
    public Result<Void> delete(@RequestParam Long categoryId) {
        categoryService.delete(categoryId);
        return Result.success();
    }
}
