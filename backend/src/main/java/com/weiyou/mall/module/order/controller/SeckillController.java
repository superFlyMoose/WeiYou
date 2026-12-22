package com.weiyou.mall.module.order.controller;

import com.weiyou.mall.annotation.Idempotent;
import com.weiyou.mall.annotation.RateLimit;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.SeckillOrder;
import com.weiyou.mall.module.order.service.SeckillService;
import com.weiyou.mall.vo.SeckillOrderVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 秒杀接口，负责活动列表、活动详情、参与抢购和秒杀订单支付。
 */
@RestController
@RequestMapping("/api/c/seckill")
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    /** 进行中的秒杀活动列表（含商品信息与剩余库存） */
    @GetMapping("/activities")
    public Result<List<Map<String, Object>>> activities() {
        return Result.success(seckillService.listActivities());
    }

    /** 活动详情（含剩余库存） */
    @GetMapping("/activities/{activityId}")
    public Result<Map<String, Object>> detail(@PathVariable Long activityId) {
        return Result.success(seckillService.activityDetail(activityId));
    }

    /** 参与秒杀，返回订单号，前端凭订单号查状态或支付 */
    @RateLimit(key = "seckill:do", perUser = true, limit = 5, window = 60, message = "秒杀请求过于频繁，请稍后再试")
    @Idempotent(message = "该秒杀请求已提交，请勿重复参与")
    @PostMapping("/{activityId}")
    public Result<Map<String, Object>> seckill(@PathVariable Long activityId,
                                               @RequestAttribute("userId") Long userId) {
        String orderNo = seckillService.doSeckill(userId, activityId);
        Map<String, Object> data = new HashMap<>();
        data.put("orderNo", orderNo);
        data.put("status", "created");
        return Result.success(data);
    }

    /** 支付秒杀订单（扣减商品真实库存） */
    @PostMapping("/order/pay")
    public Result<Void> pay(@RequestAttribute("userId") Long userId,
                            @RequestParam String orderNo) {
        seckillService.pay(orderNo, userId);
        return Result.success();
    }

    /** 秒杀订单详情 */
    @GetMapping("/order/{orderNo}")
    public Result<SeckillOrderVO> order(@RequestAttribute("userId") Long userId,
                                        @PathVariable String orderNo) {
        SeckillOrder order = seckillService.orderDetail(orderNo, userId);
        SeckillOrderVO vo = new SeckillOrderVO();
        BeanUtils.copyProperties(order, vo);
        return Result.success(vo);
    }
}
