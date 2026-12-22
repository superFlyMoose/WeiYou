package com.weiyou.mall.vo;

import lombok.Data;

import java.util.Date;

/**
 * 收货地址出参，不含 userId。
 */
@Data
public class AddressVO {
    private Long addressId;
    private String userName;
    private String userPhone;
    private String provinceName;
    private String cityName;
    private String detailAddress;
    /** 是否默认：0 否，1 是 */
    private Integer defaultFlag;
    private Date createTime;
}
