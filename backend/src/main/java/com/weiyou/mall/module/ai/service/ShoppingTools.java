package com.weiyou.mall.module.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.ShoppingCart;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.user.mapper.ShoppingCartMapper;
import com.weiyou.mall.security.LoginPrincipal;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 导购可调用的业务工具，方法上标 Spring AI 的 @Tool。
 *
 * 用户身份一律从 SecurityContext 取，工具方法不接收 userId 入参，
 * 否则大模型传个别人的 id 就能查到别人的购物车；非 C 端用户调用直接拒绝。
 */
@Component
public class ShoppingTools {

    private final ShoppingCartMapper shoppingCartMapper;
    private final GoodsMapper goodsMapper;

    public ShoppingTools(ShoppingCartMapper shoppingCartMapper, GoodsMapper goodsMapper) {
        this.shoppingCartMapper = shoppingCartMapper;
        this.goodsMapper = goodsMapper;
    }

    /** 取当前登录用户 ID，要求令牌类型是 user。 */
    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginPrincipal principal)) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        if (!"user".equals(principal.getType())) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        return principal.getId();
    }

    /** 查询当前登录用户的购物车清单，返回商品名、数量和单价。 */
    @Tool(description = "查询当前登录用户购物车中的商品清单，返回商品名、数量与单价。用于回答「我的购物车里有什么」「我加购了哪些东西」这类问题。")
    public String queryMyCart() {
        Long userId = currentUserId();
        List<ShoppingCart> carts = shoppingCartMapper.selectList(
                new LambdaQueryWrapper<ShoppingCart>().eq(ShoppingCart::getUserId, userId));
        if (carts.isEmpty()) {
            return "购物车为空";
        }
        List<Long> goodsIds = carts.stream().map(ShoppingCart::getGoodsId).toList();
        Map<Long, Goods> goodsMap = goodsMapper.selectBatchIds(goodsIds).stream()
                .collect(Collectors.toMap(Goods::getGoodsId, Function.identity(), (a, b) -> a));
        return carts.stream().map(c -> {
            Goods g = goodsMap.get(c.getGoodsId());
            String name = g == null ? "（商品已下架）" : g.getGoodsName();
            BigDecimal price = g == null ? BigDecimal.ZERO : g.getSellingPrice();
            return String.format("%s × %d，单价 %s 元", name, c.getGoodsCount(), price);
        }).collect(Collectors.joining("；"));
    }
}
