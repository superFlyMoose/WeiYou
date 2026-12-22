package com.weiyou.mall.mq;

import com.weiyou.mall.common.mq.OrderMessage;
import com.weiyou.mall.config.RabbitMQConfig;
import com.weiyou.mall.module.order.service.OrderCreatedEventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 订单创建事件消费者，异步做下单后的销量累加和缓存淘汰，下单接口只负责落库和返回订单号。
 */
@Component
@ConditionalOnProperty(value = "app.mq.enabled", havingValue = "true")
public class OrderCreatedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedConsumer.class);

    @Autowired
    private OrderCreatedEventService orderCreatedEventService;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_CREATE)
    public void onCreated(OrderMessage msg) {
        log.info("[mq] begin order.created orderNo={}", msg.getOrderNo());
        orderCreatedEventService.handle(msg.getOrderNo());
        log.info("[mq] order.created handled orderNo={}", msg.getOrderNo());
    }
}
