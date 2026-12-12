// src/services/userService.js
import api, { toApiError } from './api';

export const userService = {
  async getUserProfile(userId) {
    try {
      return (await api.get(`/api/users/${userId}/profile`)).data;
    } catch (error) {
      throw toApiError(error, 'Failed to fetch user profile');
    }
  },

  async getAddresses(userId) {
    try {
      return (await api.get(`/api/users/${userId}/addresses`)).data;
    } catch (error) {
      throw toApiError(error, 'Failed to fetch addresses');
    }
  },

  async addAddress(userId, addressData) {
    try {
      return (await api.post(`/api/users/${userId}/addresses`, addressData)).data;
    } catch (error) {
      throw toApiError(error, 'Failed to add address');
    }
  },

  async updateAddress(userId, addressId, addressData) {
    try {
      return (await api.put(`/api/users/${userId}/addresses/${addressId}`, addressData)).data;
    } catch (error) {
      throw toApiError(error, 'Failed to update address');
    }
  },

  async deleteAddress(userId, addressId) {
    try {
      await api.delete(`/api/users/${userId}/addresses/${addressId}`);
    } catch (error) {
      throw toApiError(error, 'Failed to delete address');
    }
  },
};
