package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 后台角色。
 */
@Data
@TableName("weiyou_role")
public class Role {
    @TableId
    private Long roleId;
    private String roleName;
    /** 角色标识，如 SUPER_ADMIN */
    private String roleKey;
    private String remark;
    private Date createTime;
}
