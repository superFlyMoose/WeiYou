package com.weiyou.mall.service;

import com.weiyou.mall.config.RabbitMQConfig;
import com.weiyou.mall.module.order.service.mq.SeckillMQSender;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

/** 秒杀建单消息发送失败必须抛给调用方，不能吞掉后让用户拿到一个不会落库的订单号。 */
class SeckillMQSenderTest {

    @Test
    void sendSeckillCreatedThrowsWhenBrokerUnavailable() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        SeckillMQSender sender = new SeckillMQSender();
        ReflectionTestUtils.setField(sender, "mqEnabled", true);
        ReflectionTestUtils.setField(sender, "rabbitTemplate", rabbitTemplate);
        doThrow(new AmqpException("broker down"))
                .when(rabbitTemplate)
                .convertAndSend(eq(RabbitMQConfig.EXCHANGE), eq(RabbitMQConfig.RK_SECKILL_CREATED), any(Object.class));

        assertThrows(IllegalStateException.class, () -> sender.sendSeckillCreated(
                "SK1", 42L, 1L, 100L, new BigDecimal("99.00")));
    }
}
