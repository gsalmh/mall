package com.mall.api.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.api.dto.OrderCreateRequest;
import com.mall.api.entity.Address;
import com.mall.api.entity.CartItem;
import com.mall.api.entity.Order;
import com.mall.api.entity.OrderItem;
import com.mall.api.entity.Payment;
import com.mall.api.entity.Product;
import com.mall.api.exception.OrderTimeoutException;
import com.mall.api.mapper.CartItemMapper;
import com.mall.api.mapper.OrderItemMapper;
import com.mall.api.mapper.OrderMapper;
import com.mall.api.mapper.PaymentMapper;
import com.mall.api.mapper.ProductMapper;
import com.mall.api.vo.OrderVO;
import com.mall.common.enums.OrderStatus;
import com.mall.common.exception.BizException;
import com.mall.common.result.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final int TIMEOUT_MINUTES = 30;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final PaymentMapper paymentMapper;
    private final AddressService addressService;
    private final ProductService productService;

    public OrderService(OrderMapper orderMapper, OrderItemMapper orderItemMapper, CartItemMapper cartItemMapper,
                        ProductMapper productMapper, PaymentMapper paymentMapper, AddressService addressService,
                        ProductService productService) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
        this.paymentMapper = paymentMapper;
        this.addressService = addressService;
        this.productService = productService;
    }

    @Transactional
    public OrderVO create(Long userId, OrderCreateRequest req) {
        Address address = addressService.getOwned(userId, req.addressId());

        List<OrderItem> toInsert = new ArrayList<>();
        List<Long> cartIdsToDelete = new ArrayList<>();
        List<Long> evictIds = new ArrayList<>();

        if (req.productId() != null) {
            int qty = req.quantity() == null ? 1 : req.quantity();
            if (qty < 1) {
                throw new BizException(400, "购买数量至少为1");
            }
            Product p = productMapper.selectById(req.productId());
            if (p == null || p.getStatus() == null || p.getStatus() != 1) {
                throw BizException.notFound("商品不存在或已下架");
            }
            toInsert.add(buildItem(p, qty));
            evictIds.add(p.getId());
        } else {
            List<CartItem> cartItems;
            if (req.cartItemIds() != null && !req.cartItemIds().isEmpty()) {
                cartItems = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .in(CartItem::getId, req.cartItemIds()));
                if (cartItems.size() != req.cartItemIds().stream().distinct().count()) {
                    throw BizException.notFound("购物车项不存在");
                }
            } else {
                cartItems = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .eq(CartItem::getChecked, 1));
            }
            if (cartItems.isEmpty()) {
                throw new BizException(400, "请选择要结算的商品");
            }
            for (CartItem ci : cartItems) {
                Product p = productMapper.selectById(ci.getProductId());
                if (p == null || p.getStatus() == null || p.getStatus() != 1) {
                    throw BizException.conflict("购物车中存在已下架商品，请移除后重试");
                }
                if (ci.getQuantity() == null || ci.getQuantity() < 1) {
                    throw new BizException(400, "商品数量不合法");
                }
                toInsert.add(buildItem(p, ci.getQuantity()));
                cartIdsToDelete.add(ci.getId());
                evictIds.add(p.getId());
            }
        }

        // 原子扣减库存（防超卖）
        for (OrderItem item : toInsert) {
            int rows = productMapper.deductStock(item.getProductId(), item.getQuantity());
            if (rows == 0) {
                throw BizException.conflict("商品「" + item.getProductName() + "」库存不足或已下架");
            }
        }

        BigDecimal total = toInsert.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setTotalAmount(total);
        order.setPayAmount(total);
        order.setStatus(OrderStatus.PENDING_PAY.name());
        order.setReceiverName(address.getReceiverName());
        order.setReceiverPhone(address.getPhone());
        order.setReceiverAddress(address.getProvince() + address.getCity() + address.getDistrict() + address.getDetail());
        orderMapper.insert(order);

        for (OrderItem item : toInsert) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        if (!cartIdsToDelete.isEmpty()) {
            cartItemMapper.deleteByIds(cartIdsToDelete);
        }
        evictIds.forEach(productService::evictCache);

        Order created = orderMapper.selectById(order.getId());
        return OrderVO.from(created, toInsert);
    }

    public PageResult<OrderVO> myOrders(Long userId, String status, int page, int size) {
        page = Math.max(page, 1);
        size = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getId);
        if (status != null && !status.isBlank()) {
            if (!OrderStatus.isValid(status)) {
                throw new BizException(400, "订单状态不合法");
            }
            wrapper.eq(Order::getStatus, status);
        }
        Page<Order> result = orderMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(toVOs(result.getRecords()), result.getTotal(), page, size);
    }

    public OrderVO myOrderDetail(Long userId, String orderNo) {
        Order order = getOwned(userId, orderNo);
        return OrderVO.from(order, itemsOf(order.getId()));
    }

    @Transactional(noRollbackFor = OrderTimeoutException.class)
    public OrderVO pay(Long userId, String orderNo) {
        Order order = getOwned(userId, orderNo);
        if (OrderStatus.PAID.name().equals(order.getStatus())) {
            return OrderVO.from(order, itemsOf(order.getId()));
        }
        if (!OrderStatus.PENDING_PAY.name().equals(order.getStatus())) {
            throw BizException.conflict("当前订单状态不可支付");
        }
        LocalDateTime now = LocalDateTime.now();
        if (order.getCreateTime() != null && order.getCreateTime().plusMinutes(TIMEOUT_MINUTES).isBefore(now)) {
            doCancel(order);
            throw new OrderTimeoutException("订单已超时取消，请重新下单");
        }
        boolean updated = updateStatus(order.getId(), OrderStatus.PENDING_PAY, OrderStatus.PAID,
                w -> w.set(Order::getPayTime, now));
        if (!updated) {
            throw BizException.conflict("订单状态已变更，请刷新后重试");
        }
        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setOrderNo(order.getOrderNo());
        payment.setPayNo(generatePayNo());
        payment.setAmount(order.getPayAmount());
        payment.setStatus("SUCCESS");
        payment.setPayTime(now);
        paymentMapper.insert(payment);

        Order fresh = orderMapper.selectById(order.getId());
        return OrderVO.from(fresh, itemsOf(order.getId()));
    }

    @Transactional
    public void cancel(Long userId, String orderNo) {
        Order order = getOwned(userId, orderNo);
        if (!OrderStatus.PENDING_PAY.name().equals(order.getStatus())) {
            throw BizException.conflict("仅待支付订单可取消");
        }
        doCancel(order);
    }

    @Transactional
    public void confirm(Long userId, String orderNo) {
        Order order = getOwned(userId, orderNo);
        boolean updated = updateStatus(order.getId(), OrderStatus.SHIPPED, OrderStatus.COMPLETED,
                w -> w.set(Order::getCompleteTime, LocalDateTime.now()));
        if (!updated) {
            throw BizException.conflict("仅已发货订单可确认收货");
        }
    }

    public PageResult<OrderVO> adminPage(String status, String orderNo, int page, int size) {
        page = Math.max(page, 1);
        size = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .orderByDesc(Order::getId);
        if (status != null && !status.isBlank()) {
            if (!OrderStatus.isValid(status)) {
                throw new BizException(400, "订单状态不合法");
            }
            wrapper.eq(Order::getStatus, status);
        }
        if (orderNo != null && !orderNo.isBlank()) {
            wrapper.like(Order::getOrderNo, orderNo.trim());
        }
        Page<Order> result = orderMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(toVOs(result.getRecords()), result.getTotal(), page, size);
    }

    public OrderVO adminDetail(String orderNo) {
        Order order = getByOrderNo(orderNo);
        return OrderVO.from(order, itemsOf(order.getId()));
    }

    @Transactional
    public void ship(String orderNo) {
        Order order = getByOrderNo(orderNo);
        boolean updated = updateStatus(order.getId(), OrderStatus.PAID, OrderStatus.SHIPPED,
                w -> w.set(Order::getShipTime, LocalDateTime.now()));
        if (!updated) {
            throw BizException.conflict("仅已支付订单可发货");
        }
    }

    /**
     * 超时未支付订单自动取消（独立事务，供定时任务逐单调用）
     */
    @Transactional
    public boolean cancelTimeoutOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !OrderStatus.PENDING_PAY.name().equals(order.getStatus())) {
            return false;
        }
        if (order.getCreateTime() == null || !order.getCreateTime().plusMinutes(TIMEOUT_MINUTES).isBefore(LocalDateTime.now())) {
            return false;
        }
        doCancel(order);
        return true;
    }

    public List<Order> findTimeoutOrders() {
        return orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getStatus, OrderStatus.PENDING_PAY.name())
                .lt(Order::getCreateTime, LocalDateTime.now().minusMinutes(TIMEOUT_MINUTES)));
    }

    private void doCancel(Order order) {
        boolean updated = updateStatus(order.getId(), OrderStatus.PENDING_PAY, OrderStatus.CANCELLED,
                w -> w.set(Order::getCancelTime, LocalDateTime.now()));
        if (!updated) {
            throw BizException.conflict("订单状态已变更，请刷新后重试");
        }
        for (OrderItem item : itemsOf(order.getId())) {
            productMapper.restoreStock(item.getProductId(), item.getQuantity());
            productService.evictCache(item.getProductId());
        }
        log.info("订单 {} 已取消，库存已回滚", order.getOrderNo());
    }

    private boolean updateStatus(Long orderId, OrderStatus from, OrderStatus to,
                                 java.util.function.Consumer<LambdaUpdateWrapper<Order>> extra) {
        LambdaUpdateWrapper<Order> wrapper = new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, from.name())
                .set(Order::getStatus, to.name());
        if (extra != null) {
            extra.accept(wrapper);
        }
        return orderMapper.update(null, wrapper) > 0;
    }

    private OrderItem buildItem(Product p, int qty) {
        OrderItem item = new OrderItem();
        item.setProductId(p.getId());
        item.setProductName(p.getName());
        item.setProductImage(p.getMainImage());
        item.setPrice(p.getPrice());
        item.setQuantity(qty);
        item.setSubtotal(p.getPrice().multiply(BigDecimal.valueOf(qty)));
        return item;
    }

    private Order getOwned(Long userId, String orderNo) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo)
                .eq(Order::getUserId, userId));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        return order;
    }

    private Order getByOrderNo(String orderNo) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        return order;
    }

    private List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
    }

    private List<OrderVO> toVOs(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemMap = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds)).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
        return orders.stream()
                .map(o -> OrderVO.from(o, itemMap.getOrDefault(o.getId(), List.of())))
                .toList();
    }

    private String generateOrderNo() {
        return "M" + LocalDateTime.now().format(NO_FMT) + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }

    private String generatePayNo() {
        return "PAY" + LocalDateTime.now().format(NO_FMT) + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
