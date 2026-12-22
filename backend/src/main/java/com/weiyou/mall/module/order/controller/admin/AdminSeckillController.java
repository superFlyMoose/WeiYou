package com.weiyou.mall.module.order.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.SeckillActivity;
import com.weiyou.mall.module.order.mapper.SeckillActivityMapper;
import com.weiyou.mall.module.order.service.SeckillService;
import com.weiyou.mall.audit.Audit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * 后台秒杀活动接口，创建活动并预热库存。
 */
@RestController
@RequestMapping("/api/b/admin/seckill")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN') and hasAuthority('PERM_SECKILL_MANAGE')")
public class AdminSeckillController {

    @Autowired
    private SeckillActivityMapper activityMapper;
    @Autowired
    private SeckillService seckillService;

    /** 创建秒杀活动（自动预热库存到 Redis） */
    @PostMapping("/activity")
    @Audit(action = "SECKILL_ACTIVITY_CREATE", targetType = "SECKILL")
    public Result<Long> createActivity(@RequestBody SeckillActivity activity) {
        if (activity.getStatus() == null) {
            activity.setStatus(1);
        }
        activityMapper.insert(activity);
        seckillService.preheat(activity.getId());
        return Result.success(activity.getId());
    }

    /** 手动预热某活动库存到 Redis */
    @PostMapping("/activity/{activityId}/preheat")
    @Audit(action = "SECKILL_PREHEAT", targetType = "SECKILL")
    public Result<Void> preheat(@PathVariable Long activityId) {
        seckillService.preheat(activityId);
        return Result.success();
    }
}
