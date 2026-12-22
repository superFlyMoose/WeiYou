package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 后台管理员账号。
 */
@Data
@TableName("weiyou_admin_user")
public class AdminUser {
    @TableId
    private Long adminUserId;
    private String loginUserName;
    /** 密码哈希（BCrypt） */
    private String loginPassword;
    private String nickName;
    /** 是否锁定：0 否，1 是 */
    private Integer locked;
    private Date createTime;
}
