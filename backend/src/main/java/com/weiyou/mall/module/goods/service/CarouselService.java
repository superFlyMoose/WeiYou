package com.weiyou.mall.module.goods.service;
import com.weiyou.mall.module.infra.service.CacheService;

import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.entity.Carousel;
import com.weiyou.mall.module.goods.mapper.CarouselMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 轮播图服务，首页列表走 Redis 缓存，写操作后延迟双删。
 */
@Service
public class CarouselService {

    @Autowired
    private CarouselMapper carouselMapper;

    @Autowired
    private CacheService cacheService;

    public List<Carousel> list() {
        String key = RedisKeys.indexCarousel();
        List<Carousel> cached = cacheService.get(key, List.class);
        if (cached != null) {
            return cached;
        }
        // 用自定义的 selectAll：BaseMapper 的 selectList 要传 Wrapper，这条 SQL 带 is_deleted 和 rank 排序
        List<Carousel> list = carouselMapper.selectAll();
        cacheService.set(key, list, RedisKeys.indexTtlWithJitter());
        return list;
    }

    public void updateRank(Long carouselId, Integer carouselRank) {
        carouselMapper.updateRank(carouselId, carouselRank);
        cacheService.delayDoubleDelete(RedisKeys.indexCarousel());
    }

    public void delete(Long carouselId) {
        carouselMapper.deleteById(carouselId);
        cacheService.delayDoubleDelete(RedisKeys.indexCarousel());
    }
}
