package com.weiyou.mall.module.user.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.vo.CartVO;
import com.weiyou.mall.entity.Goods;
import com.weiyou.mall.entity.ShoppingCart;
import com.weiyou.mall.module.goods.mapper.GoodsMapper;
import com.weiyou.mall.module.user.mapper.ShoppingCartMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 购物车服务，加购时校验商品状态和库存。
 */
@Service
public class CartService {

    @Autowired
    private ShoppingCartMapper cartMapper;
    @Autowired
    private GoodsMapper goodsMapper;

    /** 加购，该商品已在购物车里就累加数量 */
    public void add(Long userId, Long goodsId, Integer count) {
        if (count == null || count <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR);
        }
        Goods goods = goodsMapper.selectById(goodsId);
        if (goods == null || goods.getGoodsStatus() != 1) {
            throw new BizException(ResultCode.GOODS_NOT_EXIST);
        }
        if (goods.getStockNum() < count) {
            throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
        }
        ShoppingCart exist = cartMapper.selectByUserGoods(userId, goodsId);
        if (exist != null) {
            cartMapper.updateCount(exist.getCartItemId(), exist.getGoodsCount() + count);
        } else {
            ShoppingCart cart = new ShoppingCart();
            cart.setUserId(userId);
            cart.setGoodsId(goodsId);
            cart.setGoodsCount(count);
            cartMapper.insert(cart);
        }
    }

    public List<CartVO> list(Long userId) {
        return cartMapper.selectCartVOList(userId);
    }

    public void updateCount(Long userId, Long cartItemId, Integer count) {
        ShoppingCart item = cartMapper.selectById(cartItemId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        if (count <= 0) {
            cartMapper.deleteById(cartItemId);
        } else {
            cartMapper.updateCount(cartItemId, count);
        }
    }

    public void delete(Long userId, Long cartItemId) {
        ShoppingCart item = cartMapper.selectById(cartItemId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        cartMapper.deleteById(cartItemId);
    }

    public void deleteBatch(Long userId, List<Long> ids) {
        cartMapper.deleteByIds(userId, ids);
    }

    public int count(Long userId) {
        return cartMapper.selectByUser(userId).size();
    }
}
