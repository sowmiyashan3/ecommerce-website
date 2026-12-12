package com.mart_clone.order_service.controller;

import com.mart_clone.common.client.InternalAuth;
import com.mart_clone.common.client.ServicesProperties;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.MessageResponse;
import com.mart_clone.order_service.dto.CreateOrderRequest;
import com.mart_clone.order_service.dto.OrderDTO;
import com.mart_clone.order_service.dto.StatusUpdateRequest;
import com.mart_clone.order_service.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Served under /api/orders. */
@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final ServicesProperties servicesProperties;

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDTO createOrder(@Valid @RequestBody CreateOrderRequest request) {
        return orderService.createOrder(request);
    }

    @GetMapping("/user/{userId}")
    public List<OrderDTO> getUserOrders(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return orderService.getUserOrders(userId);
    }

    @GetMapping("/{orderId:\\d+}")
    public OrderDTO getOrder(@PathVariable Long orderId) {
        return orderService.getOrderForCurrentUser(orderId);
    }

    @GetMapping("/{orderId:\\d+}/status")
    public MessageResponse getOrderStatus(@PathVariable Long orderId) {
        return new MessageResponse(orderService.getOrderForCurrentUser(orderId).orderStatus());
    }

    /** Service-to-service only (payment-service). Protected by the internal API key, not a user token. */
    @PostMapping("/internal/{orderId:\\d+}/status")
    public MessageResponse updateStatus(@RequestHeader(value = InternalAuth.HEADER, required = false) String key,
                                        @PathVariable Long orderId,
                                        @Valid @RequestBody StatusUpdateRequest request) {
        InternalAuth.require(key, servicesProperties);
        orderService.updateStatus(orderId, request.status());
        return new MessageResponse("ok");
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Order service is running");
    }
}
