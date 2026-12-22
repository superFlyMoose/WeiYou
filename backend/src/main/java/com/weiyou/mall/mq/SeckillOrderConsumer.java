package com.weiyou.mall.mq;

import com.weiyou.mall.common.mq.SeckillMessage;
import com.weiyou.mall.config.RabbitMQConfig;
import com.weiyou.mall.module.order.service.SeckillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 秒杀订单消费者，app.mq.enabled=true 时才加载。
 *
 * weiyou.seckill.create.v2.queue 负责异步落库并安排延迟关单，
 * weiyou.seckill.close.v2.queue 收死信投递的到期消息，关单并回补 Redis 库存。
 */
@Component
@ConditionalOnProperty(value = "app.mq.enabled", havingValue = "true")
public class SeckillOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(SeckillOrderConsumer.class);

    @Autowired
    private SeckillService seckillService;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_SECKILL_CREATE)
    public void onCreate(SeckillMessage msg) {
        try {
            boolean created = seckillService.createSeckillOrderWithStock(msg.getOrderNo(), msg.getUserId(),
                    msg.getActivityId(), msg.getGoodsId(), msg.getSeckillPrice());
            if (!created) {
                // 重投的重复订单，库存已经在第一次处理时同步过，直接排关单即可
                log.info("[seckill-mq] duplicate order ignored orderNo={}", msg.getOrderNo());
            } else {
            }
            // 落库成功再排延迟关单，TTL 到期后经死信进 close 队列
            try {
                seckillService.scheduleClose(msg.getOrderNo());
            } catch (Exception e) {
                // 排关单失败不影响已建订单，交给定时任务兜底，不能因此回补库存
                log.warn("[seckill-mq] schedule close failed orderNo={}", msg.getOrderNo(), e);
            }
            log.info("[seckill-mq] created order orderNo={}", msg.getOrderNo());
        } catch (Exception e) {
            // 非唯一约束冲突的失败要还库存并移除用户占坑，否则用户再也抢不到
            try {
                seckillService.releaseStock(msg.getActivityId(), msg.getUserId());
            } catch (Exception releaseError) {
                log.error("[seckill-mq] stock release failed orderNo={}", msg.getOrderNo(), releaseError);
            }
            log.error("[seckill-mq] create order failed, stock released, will retry, orderNo={}",
                    msg.getOrderNo(), e);
            throw e;
        }
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_SECKILL_CLOSE)
    public void onClose(SeckillMessage msg) {
        seckillService.closeIfUnpaid(msg.getOrderNo());
        log.info("[seckill-mq] processed close orderNo={}", msg.getOrderNo());
    }
}
