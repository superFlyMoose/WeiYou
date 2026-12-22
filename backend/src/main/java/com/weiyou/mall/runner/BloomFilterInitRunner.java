package com.weiyou.mall.runner;
import com.weiyou.mall.module.goods.service.GoodsService;

import com.weiyou.mall.common.RedisKeys;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时把商品 id 灌进布隆过滤器，挡住不存在的 id 打穿缓存直接查库。
 * 新增商品时 GoodsService 会同步 add。
 */
@Component
public class BloomFilterInitRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BloomFilterInitRunner.class);

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private GoodsMapper goodsMapper;

    @Override
    public void run(ApplicationArguments args) {
        try {
            RBloomFilter<Long> bloom = redissonClient.getBloomFilter(RedisKeys.BLOOM_GOODS);
            // tryInit 幂等，只有第一次调用才会设置容量和误判率
            bloom.tryInit(100000L, 0.01);
            List<Goods> all = goodsMapper.selectAllForAdmin();
            for (Goods g : all) {
                bloom.add(g.getGoodsId());
            }
            log.info("[bloom] seeded {} goods ids into bloom filter", all.size());
        } catch (Exception e) {
            log.warn("[bloom] init failed (redis unavailable?), skip. {}", e.getMessage());
        }
    }
}
