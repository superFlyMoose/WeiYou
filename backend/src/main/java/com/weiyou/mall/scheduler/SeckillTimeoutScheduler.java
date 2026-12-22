package com.weiyou.mall.scheduler;

import com.weiyou.mall.entity.SeckillOrder;
import com.weiyou.mall.module.order.mapper.SeckillOrderMapper;
import com.weiyou.mall.module.order.service.SeckillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** 秒杀订单超时关单兜底，始终运行；MQ 只作为加速通知。 */
@Component
public class SeckillTimeoutScheduler {

    private static final Logger log = LoggerFactory.getLogger(SeckillTimeoutScheduler.class);

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;
    @Autowired
    private SeckillService seckillService;

    @Value("${app.order.timeout-minutes:30}")
    private int timeoutMinutes;

    @Scheduled(fixedDelay = 60000)
    public void scanExpiredUnpaid() {
        List<SeckillOrder> list = seckillOrderMapper.selectExpiredUnpaid(timeoutMinutes);
        for (SeckillOrder o : list) {
            seckillService.closeIfUnpaid(o.getOrderNo());
        }
        if (!list.isEmpty()) {
            log.info("[seckill-scheduler] closed {} expired unpaid seckill orders", list.size());
        }
    }
}
