package com.weiyou.mall.module.user.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.user.mapper.UserMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台用户管理接口，仅超级管理员可访问。
 */
@RestController
@RequestMapping("/api/b/users")
public class AdminUserController {

    @Autowired
    private UserMapper userMapper;

    /** 全部用户，普通管理员访问返回 403 */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/list")
    public Result<List<User>> list() {
        return Result.success(userMapper.selectAll());
    }

    /** 用户分页列表，按用户 ID 倒序 */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<IPage<User>> page(@RequestParam(defaultValue = "1") long pageNum,
                                     @RequestParam(defaultValue = "10") long pageSize) {
        Page<User> page = new Page<>(pageNum, pageSize);
        return Result.success(userMapper.selectPage(page, new LambdaQueryWrapper<User>().orderByDesc(User::getUserId)));
    }
}
