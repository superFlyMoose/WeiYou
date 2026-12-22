package com.weiyou.mall.module.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.GoodsCategory;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品分类 Mapper，对应 weiyou_goods_category 表。
 */
public interface GoodsCategoryMapper extends BaseMapper<GoodsCategory> {

    /**
     * 查询某父分类下的子分类，按排序值升序。
     *
     * @param parentId 父分类 id
     * @return 子分类列表
     */
    List<GoodsCategory> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 查询全部分类，按层级和排序值升序。
     *
     * @return 分类列表
     */
    List<GoodsCategory> selectAll();
}
