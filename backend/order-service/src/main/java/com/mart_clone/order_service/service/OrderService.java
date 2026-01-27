package com.mart_clone.order_service.service;

import com.mart_clone.order_service.dto.CreateOrderRequest;
import com.mart_clone.order_service.dto.OrderDTO;
import com.mart_clone.order_service.dto.OrderItemDTO;
import com.mart_clone.order_service.event.OrderCreatedEvent;
import com.mart_clone.order_service.model.Order;
import com.mart_clone.order_service.model.OrderItem;
import com.mart_clone.order_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final SqsPublisherService sqsPublisherService;
    private final OrderStatusEventService orderStatusEventService;

    @Transactional
    public OrderDTO createOrder(CreateOrderRequest request) {

        BigDecimal total = request.getItems().stream()
                .map(i -> i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = orderRepository.save(
                Order.builder()
                        .userId(request.getUserId())
                        .totalAmount(total)
                        .shippingAddressId(request.getShippingAddressId())
                        .build()
        );

        List<OrderItem> items = request.getItems().stream()
                .map(itemReq -> OrderItem.builder()
                        .order(order)
                        .productId(itemReq.getProductId())
                        .quantity(itemReq.getQuantity())
                        .price(itemReq.getPrice())
                        .build())
                .collect(Collectors.toList());

        order.setItems(items);

        // ✅ Write initial status to DynamoDB
        orderStatusEventService.writeStatus(
                order.getId(),
                order.getUserId(),
                "PENDING",
                "order-service"
        );

        // Publish SQS event
        sqsPublisherService.publishOrderCreatedEvent(
                buildOrderCreatedEvent(order, request)
        );

        return convertToDTO(order);
    }

    public List<OrderDTO> getUserOrders(Long userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public OrderDTO getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .map(this::convertToDTO)
                .orElseThrow(() -> new RuntimeException("Order not found"));
    }

    public String getCurrentOrderStatus(Long orderId) {
        return orderStatusEventService.getLatestStatus(orderId);
    }

    private OrderDTO convertToDTO(Order order) {
        String status = orderStatusEventService.getLatestStatus(order.getId());

        List<OrderItemDTO> items = order.getItems().stream()
                .map(item -> OrderItemDTO.builder()
                        .id(item.getId())
                        .productId(item.getProductId())
                        .quantity(item.getQuantity())
                        .price(item.getPrice())
                        .build())
                .collect(Collectors.toList());

        return OrderDTO.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .orderStatus(status)
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(items)
                .build();
    }

    private OrderCreatedEvent buildOrderCreatedEvent(Order order, CreateOrderRequest request) {

        List<OrderCreatedEvent.OrderItemEvent> itemEvents =
                order.getItems().stream()
                        .map(item -> OrderCreatedEvent.OrderItemEvent.builder()
                                .productId(item.getProductId())
                                .productName("Product-" + item.getProductId())
                                .quantity(item.getQuantity())
                                .price(item.getPrice())
                                .build())
                        .collect(Collectors.toList());

        return OrderCreatedEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .userEmail("user@example.com")
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(itemEvents)
                .build();
    }
}
