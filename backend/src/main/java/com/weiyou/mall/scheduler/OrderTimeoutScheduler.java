package com.weiyou.mall.scheduler;

import com.weiyou.mall.entity.Order;
import com.weiyou.mall.module.order.mapper.OrderMapper;
import com.weiyou.mall.module.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** 订单超时关单兜底，始终运行；MQ 只作为加速通知。 */
@Component
public class OrderTimeoutScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutScheduler.class);

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderService orderService;

    @Value("${app.order.timeout-minutes:30}")
    private int timeoutMinutes;

    @Scheduled(fixedDelay = 60000)
    public void closeExpiredOrders() {
        List<Order> expired = orderMapper.selectExpiredUnpaid(timeoutMinutes);
        for (Order o : expired) {
            orderService.closeIfUnpaid(o.getOrderNo());
        }
        if (!expired.isEmpty()) {
            log.info("[scheduler] closed {} expired unpaid orders (timeout={}min)", expired.size(), timeoutMinutes);
        }
    }
}
