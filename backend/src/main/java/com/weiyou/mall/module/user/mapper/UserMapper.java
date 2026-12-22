package com.weiyou.mall.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.User;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * C 端用户 Mapper，登录按 loginName 查询。
 */
public interface UserMapper extends BaseMapper<User> {

    /**
     * 按登录名查询用户，登录和注册重名校验使用。
     *
     * @param loginName 登录名
     * @return 用户，不存在时返回 null
     */
    User selectByLoginName(@Param("loginName") String loginName);

    /**
     * 查询全部 C 端用户。
     *
     * @return 用户列表
     */
    List<User> selectAll();
}
