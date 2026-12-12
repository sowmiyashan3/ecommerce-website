// src/services/productService.js
import api from './api';

export const productService = {
  /**
   * Get all products with pagination
   * @param {number} page - Page number (default: 0)
   * @param {number} size - Page size (default: 20)
   * @param {string} sortBy - Sort field (default: 'id')
   * @param {string} direction - Sort direction (default: 'asc')
   * @returns {Promise} Paginated product list
   */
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

  /**
   * Get product by ID
   * @param {number} id - Product ID
   * @returns {Promise} Product details
   */
  async getProductById(id) {
    try {
      const response = await api.get(`/api/products/${id}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to fetch product' };
    }
  },

  /**
   * Search products
   * @param {string} query - Search query
   * @param {number} page - Page number
   * @param {number} size - Page size
   * @returns {Promise} Search results
   */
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

  /**
   * Get products by category
   * @param {number} categoryId - Category ID
   * @param {number} page - Page number
   * @param {number} size - Page size
   * @returns {Promise} Products in category
   */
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

  /**
   * Get top deals
   * @param {number} limit - Number of deals to fetch
   * @returns {Promise} List of top deals
   */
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

  /**
   * Create new product (Admin only)
   * @param {Object} productData - Product data
   * @returns {Promise} Created product
   */
  async createProduct(productData) {
    try {
      const response = await api.post('/api/products', productData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to create product' };
    }
  }
};