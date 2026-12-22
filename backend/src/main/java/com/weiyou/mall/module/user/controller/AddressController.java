package com.weiyou.mall.module.user.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.dto.AddressDTO;
import com.weiyou.mall.entity.UserAddress;
import com.weiyou.mall.module.user.service.AddressService;
import com.weiyou.mall.vo.AddressVO;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 收货地址接口，读写的地址都限定在当前登录用户下。
 */
@RestController
@RequestMapping("/api/c/address")
public class AddressController {

    @Autowired
    private AddressService addressService;

    @GetMapping("/list")
    public Result<List<AddressVO>> list(@RequestAttribute("userId") Long userId) {
        return Result.success(addressService.list(userId).stream()
                .map(a -> {
                    AddressVO vo = new AddressVO();
                    BeanUtils.copyProperties(a, vo);
                    return vo;
                })
                .collect(Collectors.toList()));
    }

    @GetMapping("/detail/{addressId}")
    public Result<AddressVO> detail(@RequestAttribute("userId") Long userId,
                                    @PathVariable Long addressId) {
        UserAddress address = addressService.detail(addressId, userId);
        AddressVO vo = new AddressVO();
        BeanUtils.copyProperties(address, vo);
        return Result.success(vo);
    }

    @PostMapping("/add")
    public Result<Void> add(@RequestAttribute("userId") Long userId,
                            @Valid @RequestBody AddressDTO dto) {
        UserAddress address = new UserAddress();
        BeanUtils.copyProperties(dto, address);
        address.setUserId(userId);
        addressService.add(address);
        return Result.success();
    }

    @PostMapping("/update")
    public Result<Void> update(@RequestAttribute("userId") Long userId,
                               @Valid @RequestBody AddressDTO dto) {
        UserAddress address = new UserAddress();
        BeanUtils.copyProperties(dto, address);
        address.setUserId(userId);
        addressService.update(address, userId);
        return Result.success();
    }

    @PostMapping("/delete")
    public Result<Void> delete(@RequestAttribute("userId") Long userId,
                               @RequestParam Long addressId) {
        addressService.delete(addressId, userId);
        return Result.success();
    }

    /** 设为默认地址，该用户其他地址的默认标记会被清掉 */
    @PostMapping("/setDefault")
    public Result<Void> setDefault(@RequestAttribute("userId") Long userId,
                                   @RequestParam Long addressId) {
        addressService.setDefault(addressId, userId);
        return Result.success();
    }
}
