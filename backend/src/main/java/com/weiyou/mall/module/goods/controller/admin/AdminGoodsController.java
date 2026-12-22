package com.weiyou.mall.module.goods.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.dto.GoodsDTO;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import com.weiyou.mall.search.GoodsSearchService;
import com.weiyou.mall.module.goods.service.GoodsService;
import com.weiyou.mall.audit.Audit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品管理接口（B 端），提供商品的增删改查、上下架和索引重建。
 */
@RestController
@RequestMapping("/api/b/goods")
@PreAuthorize("hasAuthority('PERM_GOODS_MANAGE')")
public class AdminGoodsController {

    @Autowired
    private GoodsService goodsService;
    @Autowired
    private GoodsMapper goodsMapper;
    @Autowired
    private GoodsSearchService goodsSearch;

    @GetMapping("/list")
    public Result<List<Goods>> list() {
        return Result.success(goodsService.listForAdmin());
    }

    /** 商品分页，按商品 ID 倒序 */
    @GetMapping("/page")
    public Result<IPage<Goods>> page(@RequestParam(defaultValue = "1") long pageNum,
                                     @RequestParam(defaultValue = "10") long pageSize) {
        Page<Goods> page = new Page<>(pageNum, pageSize);
        return Result.success(goodsService.pageForAdmin(page));
    }

    @GetMapping("/detail/{goodsId}")
    public Result<Goods> detail(@PathVariable Long goodsId) {
        return Result.success(goodsService.detail(goodsId));
    }

    @PostMapping("/add")
    @Audit(action = "GOODS_ADD", targetType = "GOODS")
    public Result<Void> add(@Valid @RequestBody GoodsDTO dto) {
        Goods goods = new Goods();
        BeanUtils.copyProperties(dto, goods);
        goodsService.add(goods);
        return Result.success();
    }

    @PostMapping("/update")
    @Audit(action = "GOODS_UPDATE", targetType = "GOODS")
    public Result<Void> update(@Valid @RequestBody GoodsDTO dto) {
        Goods goods = new Goods();
        BeanUtils.copyProperties(dto, goods);
        goodsService.update(goods);
        return Result.success();
    }

    @PostMapping("/status")
    @Audit(action = "GOODS_STATUS", targetType = "GOODS")
    public Result<Void> status(@RequestParam Long goodsId, @RequestParam Integer status) {
        goodsService.updateStatus(goodsId, status);
        return Result.success();
    }

    @PostMapping("/delete")
    @Audit(action = "GOODS_DELETE", targetType = "GOODS")
    public Result<Void> delete(@RequestParam Long goodsId) {
        goodsService.delete(goodsId);
        return Result.success();
    }

    /**
     * 全量重建 ES 索引，仅超级管理员可调用。
     * 首次部署 ES 或商品数据批量变更后手动触发。
     */
    @PostMapping("/reindex")
    @Audit(action = "GOODS_REINDEX", targetType = "GOODS")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> reindex() {
        goodsSearch.indexAll(goodsMapper.selectAllForAdmin());
        return Result.success();
    }
}
