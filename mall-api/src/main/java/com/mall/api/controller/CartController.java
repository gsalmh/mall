package com.mall.api.controller;

import com.mall.api.dto.CartAddRequest;
import com.mall.api.dto.CartUpdateRequest;
import com.mall.api.dto.CheckAllRequest;
import com.mall.api.security.LoginUser;
import com.mall.api.service.CartService;
import com.mall.api.vo.CartVO;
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

@Tag(name = "购物车")
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @Operation(summary = "购物车列表")
    @GetMapping
    public R<CartVO> list() {
        return R.ok(cartService.list(LoginUser.currentUserId()));
    }

    @Operation(summary = "加入购物车")
    @PostMapping
    public R<Void> add(@Valid @RequestBody CartAddRequest req) {
        cartService.add(LoginUser.currentUserId(), req);
        return R.ok();
    }

    @Operation(summary = "修改购物车项（数量/勾选）")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody CartUpdateRequest req) {
        cartService.update(LoginUser.currentUserId(), id, req);
        return R.ok();
    }

    @Operation(summary = "删除购物车项")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        cartService.delete(LoginUser.currentUserId(), id);
        return R.ok();
    }

    @Operation(summary = "全选/取消全选")
    @PutMapping("/check-all")
    public R<Void> checkAll(@Valid @RequestBody CheckAllRequest req) {
        cartService.checkAll(LoginUser.currentUserId(), req.checked());
        return R.ok();
    }
}
