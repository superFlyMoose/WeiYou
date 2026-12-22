package com.weiyou.mall.module.user.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.UserAddress;
import com.weiyou.mall.module.user.mapper.UserAddressMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 收货地址服务，改动前先校验地址是否属于当前用户。
 */
@Service
public class AddressService {

    @Autowired
    private UserAddressMapper addressMapper;

    public List<UserAddress> list(Long userId) {
        return addressMapper.selectByUser(userId);
    }

    public UserAddress detail(Long addressId, Long userId) {
        UserAddress address = addressMapper.selectById(addressId);
        if (address != null && !address.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        return address;
    }

    public void add(UserAddress address) {
        if (address.getDefaultFlag() == null) {
            address.setDefaultFlag(0);
        }
        if (address.getDefaultFlag() == 1) {
            addressMapper.clearDefault(address.getUserId());
        }
        addressMapper.insert(address);
    }

    public void update(UserAddress address, Long userId) {
        UserAddress exist = addressMapper.selectById(address.getAddressId());
        if (exist == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "地址不存在");
        }
        if (!exist.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        // 以登录态为准，覆盖请求体里的 userId
        address.setUserId(userId);
        if (address.getDefaultFlag() != null && address.getDefaultFlag() == 1) {
            addressMapper.clearDefault(address.getUserId());
        }
        addressMapper.updateById(address);
    }

    public void delete(Long addressId, Long userId) {
        UserAddress exist = addressMapper.selectById(addressId);
        if (exist == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "地址不存在");
        }
        if (!exist.getUserId().equals(userId)) {
            throw new BizException(ResultCode.PERMISSION_DENIED);
        }
        addressMapper.deleteById(addressId);
    }

    public void setDefault(Long addressId, Long userId) {
        addressMapper.clearDefault(userId);
        addressMapper.setDefault(addressId);
    }
}
