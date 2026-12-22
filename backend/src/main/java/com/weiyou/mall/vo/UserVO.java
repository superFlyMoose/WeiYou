package com.weiyou.mall.vo;

import lombok.Data;

import java.util.Date;

/**
 * 用户信息出参，只返回展示字段。
 * 密码哈希、是否锁定、逻辑删除标记都不对外暴露。
 */
@Data
public class UserVO {

    private Long userId;
    private String nickName;
    private String loginName;
    private String introduceSign;
    private Date createTime;
}
