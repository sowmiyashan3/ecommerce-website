// src/services/orderService.js
import api from './api';

export const orderService = {
  /**
   * Create a new order
   * @param {Object} orderData - Order data
   * @returns {Promise} Created order
   */
  async createOrder(orderData) {
    try {
      const response = await api.post('/api/orders/create', orderData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to create order' };
    }
  },

  /**
   * Get user's orders
   * @param {number} userId - User ID
   * @returns {Promise} List of orders
   */
  async getUserOrders(userId) {
    try {
      const response = await api.get(`/api/orders/user/${userId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch orders' };
    }
  },

  /**
   * Get order by ID
   * @param {number} orderId - Order ID
   * @returns {Promise} Order details
   */
  async getOrderById(orderId) {
    try {
      const response = await api.get(`/api/orders/${orderId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch order' };
    }
  }
};
