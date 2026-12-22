package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;

/**
 * 收货地址。
 */
@Data
@TableName("weiyou_user_address")
public class UserAddress extends BaseEntity {
    @TableId
    private Long addressId;
    private Long userId;
    /** 收货人姓名 */
    private String userName;
    private String userPhone;
    private String provinceName;
    private String cityName;
    private String detailAddress;
    /** 是否默认：0 否，1 是 */
    private Integer defaultFlag;
}
