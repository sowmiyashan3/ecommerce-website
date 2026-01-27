// src/services/paymentService.js
import api from './api';

export const paymentService = {
  /**
   * Process payment
   * @param {Object} paymentData - Payment data
   * @returns {Promise} Payment result
   */
  async processPayment(paymentData) {
    try {
      const response = await api.post('/api/payments/process', paymentData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Payment processing failed' };
    }
  },

  /**
   * Get payment by order ID
   * @param {number} orderId - Order ID
   * @returns {Promise} Payment details
   */
  async getPaymentByOrderId(orderId) {
    try {
      const response = await api.get(`/api/payments/order/${orderId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch payment details' };
    }
  }
};