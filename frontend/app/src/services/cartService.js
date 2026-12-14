// src/services/cartService.js
import api from './api';

export const cartService = {
  // Get user's cart
  async getCart(userId) {
    try {
      const response = await api.get(`/api/cart/${userId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch cart' };
    }
  },

  // Add item to cart
  async addToCart(userId, productId, quantity = 1) {
    try {
      const response = await api.post(`/api/cart/${userId}/items`, {
        productId,
        quantity
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to add to cart' };
    }
  },

  // Update item quantity
  async updateCartItem(userId, itemId, quantity) {
    try {
      const response = await api.put(
        `/api/cart/${userId}/items/${itemId}`,
        null,
        { params: { quantity } }
      );
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to update cart item' };
    }
  },

  // Remove item from cart
  async removeCartItem(userId, itemId) {
    try {
      const response = await api.delete(`/api/cart/${userId}/items/${itemId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to remove cart item' };
    }
  },

  // Clear cart
  async clearCart(userId) {
    try {
      const response = await api.delete(`/api/cart/${userId}/clear`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to clear cart' };
    }
  }
};