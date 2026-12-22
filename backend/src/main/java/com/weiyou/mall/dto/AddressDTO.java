package com.weiyou.mall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 收货地址新增/更新入参。
 * userId 由服务端从登录态取，不从入参接收，防止改到别人的地址。
 */
@Data
public class AddressDTO {

    /** 更新时必填；新增时不传 */
    private Long addressId;

    @NotBlank(message = "收货人不能为空")
    @Size(max = 20, message = "收货人名称过长")
    private String userName;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误")
    private String userPhone;

    @NotBlank(message = "省份不能为空")
    private String provinceName;

    @NotBlank(message = "城市不能为空")
    private String cityName;

    @NotBlank(message = "详细地址不能为空")
    @Size(max = 100, message = "详细地址过长")
    private String detailAddress;

    /** 是否默认：0 否，1 是 */
    @Min(value = 0, message = "默认标识不合法")
    private Integer defaultFlag;
}
