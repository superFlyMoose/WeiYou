package com.weiyou.mall.module.user.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.vo.CartVO;
import com.weiyou.mall.module.user.service.CartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 购物车接口，所有操作都限定在当前登录用户。
 */
@RestController
@RequestMapping("/api/c/cart")
public class CartController {

    @Autowired
    private CartService cartService;

    @GetMapping("/list")
    public Result<List<CartVO>> list(@RequestAttribute("userId") Long userId) {
        return Result.success(cartService.list(userId));
    }

    /** 加购，购物车里已有该商品就累加数量 */
    @PostMapping("/add")
    public Result<Void> add(@RequestAttribute("userId") Long userId,
                            @RequestParam Long goodsId,
                            @RequestParam(defaultValue = "1") Integer count) {
        cartService.add(userId, goodsId, count);
        return Result.success();
    }

    /** 修改数量，传 0 直接删掉该条目 */
    @PostMapping("/update")
    public Result<Void> update(@RequestAttribute("userId") Long userId,
                               @RequestParam Long cartItemId,
                               @RequestParam Integer count) {
        cartService.updateCount(userId, cartItemId, count);
        return Result.success();
    }

    @PostMapping("/delete")
    public Result<Void> delete(@RequestAttribute("userId") Long userId,
                               @RequestParam Long cartItemId) {
        cartService.delete(userId, cartItemId);
        return Result.success();
    }

    @GetMapping("/count")
    public Result<Integer> count(@RequestAttribute("userId") Long userId) {
        return Result.success(cartService.count(userId));
    }
}
