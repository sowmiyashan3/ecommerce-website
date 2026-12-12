package com.mart_clone.cart_service.controller;

import com.mart_clone.cart_service.dto.AddToCartRequest;
import com.mart_clone.cart_service.dto.CartDTO;
import com.mart_clone.cart_service.service.CartService;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.MessageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Served under /api/cart. Every endpoint checks the userId belongs to the caller (issue 11). */
@RestController
@Validated
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping("/{userId}")
    public CartDTO getCart(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return cartService.getCart(userId);
    }

    @PostMapping("/{userId}/items")
    public CartDTO addToCart(@PathVariable Long userId, @Valid @RequestBody AddToCartRequest request) {
        CurrentUser.requireSelf(userId);
        return cartService.addToCart(userId, request);
    }

    @PutMapping("/{userId}/items/{itemId}")
    public CartDTO updateCartItem(@PathVariable Long userId, @PathVariable Long itemId,
                                  @RequestParam @Min(0) @Max(99) Integer quantity) {
        CurrentUser.requireSelf(userId);
        return cartService.updateCartItem(userId, itemId, quantity);
    }

    @DeleteMapping("/{userId}/items/{itemId}")
    public ResponseEntity<Void> removeCartItem(@PathVariable Long userId, @PathVariable Long itemId) {
        CurrentUser.requireSelf(userId);
        cartService.removeCartItem(userId, itemId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}/clear")
    public ResponseEntity<Void> clearCart(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        cartService.clearCart(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Cart service is running");
    }
}
