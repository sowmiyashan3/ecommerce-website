package com.mart_clone.order_service.service;

import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.security.AuthenticatedUser;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.ApiException;
import com.mart_clone.order_service.dto.AddressInfo;
import com.mart_clone.order_service.dto.CreateOrderRequest;
import com.mart_clone.order_service.dto.OrderDTO;
import com.mart_clone.order_service.dto.OrderItemDTO;
import com.mart_clone.order_service.dto.ProductInfo;
import com.mart_clone.order_service.event.OrderCreatedEvent;
import com.mart_clone.order_service.model.Order;
import com.mart_clone.order_service.model.OrderItem;
import com.mart_clone.order_service.model.ShippingAddress;
import com.mart_clone.order_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ServiceClient serviceClient;
    private final EventPublisher eventPublisher;
    private final OrderStatusHistory statusHistory;

    /**
     * Places an order for the logged-in user.
     * Shows both ways services share information:
     *  - synchronous HTTP: prices from product-service, address from user-service;
     *  - asynchronous event: "order placed" goes to SNS, which fans it out to everything
     *    that reacts later (confirmation email, stock update).
     */
    @Transactional
    public OrderDTO createOrder(CreateOrderRequest request) {
        AuthenticatedUser user = CurrentUser.get();

        // Merge duplicate lines for the same product.
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        request.items().forEach(i -> quantities.merge(i.productId(), i.quantity(), Integer::sum));

        Order order = Order.builder()
            .userId(user.userId())
            .status(Order.Status.PENDING)
            .shippingAddressId(request.shippingAddressId())
            .shippingAddress(resolveAddress(user.userId(), request))
            .totalAmount(BigDecimal.ZERO)
            .build();

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> line : quantities.entrySet()) {
            ProductInfo product = serviceClient.get("product", "/" + line.getKey(), ProductInfo.class);
            if (product == null || !Boolean.TRUE.equals(product.isActive())) {
                throw ApiException.badRequest("Product " + line.getKey() + " is not available");
            }
            // Stock is lowered later by the "order placed" event, so this is a friendly early
            // check, not a guarantee (two shoppers buying the last item at the same moment can both pass).
            if (product.stockQuantity() != null && product.stockQuantity() < line.getValue()) {
                throw ApiException.badRequest(product.stockQuantity() == 0
                    ? product.name() + " is out of stock"
                    : "Only " + product.stockQuantity() + " left of " + product.name());
            }
            order.getItems().add(OrderItem.builder()
                .order(order)
                .productId(product.id())
                .productName(product.name())
                .productImage(product.primaryImage())
                .quantity(line.getValue())
                .price(product.price())
                .build());
            total = total.add(product.price().multiply(BigDecimal.valueOf(line.getValue())));
        }
        order.setTotalAmount(total);
        order = orderRepository.save(order);

        statusHistory.record(order.getId(), user.userId(), order.getStatus().name(), "order-service");
        eventPublisher.publishOrderCreated(new OrderCreatedEvent(order.getId(), user.userId(), user.email(),
            order.getTotalAmount(), order.getCreatedAt(),
            order.getItems().stream()
                .map(i -> new OrderCreatedEvent.Item(i.getProductId(), i.getProductName(), i.getQuantity(), i.getPrice()))
                .toList()));

        log.info("Created order {} for user {} total {}", order.getId(), user.userId(), total);
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public List<OrderDTO> getUserOrders(Long userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toDto).toList();
    }

    /** Returns the order only if it belongs to the caller (or the caller is an admin). */
    @Transactional(readOnly = true)
    public OrderDTO getOrderForCurrentUser(Long orderId) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> ApiException.notFound("Order not found"));
        AuthenticatedUser user = CurrentUser.get();
        if (!Objects.equals(order.getUserId(), user.userId()) && !user.isAdmin()) {
            throw ApiException.notFound("Order not found");
        }
        return toDto(order);
    }

    /** Called by payment-service (internal endpoint) after a payment attempt. */
    @Transactional
    public void updateStatus(Long orderId, String status) {
        Order.Status newStatus;
        try {
            newStatus = Order.Status.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown status " + status);
        }
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (order.getStatus() == Order.Status.PAID) {
            throw ApiException.conflict("Order is already paid");
        }
        order.setStatus(newStatus);
        statusHistory.record(orderId, order.getUserId(), newStatus.name(), "payment-service");
    }

    private ShippingAddress resolveAddress(Long userId, CreateOrderRequest request) {
        if (request.shippingAddressId() != null) {
            AddressInfo a = serviceClient.get("user", "/" + userId + "/addresses/" + request.shippingAddressId(),
                AddressInfo.class);
            if (a == null) {
                throw ApiException.badRequest("Shipping address not found");
            }
            String line1 = a.addressLine2() == null || a.addressLine2().isBlank()
                ? a.addressLine1() : a.addressLine1() + ", " + a.addressLine2();
            return ShippingAddress.builder().addressLine1(line1).city(a.city()).state(a.state())
                .zipCode(a.zipCode()).country(a.country()).build();
        }
        CreateOrderRequest.Address a = request.shippingAddress();
        if (a == null) {
            throw ApiException.badRequest("A shipping address is required");
        }
        return ShippingAddress.builder().fullName(a.fullName()).phone(a.phone()).addressLine1(a.addressLine1())
            .city(a.city()).state(a.state()).zipCode(a.zipCode()).country(a.country()).build();
    }

    private OrderDTO toDto(Order order) {
        List<OrderItemDTO> items = order.getItems().stream()
            .map(i -> new OrderItemDTO(i.getId(), i.getProductId(), i.getProductName(), i.getProductImage(),
                i.getQuantity(), i.getPrice()))
            .toList();
        return new OrderDTO(order.getId(), order.getUserId(), order.getStatus().name(), order.getTotalAmount(),
            order.getCreatedAt(), items, order.getShippingAddress());
    }
}
