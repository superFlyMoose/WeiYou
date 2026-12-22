package com.weiyou.mall.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.vo.CartVO;
import com.weiyou.mall.entity.ShoppingCart;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 购物车 Mapper，含按用户和商品查重、按用户批量删除等自定义 SQL。
 */
public interface ShoppingCartMapper extends BaseMapper<ShoppingCart> {

    /**
     * 查询用户购物车中的指定商品，加购时用于累加数量。
     *
     * @param userId  用户 id
     * @param goodsId 商品 id
     * @return 购物车条目，不存在时返回 null
     */
    ShoppingCart selectByUserGoods(@Param("userId") Long userId, @Param("goodsId") Long goodsId);

    /**
     * 修改购物车商品数量。
     *
     * @param cartItemId 购物车条目 id
     * @param goodsCount 新数量
     * @return 影响行数
     */
    int updateCount(@Param("cartItemId") Long cartItemId, @Param("goodsCount") Integer goodsCount);

    /**
     * 按用户批量删除购物车条目，条件带 userId 避免删到别人的记录。
     *
     * @param userId 用户 id
     * @param ids    购物车条目 id 列表
     * @return 影响行数
     */
    int deleteByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /**
     * 查询用户的购物车记录。
     *
     * @param userId 用户 id
     * @return 购物车条目列表
     */
    List<ShoppingCart> selectByUser(@Param("userId") Long userId);

    /**
     * 查询购物车展示数据，关联商品名称、价格和库存。
     *
     * @param userId 用户 id
     * @return 购物车展示列表
     */
    List<CartVO> selectCartVOList(@Param("userId") Long userId);
}
