// src/services/productService.js
import api from './api';

export const productService = {
  // Get all products (paged)
  async getAllProducts(page = 0, size = 20, sortBy = 'id', direction = 'asc') {
    try {
      const response = await api.get('/api/products/all', {
        params: { page, size, sortBy, direction }
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch products' };
    }
  },

  // Get product by ID
  async getProductById(id) {
    try {
      const response = await api.get(`/api/products/${id}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch product' };
    }
  },

  // Search products
  async searchProducts(query, page = 0, size = 20) {
    try {
      const response = await api.get('/api/products/search', {
        params: { q: query, page, size }
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Search failed' };
    }
  },

  // Get products by category
  async getProductsByCategory(categoryId, page = 0, size = 20) {
    try {
      const response = await api.get(`/api/products/category/${categoryId}`, {
        params: { page, size }
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch products' };
    }
  },

  /** Get all categories: [{ id, name }] */
  async getCategories() {
    try {
      const response = await api.get('/api/products/categories');
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch categories' };
    }
  },

  // Get top deals
  async getTopDeals(limit = 10) {
    try {
      const response = await api.get('/api/products/deals', {
        params: { limit }
      });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch deals' };
    }
  },

  // Create product (admin only)
  async createProduct(productData) {
    try {
      const response = await api.post('/api/products', productData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to create product' };
    }
  }
};