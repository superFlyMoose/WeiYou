package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 后台权限点。
 */
@Data
@TableName("weiyou_permission")
public class Permission {
    @TableId
    private Long permissionId;
    private String permissionName;
    /** 权限标识，如 PERM_GOODS_MANAGE */
    private String permissionKey;
    private String remark;
    private Date createTime;
}
