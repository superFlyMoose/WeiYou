package com.weiyou.mall.module.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.Carousel;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 轮播图 Mapper，对应 weiyou_carousel 表。
 */
public interface CarouselMapper extends BaseMapper<Carousel> {

    /**
     * 查询全部轮播图，按排序值升序。
     *
     * @return 轮播图列表
     */
    List<Carousel> selectAll();

    /**
     * 修改轮播图排序值。
     *
     * @param carouselId   轮播图 id
     * @param carouselRank 排序值
     * @return 影响行数
     */
    int updateRank(@Param("carouselId") Long carouselId, @Param("carouselRank") Integer carouselRank);
}
