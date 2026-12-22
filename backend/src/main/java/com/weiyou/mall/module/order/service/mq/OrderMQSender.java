package com.weiyou.mall.module.order.service.mq;
import com.weiyou.mall.module.order.service.OrderService;

import com.weiyou.mall.common.mq.OrderMessage;
import com.weiyou.mall.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 订单消息发送者，是否真的发消息由 app.mq.enabled 决定，关闭时方法直接返回，由调用方走同步逻辑。
 *
 * 发送都包了 try-catch，MQ 抖动不影响下单主流程。
 */
@Service
public class OrderMQSender {

    private static final Logger log = LoggerFactory.getLogger(OrderMQSender.class);

    @Autowired(required = false)
    private RabbitTemplate rabbitTemplate;

    @Value("${app.mq.enabled:true}")
    private boolean mqEnabled;

    /** 下单成功后发订单创建事件，消费者异步累加销量、清缓存 */
    public void sendOrderCreated(String orderNo, Long userId) {
        if (!mqEnabled || rabbitTemplate == null) {
            return;
        }
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_CREATED,
                    new OrderMessage(orderNo, userId));
            log.info("[mq] sent order.created orderNo={}", orderNo);
        } catch (Exception e) {
            log.warn("[mq] send order.created failed, orderNo={}", orderNo, e);
        }
    }

    /** 发延迟关单消息，队列统一 TTL 到期后由死信队列投给关单消费者 */
    public void sendOrderCloseDelay(String orderNo, long ttlMillis) {
        if (!mqEnabled || rabbitTemplate == null) {
            return;
        }
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_DELAY,
                    new OrderMessage(orderNo, null));
            log.info("[mq] sent order.delay orderNo={} ttl={}ms", orderNo, ttlMillis);
        } catch (Exception e) {
            log.warn("[mq] send order.delay failed, orderNo={}", orderNo, e);
        }
    }
}
