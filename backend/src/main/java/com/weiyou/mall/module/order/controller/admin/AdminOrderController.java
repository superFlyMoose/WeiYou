package com.weiyou.mall.module.order.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Order;
import com.weiyou.mall.module.order.service.OrderService;
import com.weiyou.mall.audit.Audit;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

/**
 * 后台订单管理接口，提供列表、分页、详情和发货。
 */
@RestController
@RequestMapping("/api/b/orders")
@PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
public class AdminOrderController {

    @Autowired
    private OrderService orderService;

    @GetMapping("/list")
    public Result<List<Order>> list(@RequestParam(required = false) Integer orderStatus) {
        return Result.success(orderService.listForAdmin(orderStatus));
    }

    /** 后台订单分页，可按 orderStatus 过滤，按创建时间倒序 */
    @GetMapping("/page")
    public Result<IPage<Order>> page(@RequestParam(required = false) Integer orderStatus,
                                     @RequestParam(defaultValue = "1") long pageNum,
                                     @RequestParam(defaultValue = "10") long pageSize) {
        Page<Order> page = new Page<>(pageNum, pageSize);
        return Result.success(orderService.pageForAdmin(page, orderStatus));
    }

    @GetMapping("/detail/{orderNo}")
    public Result<Object> detail(@PathVariable String orderNo) {
        return Result.success(orderService.detail(orderNo));
    }

    @PostMapping("/ship")
    @Audit(action = "ORDER_SHIP", targetType = "ORDER")
    public Result<Void> ship(@RequestParam String orderNo) {
        orderService.ship(orderNo);
        return Result.success();
    }
}
