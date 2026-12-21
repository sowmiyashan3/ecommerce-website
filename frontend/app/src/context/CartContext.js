// src/context/CartContext.js
import React, { useCallback, createContext, useContext, useState, useEffect } from 'react';
import { cartService } from '../services/cartService';
import { useAuth } from './AuthContext';

const CartContext = createContext();

export const useCart = () => {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error('useCart must be used within a CartProvider');
  }
  return context;
};

export const CartProvider = ({ children }) => {
  const { user, isAuthenticated } = useAuth();
  const [cart, setCart] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);

  // Load cart from backend
  const loadCart = useCallback(async () => {
    if (!user?.id) return;
    
    setIsLoading(true);
    setError(null);
    try {
      const cartData = await cartService.getCart(user.id);
      setCart(cartData);
    } catch (error) {
      console.error('Failed to load cart:', error);
      setError('Failed to load cart');
      // Initialize empty cart on error
      setCart({ items: [], total: 0, itemCount: 0 });
    } finally {
      setIsLoading(false);
    }
  }, [user?.id]);

  // Load cart when user changes
  useEffect(() => {
    if (user?.id) {
      loadCart();
    } else {
      setCart(null);
    }
  }, [user?.id, loadCart]);



  // Add item to cart
  const addToCart = async (product, quantity = 1) => {
    if (!isAuthenticated || !user?.id) {
      alert('Please login to add items to cart');
      return { success: false, error: 'Not authenticated' };
    }

    setIsLoading(true);
    setError(null);
    try {
      const updatedCart = await cartService.addToCart(
        user.id,
        product.id,
        quantity
      );
      setCart(updatedCart);
      return { success: true };
    } catch (error) {
      console.error('Failed to add to cart:', error);
      const errorMessage = error.message || 'Failed to add item to cart';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Remove item from cart
  const removeFromCart = async (itemId) => {
    if (!user?.id) return;

    setIsLoading(true);
    setError(null);
    try {
      await cartService.removeCartItem(user.id, itemId);
      await loadCart(); // Reload cart after removal
      return { success: true };
    } catch (error) {
      console.error('Failed to remove from cart:', error);
      const errorMessage = error.message || 'Failed to remove item';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Update item quantity
  const updateQuantity = async (itemId, quantity) => {
    if (!user?.id) return;

    if (quantity <= 0) {
      return removeFromCart(itemId);
    }

    setIsLoading(true);
    setError(null);
    try {
      const updatedCart = await cartService.updateCartItem(
        user.id,
        itemId,
        quantity
      );
      setCart(updatedCart);
      return { success: true };
    } catch (error) {
      console.error('Failed to update quantity:', error);
      const errorMessage = error.message || 'Failed to update quantity';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Clear entire cart
  const clearCart = async () => {
    if (!user?.id) return;

    setIsLoading(true);
    setError(null);
    try {
      await cartService.clearCart(user.id);
      setCart({ items: [], total: 0, itemCount: 0 });
      return { success: true };
    } catch (error) {
      console.error('Failed to clear cart:', error);
      const errorMessage = error.message || 'Failed to clear cart';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Get cart total
  const getCartTotal = () => {
    return cart?.total || 0;
  };

  // Get cart item count
  const getCartCount = () => {
    return cart?.itemCount || 0;
  };

  // Get cart items
  const cartItems = cart?.items || [];

  const value = {
    cartItems,
    cart,
    isLoading,
    error,
    addToCart,
    removeFromCart,
    updateQuantity,
    clearCart,
    getCartTotal,
    getCartCount,
    loadCart,
  };

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
};