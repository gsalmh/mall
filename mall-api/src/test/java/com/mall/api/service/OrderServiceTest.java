package com.mall.api.service;

import com.mall.api.dto.OrderCreateRequest;
import com.mall.api.entity.Address;
import com.mall.api.entity.CartItem;
import com.mall.api.entity.Product;
import com.mall.api.mapper.CartItemMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.vo.OrderVO;
import com.mall.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class OrderServiceTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductMapper productMapper;
    @Autowired
    private CartItemMapper cartItemMapper;
    @Autowired
    private AddressService addressService;

    private Product createProduct(int stock) {
        Product p = new Product();
        p.setCategoryId(11L);
        p.setName("测试商品");
        p.setMainImage("/seed/p1.svg");
        p.setPrice(new BigDecimal("100.00"));
        p.setStock(stock);
        p.setSales(0);
        p.setStatus(1);
        p.setVersion(0);
        productMapper.insert(p);
        return p;
    }

    private Address createAddress(Long userId) {
        Address a = new Address();
        a.setUserId(userId);
        a.setReceiverName("测试收货人");
        a.setPhone("13800001111");
        a.setProvince("北京市");
        a.setCity("北京市");
        a.setDistrict("海淀区");
        a.setDetail("测试街道 1 号");
        a.setIsDefault(1);
        addressService.create(userId, new com.mall.api.dto.AddressRequest(
                a.getReceiverName(), a.getPhone(), a.getProvince(), a.getCity(), a.getDistrict(), a.getDetail(), 1));
        return addressService.list(userId).get(0);
    }

    @Test
    void createOrderDeductsStockAndClearsCart() {
        long userId = 9001L;
        Product p = createProduct(5);
        Address addr = createAddress(userId);

        CartItem ci = new CartItem();
        ci.setUserId(userId);
        ci.setProductId(p.getId());
        ci.setQuantity(2);
        ci.setChecked(1);
        cartItemMapper.insert(ci);

        OrderVO order = orderService.create(userId, new OrderCreateRequest(addr.getId(), null, null, null));

        assertNotNull(order.orderNo());
        assertEquals("PENDING_PAY", order.status());
        assertEquals(new BigDecimal("200.00"), order.payAmount());
        Product after = productMapper.selectById(p.getId());
        assertEquals(3, after.getStock());
        assertEquals(2, after.getSales());
        assertEquals(0L, cartItemMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)));
    }

    @Test
    void createOrderWithInsufficientStockFailsAndKeepsStock() {
        long userId = 9002L;
        Product p = createProduct(1);
        Address addr = createAddress(userId);

        BizException e = assertThrows(BizException.class, () -> orderService.create(userId,
                new OrderCreateRequest(addr.getId(), null, p.getId(), 2)));
        assertEquals(409, e.getCode());
        assertEquals(1, productMapper.selectById(p.getId()).getStock());
    }

    @Test
    void payShipConfirmFlow() {
        long userId = 9003L;
        Product p = createProduct(5);
        Address addr = createAddress(userId);

        OrderVO order = orderService.create(userId, new OrderCreateRequest(addr.getId(), null, p.getId(), 1));
        String orderNo = order.orderNo();

        assertEquals("PAID", orderService.pay(userId, orderNo).status());
        // 重复支付幂等
        assertEquals("PAID", orderService.pay(userId, orderNo).status());
        // 已支付订单不可取消
        BizException cancelEx = assertThrows(BizException.class, () -> orderService.cancel(userId, orderNo));
        assertEquals(409, cancelEx.getCode());
        // 未发货不可确认收货
        BizException confirmEx = assertThrows(BizException.class, () -> orderService.confirm(userId, orderNo));
        assertEquals(409, confirmEx.getCode());

        orderService.ship(orderNo);
        assertEquals("SHIPPED", orderService.adminDetail(orderNo).status());
        orderService.confirm(userId, orderNo);
        assertEquals("COMPLETED", orderService.myOrderDetail(userId, orderNo).status());
    }

    @Test
    void cancelRestoresStockAndSales() {
        long userId = 9004L;
        Product p = createProduct(5);
        Address addr = createAddress(userId);

        OrderVO order = orderService.create(userId, new OrderCreateRequest(addr.getId(), null, p.getId(), 3));
        assertEquals(2, productMapper.selectById(p.getId()).getStock());

        orderService.cancel(userId, order.orderNo());
        assertEquals("CANCELLED", orderService.myOrderDetail(userId, order.orderNo()).status());
        Product after = productMapper.selectById(p.getId());
        assertEquals(5, after.getStock());
        assertEquals(0, after.getSales());

        // 已取消订单不可支付
        BizException e = assertThrows(BizException.class, () -> orderService.pay(userId, order.orderNo()));
        assertEquals(409, e.getCode());
    }

    @Test
    void otherUserCannotAccessOrder() {
        long owner = 9005L;
        Product p = createProduct(2);
        Address addr = createAddress(owner);
        OrderVO order = orderService.create(owner, new OrderCreateRequest(addr.getId(), null, p.getId(), 1));

        BizException e = assertThrows(BizException.class, () -> orderService.myOrderDetail(9999L, order.orderNo()));
        assertEquals(404, e.getCode());
    }
}
