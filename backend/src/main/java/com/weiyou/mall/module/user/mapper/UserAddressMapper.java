package com.weiyou.mall.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.UserAddress;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 收货地址 Mapper，切换默认地址时先清空该用户的默认标记。
 */
public interface UserAddressMapper extends BaseMapper<UserAddress> {

    /**
     * 查询用户的收货地址，默认地址排在前面。
     *
     * @param userId 用户 id
     * @return 收货地址列表
     */
    List<UserAddress> selectByUser(@Param("userId") Long userId);

    /**
     * 清空该用户的默认地址标记。
     *
     * @param userId 用户 id
     * @return 影响行数
     */
    int clearDefault(@Param("userId") Long userId);

    /**
     * 将指定地址设为默认。
     *
     * @param addressId 地址 id
     * @return 影响行数
     */
    int setDefault(@Param("addressId") Long addressId);
}
