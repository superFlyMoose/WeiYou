package com.weiyou.mall.module.goods.service;
import com.weiyou.mall.module.infra.service.CacheService;

import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.entity.GoodsCategory;
import com.weiyou.mall.module.goods.mapper.GoodsCategoryMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 分类服务，首页一级分类走 Redis 缓存，其余查询直接查库。
 */
@Service
public class CategoryService {

    @Autowired
    private GoodsCategoryMapper categoryMapper;

    @Autowired
    private CacheService cacheService;

    public List<GoodsCategory> listByParent(Long parentId) {
        // 仅对首页一级分类做缓存（读多写少）；其余层级直连 DB
        if (parentId != null && parentId == 0L) {
            String key = RedisKeys.indexCategory();
            List<GoodsCategory> cached = cacheService.get(key, List.class);
            if (cached != null) {
                return cached;
            }
            List<GoodsCategory> list = categoryMapper.selectByParentId(parentId);
            cacheService.set(key, list, RedisKeys.indexTtlWithJitter());
            return list;
        }
        return categoryMapper.selectByParentId(parentId);
    }

    public List<GoodsCategory> all() {
        return categoryMapper.selectAll();
    }

    /** 分类分页，按层级、排序升序 */
    public IPage<GoodsCategory> pageForAdmin(Page<GoodsCategory> page) {
        LambdaQueryWrapper<GoodsCategory> w = new LambdaQueryWrapper<>();
        w.orderByAsc(GoodsCategory::getCategoryLevel).orderByAsc(GoodsCategory::getCategoryRank);
        return categoryMapper.selectPage(page, w);
    }

    public void add(GoodsCategory category) {
        categoryMapper.insert(category);
        cacheService.delayDoubleDelete(RedisKeys.indexCategory());
    }

    public void update(GoodsCategory category) {
        categoryMapper.updateById(category);
        cacheService.delayDoubleDelete(RedisKeys.indexCategory());
    }

    public void delete(Long categoryId) {
        categoryMapper.deleteById(categoryId);
        cacheService.delayDoubleDelete(RedisKeys.indexCategory());
    }
}
