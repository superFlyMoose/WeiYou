package com.weiyou.mall.module.order.service;

import com.weiyou.mall.entity.MqConsumeLog;
import com.weiyou.mall.mq.MqConsumeLogMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * 订单创建事件的幂等后置处理。
 *
 * 幂等记录与销量累加在同一事务中，任一步失败都会回滚，消费者重投时可安全重试。
 */
@Service
public class OrderCreatedEventService {

    private static final String CONSUMER_NAME = "order.created.sales";

    private final OrderService orderService;
    private final MqConsumeLogMapper consumeLogMapper;

    public OrderCreatedEventService(OrderService orderService, MqConsumeLogMapper consumeLogMapper) {
        this.orderService = orderService;
        this.consumeLogMapper = consumeLogMapper;
    }

    /**
     * 处理订单创建事件，按订单号幂等，重复消费直接返回。
     *
     * @param orderNo 订单号
     */
    @Transactional(rollbackFor = Exception.class)
    public void handle(String orderNo) {
        MqConsumeLog log = new MqConsumeLog();
        log.setConsumerName(CONSUMER_NAME);
        log.setMessageKey(orderNo);
        log.setCreateTime(new Date());
        try {
            consumeLogMapper.insert(log);
        } catch (DuplicateKeyException e) {
            return;
        }
        orderService.postOrderCreated(orderNo);
    }
}
