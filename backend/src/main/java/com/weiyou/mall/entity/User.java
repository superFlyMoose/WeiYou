package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.Date;

/**
 * C 端用户，与 weiyou_user 表一一对应。
 * 对外返回统一用 {@link com.weiyou.mall.vo.UserVO}；passwordMd5 上的 {@code @JsonIgnore} 是防误序列化的兜底。
 */
@Data
@TableName("weiyou_user")
public class User {
    @TableId
    private Long userId;
    private String nickName;
    private String loginName;
    /** BCrypt 哈希，老 MD5 账户登录时自动升级 */
    @JsonIgnore
    private String passwordMd5;
    private String introduceSign;
    /** 逻辑删除：0 未删，1 已删 */
    @TableLogic
    private Integer isDeleted;
    /** 是否锁定：0 否，1 是 */
    private Integer locked;
    /** 注册时间 */
    private Date createTime;
}
