package com.weiyou.mall.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

import java.util.HashMap;
import java.util.Map;

/**
 * RabbitMQ 拓扑与客户端配置，仅在 app.mq.enabled=true 时加载。
 *
 * 关单走死信队列：下单后往 weiyou.order.delay.v2.queue 投消息，TTL 在队列级统一设置，
 * 该队列配了 x-dead-letter-exchange=weiyou.order.exchange、x-dead-letter-routing-key=order.close，
 * 消息到期后转入 weiyou.order.close.v2.queue，消费者判断仍未支付就关单。
 * DB 超时扫描调度始终运行，提供最终兜底。
 */
@Configuration
@ConditionalOnProperty(value = "app.mq.enabled", havingValue = "true")
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    public static final String EXCHANGE = "weiyou.order.exchange";
    public static final String QUEUE_CREATE = "weiyou.order.create.v2.queue";
    public static final String QUEUE_DELAY = "weiyou.order.delay.v2.queue";
    public static final String QUEUE_CLOSE = "weiyou.order.close.v2.queue";
    public static final String RK_CREATED = "order.created";
    public static final String RK_DELAY = "order.delay";
    public static final String RK_CLOSE = "order.close";
    public static final String RK_CREATE_DEAD = "order.created.dead";
    public static final String RK_CLOSE_DEAD = "order.close.dead";
    public static final String QUEUE_CREATE_DLQ = "weiyou.order.create.v2.dlq";
    public static final String QUEUE_CLOSE_DLQ = "weiyou.order.close.v2.dlq";

    public static final String QUEUE_SECKILL_CREATE = "weiyou.seckill.create.v2.queue";
    public static final String QUEUE_SECKILL_DELAY = "weiyou.seckill.delay.v2.queue";
    public static final String QUEUE_SECKILL_CLOSE = "weiyou.seckill.close.v2.queue";
    public static final String RK_SECKILL_CREATED = "seckill.created";
    public static final String RK_SECKILL_DELAY = "seckill.delay";
    public static final String RK_SECKILL_CLOSE = "seckill.close";
    public static final String RK_SECKILL_CREATE_DEAD = "seckill.created.dead";
    public static final String RK_SECKILL_CLOSE_DEAD = "seckill.close.dead";
    public static final String QUEUE_SECKILL_CREATE_DLQ = "weiyou.seckill.create.v2.dlq";
    public static final String QUEUE_SECKILL_CLOSE_DLQ = "weiyou.seckill.close.v2.dlq";

    @Value("${app.order.timeout-minutes:30}")
    private long timeoutMinutes;

    /** 主题交换机：一个交换机按不同 routing key 分发到多个队列 */
    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** 订单创建事件队列（异步后置处理：销量累加、缓存淘汰等） */
    @Bean
    public Queue createQueue() {
        return new Queue(QUEUE_CREATE, true, false, false, deadLetterArgs(RK_CREATE_DEAD));
    }

    /** 订单关闭队列：接收死信投递过来的到期消息 */
    @Bean
    public Queue closeQueue() {
        return new Queue(QUEUE_CLOSE, true, false, false, deadLetterArgs(RK_CLOSE_DEAD));
    }

    /**
     * 延迟队列使用队列级统一 TTL，避免队头长 TTL 消息阻塞后续短 TTL 消息。
     * 两个死信参数让到期消息投递到 EXCHANGE 并按 RK_CLOSE 路由。
     */
    @Bean
    public Queue delayQueue() {
        Map<String, Object> args = deadLetterArgs(RK_CLOSE);
        args.put("x-message-ttl", timeoutMinutes * 60_000L);
        return new Queue(QUEUE_DELAY, true, false, false, args);
    }

    @Bean
    public Binding bindCreate() {
        return BindingBuilder.bind(createQueue()).to(orderExchange()).with(RK_CREATED);
    }

    @Bean
    public Binding bindDelay() {
        return BindingBuilder.bind(delayQueue()).to(orderExchange()).with(RK_DELAY);
    }

    @Bean
    public Binding bindClose() {
        return BindingBuilder.bind(closeQueue()).to(orderExchange()).with(RK_CLOSE);
    }

    @Bean
    public Queue orderCreateDeadLetterQueue() {
        return new Queue(QUEUE_CREATE_DLQ, true);
    }

    @Bean
    public Binding bindOrderCreateDeadLetter() {
        return BindingBuilder.bind(orderCreateDeadLetterQueue())
                .to(orderExchange()).with(RK_CREATE_DEAD);
    }

    @Bean
    public Queue orderCloseDeadLetterQueue() {
        return new Queue(QUEUE_CLOSE_DLQ, true);
    }

    @Bean
    public Binding bindOrderCloseDeadLetter() {
        return BindingBuilder.bind(orderCloseDeadLetterQueue())
                .to(orderExchange()).with(RK_CLOSE_DEAD);
    }

    @Bean
    public Queue seckillCreateQueue() {
        return new Queue(QUEUE_SECKILL_CREATE, true, false, false,
                deadLetterArgs(RK_SECKILL_CREATE_DEAD));
    }

    @Bean
    public Queue seckillCloseQueue() {
        return new Queue(QUEUE_SECKILL_CLOSE, true, false, false,
                deadLetterArgs(RK_SECKILL_CLOSE_DEAD));
    }

    /** 秒杀延迟队列：队列级 TTL = 支付超时时限；到期后死信投递到 close 队列 */
    @Bean
    public Queue seckillDelayQueue() {
        Map<String, Object> args = deadLetterArgs(RK_SECKILL_CLOSE);
        args.put("x-message-ttl", timeoutMinutes * 60_000L);
        return new Queue(QUEUE_SECKILL_DELAY, true, false, false, args);
    }

    @Bean
    public Binding bindSeckillCreate() {
        return BindingBuilder.bind(seckillCreateQueue()).to(orderExchange()).with(RK_SECKILL_CREATED);
    }

    @Bean
    public Binding bindSeckillDelay() {
        return BindingBuilder.bind(seckillDelayQueue()).to(orderExchange()).with(RK_SECKILL_DELAY);
    }

    @Bean
    public Binding bindSeckillClose() {
        return BindingBuilder.bind(seckillCloseQueue()).to(orderExchange()).with(RK_SECKILL_CLOSE);
    }

    @Bean
    public Queue seckillCreateDeadLetterQueue() {
        return new Queue(QUEUE_SECKILL_CREATE_DLQ, true);
    }

    @Bean
    public Binding bindSeckillCreateDeadLetter() {
        return BindingBuilder.bind(seckillCreateDeadLetterQueue())
                .to(orderExchange()).with(RK_SECKILL_CREATE_DEAD);
    }

    @Bean
    public Queue seckillCloseDeadLetterQueue() {
        return new Queue(QUEUE_SECKILL_CLOSE_DLQ, true);
    }

    @Bean
    public Binding bindSeckillCloseDeadLetter() {
        return BindingBuilder.bind(seckillCloseDeadLetterQueue())
                .to(orderExchange()).with(RK_SECKILL_CLOSE_DEAD);
    }

    /** JSON 消息转换器：生产/消费统一用 Jackson 序列化，避免手写字节数组 */
    @Bean
    public Jackson2JsonMessageConverter jacksonConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /** 消费者容器工厂：统一使用 JSON 转换器，否则 @RabbitListener 无法反序列化 OrderMessage */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jacksonConverter());
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(500, 2, 2_000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }

    /** 生产者 RabbitTemplate：启用 publisher confirm，发送失败可在回调中感知（此处仅告警） */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rt = new RabbitTemplate(connectionFactory);
        rt.setMessageConverter(jacksonConverter());
        rt.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                log.warn("[mq] publish confirm nack, cause={}", cause);
            }
        });
        return rt;
    }

    private Map<String, Object> deadLetterArgs(String routingKey) {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", EXCHANGE);
        args.put("x-dead-letter-routing-key", routingKey);
        return args;
    }
}
