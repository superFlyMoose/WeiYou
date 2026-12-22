package com.weiyou.mall.module.order.controller;

import com.weiyou.mall.annotation.Idempotent;
import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.module.order.service.OrderService;
import com.weiyou.mall.vo.OrderVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户端订单接口，负责下单、支付、取消、确认收货和订单查询。
 */
@RestController
@RequestMapping("/api/c/order")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @GetMapping("/list")
    public Result<List<OrderVO>> list(@RequestAttribute("userId") Long userId,
                                     @RequestParam(required = false) Integer orderStatus) {
        return Result.success(orderService.list(userId, orderStatus).stream()
                .map(o -> {
                    OrderVO vo = new OrderVO();
                    BeanUtils.copyProperties(o, vo);
                    return vo;
                })
                .collect(Collectors.toList()));
    }

    /** 我的页订单待办角标：待付款/待发货/待收货/待评价 数量 */
    @GetMapping("/status-count")
    public Result<Map<String, Long>> statusCount(@RequestAttribute("userId") Long userId) {
        return Result.success(orderService.statusCount(userId));
    }

    @GetMapping("/detail/{orderNo}")
    public Result<Object> detail(@RequestAttribute("userId") Long userId,
                                 @PathVariable String orderNo) {
        return Result.success(orderService.detail(orderNo, userId));
    }

    /** 下单，返回订单号 */
    @RateLimit(key = "order:create", perUser = true, limit = 10, window = 60, message = "下单过于频繁，请稍后再试")
    @Idempotent(message = "订单已提交，请勿重复下单")
    @PostMapping("/create")
    public Result<Map<String, String>> create(@RequestAttribute("userId") Long userId,
                                              @RequestParam List<Long> cartItemIds,
                                              @RequestParam Long addressId,
                                              @RequestParam(required = false) Integer payType,
                                              @RequestParam(required = false) String extraInfo) {
        String orderNo = orderService.create(userId, cartItemIds, addressId, payType, extraInfo);
        Map<String, String> map = new HashMap<>();
        map.put("orderNo", orderNo);
        return Result.success(map);
    }

    @PostMapping("/pay")
    public Result<Void> pay(@RequestAttribute("userId") Long userId,
                            @RequestParam String orderNo) {
        orderService.pay(orderNo, userId);
        return Result.success();
    }

    @PostMapping("/cancel")
    public Result<Void> cancel(@RequestAttribute("userId") Long userId,
                               @RequestParam String orderNo) {
        orderService.cancel(orderNo, userId);
        return Result.success();
    }

    /** 确认收货：待收货(2) 改为已完成(3) */
    @PostMapping("/confirm")
    public Result<Void> confirm(@RequestAttribute("userId") Long userId,
                                @RequestParam String orderNo) {
        orderService.confirm(orderNo, userId);
        return Result.success();
    }
}
