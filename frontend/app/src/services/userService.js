// src/services/userService.js
import api from './api';

const token = localStorage.getItem('accessToken'); // get the token


export const userService = {
  /**
   * Get user profile
   * @param {number} userId - User ID
   * @returns {Promise} User profile data
   */
  async getUserProfile(userId) {
    try {
      const response = await api.get(`/api/users/${userId}/profile`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch user profile' };
    }
  },

  /**
   * Get user addresses
   * @param {number} userId - User ID
   * @returns {Promise} List of addresses
   */
  async getAddresses(userId) {
    try {
      const response = await api.get(`/api/users/${userId}/addresses`, {
        headers: {
          Authorization: `Bearer ${token}` // attach token manually
        }
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch addresses' };
    }
  },

  /**
   * Add new address
   * @param {number} userId - User ID
   * @param {Object} addressData - Address data
   * @returns {Promise} Created address
   */
  async addAddress(userId, addressData) {
    try {
      const response = await api.post(`/api/users/${userId}/addresses`, addressData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to add address' };
    }
  },

  /**
   * Update address
   * @param {number} userId - User ID
   * @param {number} addressId - Address ID
   * @param {Object} addressData - Updated address data
   * @returns {Promise} Updated address
   */
  async updateAddress(userId, addressId, addressData) {
    try {
      const response = await api.put(
        `/api/users/${userId}/addresses/${addressId}`,
        addressData
      );
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to update address' };
    }
  },

  /**
   * Delete address
   * @param {number} userId - User ID
   * @param {number} addressId - Address ID
   * @returns {Promise} Success confirmation
   */
  async deleteAddress(userId, addressId) {
    try {
      const response = await api.delete(`/api/users/${userId}/addresses/${addressId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to delete address' };
    }
  }
};