// src/services/paymentService.js
import api from './api';

export const paymentService = {
  // Process payment
  async processPayment(paymentData) {
    try {
      const response = await api.post('/api/payments/process', paymentData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Payment processing failed' };
    }
  },

  // Get payment by order ID
  async getPaymentByOrderId(orderId) {
    try {
      const response = await api.get(`/api/payments/order/${orderId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch payment details' };
    }
  }
};