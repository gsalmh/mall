package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mall.api.dto.AddressRequest;
import com.mall.api.entity.Address;
import com.mall.api.mapper.AddressMapper;
import com.mall.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AddressService {

    private final AddressMapper addressMapper;

    public AddressService(AddressMapper addressMapper) {
        this.addressMapper = addressMapper;
    }

    public List<Address> list(Long userId) {
        return addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId)
                .orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getId));
    }

    @Transactional
    public Address create(Long userId, AddressRequest req) {
        int isDefault = req.isDefault() != null && req.isDefault() == 1 ? 1 : 0;
        if (isDefault == 1) {
            clearDefault(userId);
        }
        Address a = new Address();
        a.setUserId(userId);
        apply(a, req);
        a.setIsDefault(isDefault);
        addressMapper.insert(a);
        return a;
    }

    @Transactional
    public Address update(Long userId, Long id, AddressRequest req) {
        Address a = getOwned(userId, id);
        int isDefault = req.isDefault() != null ? (req.isDefault() == 1 ? 1 : 0) : a.getIsDefault();
        if (isDefault == 1) {
            clearDefault(userId);
        }
        apply(a, req);
        a.setIsDefault(isDefault);
        addressMapper.updateById(a);
        return a;
    }

    public void delete(Long userId, Long id) {
        Address a = getOwned(userId, id);
        addressMapper.deleteById(a.getId());
    }

    public Address getOwned(Long userId, Long id) {
        Address a = addressMapper.selectById(id);
        if (a == null || !a.getUserId().equals(userId)) {
            throw BizException.notFound("地址不存在");
        }
        return a;
    }

    private void clearDefault(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId)
                .set(Address::getIsDefault, 0));
    }

    private void apply(Address a, AddressRequest req) {
        a.setReceiverName(req.receiverName());
        a.setPhone(req.phone());
        a.setProvince(req.province());
        a.setCity(req.city());
        a.setDistrict(req.district());
        a.setDetail(req.detail());
    }
}
