package com.weiyou.mall.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.AdminUser;
import org.apache.ibatis.annotations.Param;

/**
 * 管理员账号 Mapper，登录时按用户名查记录。
 */
public interface AdminUserMapper extends BaseMapper<AdminUser> {

    /**
     * 按用户名查询管理员账号。
     *
     * @param loginUserName 登录用户名
     * @return 管理员账号，不存在时返回 null
     */
    AdminUser selectByLoginName(@Param("loginUserName") String loginUserName);
}
