package com.weiyou.mall.runner;

import com.weiyou.mall.entity.SeckillActivity;
import com.weiyou.mall.module.order.mapper.SeckillActivityMapper;
import com.weiyou.mall.module.order.service.SeckillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

/**
 * 启动时把进行中的秒杀活动预热到 Redis，抢购才能走 Lua 扣减。
 * 没预热到的活动在抢购时会补预热；Redis 不可用就整体跳过，抢购降级到数据库。
 */
@Component
public class SeckillPreheatRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeckillPreheatRunner.class);

    @Autowired
    private SeckillActivityMapper activityMapper;
    @Autowired
    private SeckillService seckillService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<SeckillActivity> activities = activityMapper.selectActive(new Date());
            for (SeckillActivity a : activities) {
                seckillService.preheat(a.getId());
            }
            log.info("[seckill] preheated {} active activities on startup", activities.size());
        } catch (Exception e) {
            log.warn("[seckill] startup preheat failed (redis down?), skip. {}", e.getMessage());
        }
    }
}
