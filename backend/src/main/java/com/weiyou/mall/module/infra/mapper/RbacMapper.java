package com.weiyou.mall.module.infra.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * RBAC 查询，按管理员加载其角色标识和权限标识。
 */
@Mapper
public interface RbacMapper {

    /**
     * 查询管理员的角色标识。
     *
     * @param adminUserId 管理员 id
     * @return 角色标识列表，如 SUPER_ADMIN
     */
    List<String> selectRoleKeysByAdmin(@Param("adminUserId") Long adminUserId);

    /**
     * 查询管理员的权限标识。
     *
     * @param adminUserId 管理员 id
     * @return 权限标识列表
     */
    List<String> selectPermKeysByAdmin(@Param("adminUserId") Long adminUserId);
}
