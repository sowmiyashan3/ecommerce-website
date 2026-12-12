package com.mart_clone.cart_service.service;

import com.mart_clone.cart_service.dto.AddToCartRequest;
import com.mart_clone.cart_service.dto.CartDTO;
import com.mart_clone.cart_service.dto.CartItemDTO;
import com.mart_clone.cart_service.dto.ProductDTO;
import com.mart_clone.cart_service.model.Cart;
import com.mart_clone.cart_service.model.CartItem;
import com.mart_clone.cart_service.repository.CartItemRepository;
import com.mart_clone.cart_service.repository.CartRepository;
import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.web.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    /** Talks to product-service; the URL comes from config, not a hard-coded domain. */
    private final ServiceClient serviceClient;

    @Transactional
    public CartDTO getCart(Long userId) {
        return toDto(activeCart(userId));
    }

    @Transactional
    public CartDTO addToCart(Long userId, AddToCartRequest request) {
        Cart cart = activeCart(userId);
        ProductDTO product = fetchProduct(request.productId());
        if (product == null) {
            throw ApiException.notFound("Product not found");
        }

        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), request.productId()).orElse(null);
        if (item != null) {
            item.setQuantity(Math.min(item.getQuantity() + request.quantity(), 99));
            item.setPriceAtTime(product.getPrice());
        } else {
            item = CartItem.builder()
                .cart(cart)
                .productId(request.productId())
                .quantity(request.quantity())
                .priceAtTime(product.getPrice())
                .build();
            cart.getItems().add(item);
        }
        cartItemRepository.save(item);
        return toDto(cart);
    }

    @Transactional
    public CartDTO updateCartItem(Long userId, Long itemId, Integer quantity) {
        Cart cart = existingCart(userId);
        CartItem item = itemInCart(cart, itemId);
        if (quantity <= 0) {
            cart.getItems().remove(item);
        } else {
            item.setQuantity(quantity);
        }
        return toDto(cart);
    }

    @Transactional
    public void removeCartItem(Long userId, Long itemId) {
        Cart cart = existingCart(userId);
        CartItem item = itemInCart(cart, itemId);
        cart.getItems().remove(item);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartRepository.findByUserIdAndStatus(userId, Cart.CartStatus.ACTIVE)
            .ifPresent(cart -> cart.getItems().clear());
    }

    private Cart activeCart(Long userId) {
        return cartRepository.findByUserIdAndStatus(userId, Cart.CartStatus.ACTIVE)
            .orElseGet(() -> cartRepository.save(Cart.builder().userId(userId).status(Cart.CartStatus.ACTIVE).build()));
    }

    private Cart existingCart(Long userId) {
        return cartRepository.findByUserIdAndStatus(userId, Cart.CartStatus.ACTIVE)
            .orElseThrow(() -> ApiException.notFound("Cart not found"));
    }

    private CartItem itemInCart(Cart cart, Long itemId) {
        return cart.getItems().stream()
            .filter(i -> i.getId().equals(itemId))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound("Cart item not found"));
    }

    private ProductDTO fetchProduct(Long productId) {
        return serviceClient.get("product", "/" + productId, ProductDTO.class);
    }

    private CartDTO toDto(Cart cart) {
        List<CartItemDTO> items = cart.getItems().stream().map(this::toItemDto).toList();
        BigDecimal total = items.stream().map(CartItemDTO::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        int itemCount = items.stream().mapToInt(CartItemDTO::getQuantity).sum();
        return CartDTO.builder()
            .id(cart.getId())
            .userId(cart.getUserId())
            .items(items)
            .total(total)
            .itemCount(itemCount)
            .build();
    }

    private CartItemDTO toItemDto(CartItem item) {
        ProductDTO product = null;
        try {
            product = fetchProduct(item.getProductId());
        } catch (ApiException e) {
            // Still show the cart if product-service is slow or the product was removed.
            log.warn("Could not load product {} for cart: {}", item.getProductId(), e.getMessage());
        }
        return CartItemDTO.builder()
            .id(item.getId())
            .productId(item.getProductId())
            .productName(product != null ? product.getName() : "Unavailable product")
            .productImage(product != null ? product.getPrimaryImage() : null)
            .quantity(item.getQuantity())
            .price(item.getPriceAtTime())
            .subtotal(item.getPriceAtTime().multiply(BigDecimal.valueOf(item.getQuantity())))
            .build();
    }
}
