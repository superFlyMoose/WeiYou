package com.weiyou.mall.module.order.service;

import com.weiyou.mall.entity.OrderFlow;
import com.weiyou.mall.module.order.mapper.OrderFlowMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 订单流转轨迹服务：在订单状态变更时记录节点流水。
 */
@Slf4j
@Service
public class OrderFlowService {

    @Autowired
    private OrderFlowMapper orderFlowMapper;

    /**
     * 记录一笔订单流转。
     *
     * @param node         节点编码，取值 CREATE / PAY / SHIP / CONFIRM / CANCEL / CLOSE
     * @param operator     用户 id 或 ADMIN / SYSTEM
     * @param operatorType USER / ADMIN / SYSTEM
     */
    public void record(String orderNo, String node, String action,
                       String operator, String operatorType, String remark) {
        OrderFlow flow = new OrderFlow();
        flow.setOrderNo(orderNo);
        flow.setNode(node);
        flow.setAction(action);
        flow.setOperator(operator);
        flow.setOperatorType(operatorType);
        flow.setRemark(remark);
        orderFlowMapper.insert(flow);
        log.info("[order-flow] orderNo={} node={} operator={}", orderNo, node, operator);
    }
}
