package com.weiyou.mall.mq;

import com.weiyou.mall.common.mq.OrderMessage;
import com.weiyou.mall.config.RabbitMQConfig;
import com.weiyou.mall.module.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 关单消费者，监听死信队列投过来的到期订单消息。 */
@Component
@ConditionalOnProperty(value = "app.mq.enabled", havingValue = "true")
public class OrderCloseConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCloseConsumer.class);

    @Autowired
    private OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_CLOSE)
    public void onClose(OrderMessage msg) {
        log.info("[mq] begin close orderNo={}", msg.getOrderNo());
        orderService.closeIfUnpaid(msg.getOrderNo());
        log.info("[mq] close order completed orderNo={}", msg.getOrderNo());
    }
}
