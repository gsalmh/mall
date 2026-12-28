package com.mall.api.controller;

import com.mall.api.dto.AddressRequest;
import com.mall.api.entity.Address;
import com.mall.api.security.LoginUser;
import com.mall.api.service.AddressService;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "收货地址")
@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @Operation(summary = "地址列表")
    @GetMapping
    public R<List<Address>> list() {
        return R.ok(addressService.list(LoginUser.currentUserId()));
    }

    @Operation(summary = "新增地址")
    @PostMapping
    public R<Address> create(@Valid @RequestBody AddressRequest req) {
        return R.ok(addressService.create(LoginUser.currentUserId(), req));
    }

    @Operation(summary = "修改地址")
    @PutMapping("/{id}")
    public R<Address> update(@PathVariable Long id, @Valid @RequestBody AddressRequest req) {
        return R.ok(addressService.update(LoginUser.currentUserId(), id, req));
    }

    @Operation(summary = "删除地址")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        addressService.delete(LoginUser.currentUserId(), id);
        return R.ok();
    }
}
