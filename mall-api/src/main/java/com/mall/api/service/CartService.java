package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.api.dto.CartAddRequest;
import com.mall.api.dto.CartUpdateRequest;
import com.mall.api.entity.CartItem;
import com.mall.api.entity.Product;
import com.mall.api.mapper.CartItemMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.vo.CartItemVO;
import com.mall.api.vo.CartVO;
import com.mall.common.exception.BizException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CartService {

    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;

    public CartService(CartItemMapper cartItemMapper, ProductMapper productMapper) {
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
    }

    public CartVO list(Long userId) {
        List<CartItem> items = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .orderByDesc(CartItem::getId));
        if (items.isEmpty()) {
            return new CartVO(Collections.emptyList(), 0, 0, BigDecimal.ZERO);
        }
        List<Long> productIds = items.stream().map(CartItem::getProductId).distinct().toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<CartItemVO> vos = new ArrayList<>();
        int totalQuantity = 0;
        int checkedCount = 0;
        BigDecimal checkedAmount = BigDecimal.ZERO;
        for (CartItem item : items) {
            Product p = productMap.get(item.getProductId());
            int qty = item.getQuantity();
            totalQuantity += qty;
            if (p == null) {
                vos.add(new CartItemVO(item.getId(), item.getProductId(), "商品已删除", null,
                        BigDecimal.ZERO, 0, 0, qty, 0, BigDecimal.ZERO));
                continue;
            }
            boolean available = p.getStatus() != null && p.getStatus() == 1;
            int checked = available ? (item.getChecked() == null ? 0 : item.getChecked()) : 0;
            BigDecimal subtotal = p.getPrice().multiply(BigDecimal.valueOf(qty));
            if (checked == 1) {
                checkedCount += qty;
                checkedAmount = checkedAmount.add(subtotal);
            }
            vos.add(new CartItemVO(item.getId(), p.getId(), p.getName(), p.getMainImage(), p.getPrice(),
                    p.getStock(), p.getStatus(), qty, checked, subtotal));
        }
        return new CartVO(vos, totalQuantity, checkedCount, checkedAmount);
    }

    public void add(Long userId, CartAddRequest req) {
        Product p = productMapper.selectById(req.productId());
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw BizException.notFound("商品不存在或已下架");
        }
        CartItem existing = cartItemMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getProductId, req.productId()));
        int newQty = req.quantity() + (existing == null ? 0 : existing.getQuantity());
        if (newQty > p.getStock()) {
            throw BizException.conflict("库存不足，当前库存 " + p.getStock());
        }
        if (existing == null) {
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(req.productId());
            item.setQuantity(req.quantity());
            item.setChecked(1);
            cartItemMapper.insert(item);
        } else {
            existing.setQuantity(newQty);
            existing.setChecked(1);
            cartItemMapper.updateById(existing);
        }
    }

    public void update(Long userId, Long id, CartUpdateRequest req) {
        CartItem item = getOwned(userId, id);
        if (req.quantity() != null) {
            Product p = productMapper.selectById(item.getProductId());
            if (p == null || p.getStatus() == null || p.getStatus() != 1) {
                throw BizException.conflict("商品已下架");
            }
            if (req.quantity() > p.getStock()) {
                throw BizException.conflict("库存不足，当前库存 " + p.getStock());
            }
            item.setQuantity(req.quantity());
        }
        if (req.checked() != null) {
            item.setChecked(req.checked() == 1 ? 1 : 0);
        }
        cartItemMapper.updateById(item);
    }

    public void delete(Long userId, Long id) {
        CartItem item = getOwned(userId, id);
        cartItemMapper.deleteById(item.getId());
    }

    public void checkAll(Long userId, Integer checked) {
        List<CartItem> items = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId));
        for (CartItem item : items) {
            item.setChecked(checked == 1 ? 1 : 0);
            cartItemMapper.updateById(item);
        }
    }

    private CartItem getOwned(Long userId, Long id) {
        CartItem item = cartItemMapper.selectById(id);
        if (item == null || !item.getUserId().equals(userId)) {
            throw BizException.notFound("购物车项不存在");
        }
        return item;
    }
}
