// src/services/cartService.js
import api from './api';

export const cartService = {
  /**
   * Get user's cart
   * @param {number} userId - User ID
   * @returns {Promise} Cart data
   */
  async getCart(userId) {
    try {
      const response = await api.get(`/api/cart/${userId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch cart' };
    }
  },

  /**
   * Add item to cart
   * @param {number} userId - User ID
   * @param {number} productId - Product ID
   * @param {number} quantity - Quantity to add
   * @returns {Promise} Updated cart
   */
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

  /**
   * Update cart item quantity
   * @param {number} userId - User ID
   * @param {number} itemId - Cart item ID
   * @param {number} quantity - New quantity
   * @returns {Promise} Updated cart
   */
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

  /**
   * Remove item from cart
   * @param {number} userId - User ID
   * @param {number} itemId - Cart item ID
   * @returns {Promise} Success confirmation
   */
  async removeCartItem(userId, itemId) {
    try {
      const response = await api.delete(`/api/cart/${userId}/items/${itemId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to remove cart item' };
    }
  },

  /**
   * Clear entire cart
   * @param {number} userId - User ID
   * @returns {Promise} Success confirmation
   */
  async clearCart(userId) {
    try {
      const response = await api.delete(`/api/cart/${userId}/clear`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to clear cart' };
    }
  }
};