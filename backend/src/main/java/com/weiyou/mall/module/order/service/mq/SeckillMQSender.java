package com.weiyou.mall.module.order.service.mq;
import com.weiyou.mall.module.order.service.mq.OrderMQSender;

import com.weiyou.mall.common.mq.SeckillMessage;
import com.weiyou.mall.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 秒杀消息发送者。建单消息发送失败必须抛给调用方回补预扣库存；
 * 关单延迟消息失败只记日志，由定时任务兜底。
 */
@Service
public class SeckillMQSender {

    private static final Logger log = LoggerFactory.getLogger(SeckillMQSender.class);

    @Autowired(required = false)
    private RabbitTemplate rabbitTemplate;

    @Value("${app.mq.enabled:true}")
    private boolean mqEnabled;

    /** 秒杀预扣成功后发订单创建事件，消费者异步落库并安排延迟关单；发送失败抛异常，由调用方回补库存 */
    public void sendSeckillCreated(String orderNo, Long userId, Long activityId, Long goodsId, BigDecimal price) {
        if (!mqEnabled || rabbitTemplate == null) {
            throw new IllegalStateException("秒杀建单消息不可发送：MQ 未启用或 RabbitTemplate 未初始化");
        }
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_SECKILL_CREATED,
                    new SeckillMessage(orderNo, userId, activityId, goodsId, price));
            log.info("[mq] sent seckill.created orderNo={}", orderNo);
        } catch (Exception e) {
            // 消息没发出去订单就不会落库，必须让请求线程感知并回补 Redis 库存
            log.error("[mq] send seckill.created failed, orderNo={}", orderNo, e);
            throw new IllegalStateException("发送秒杀建单消息失败", e);
        }
    }

    /** 发延迟关单消息，队列统一 TTL 到期后由死信队列投给关单消费者 */
    public void sendSeckillCloseDelay(String orderNo, long ttlMillis) {
        if (!mqEnabled || rabbitTemplate == null) {
            return;
        }
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_SECKILL_DELAY,
                    new SeckillMessage(orderNo, null, null, null, null));
            log.info("[mq] sent seckill.delay orderNo={} ttl={}ms", orderNo, ttlMillis);
        } catch (Exception e) {
            log.warn("[mq] send seckill.delay failed, orderNo={}", orderNo, e);
        }
    }
}
