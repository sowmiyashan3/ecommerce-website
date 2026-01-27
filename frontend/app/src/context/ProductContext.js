// src/context/ProductContext.js
import React, { useCallback, createContext, useContext, useState, useEffect } from 'react';
import { productService } from '../services/productService';

const ProductContext = createContext();

export const useProducts = () => {
  const context = useContext(ProductContext);
  if (!context) {
    throw new Error('useProducts must be used within a ProductProvider');
  }
  return context;
};

export const ProductProvider = ({ children }) => {
  const [products, setProducts] = useState([]);
  const [filteredProducts, setFilteredProducts] = useState([]);
  const [categories] = useState(['All', 'Electronics', 'Home', 'Sports']);
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Load products from backend
  const loadProducts = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      let response;
      if (searchQuery) {
        response = await productService.searchProducts(searchQuery, currentPage, 20);
      } else {
        response = await productService.getAllProducts(currentPage, 20);
      }
      
      // Handle paginated response
      if (response.content) {
        setProducts(response.content);
        setFilteredProducts(response.content);
        setTotalPages(response.totalPages || 0);
      } else if (Array.isArray(response)) {
        // Handle array response (for deals)
        setProducts(response);
        setFilteredProducts(response);
      }
    } catch (error) {
      console.error('Failed to load products:', error);
      setError('Failed to load products');
      setProducts([]);
      setFilteredProducts([]);
    } finally {
      setIsLoading(false);
    }
  }, [currentPage, searchQuery]);

  // Load products when page or search changes
  useEffect(() => {
    loadProducts();
  }, [currentPage, searchQuery, loadProducts]);



  // Get product by ID
  const getProductById = async (id) => {
    try {
      const product = await productService.getProductById(id);
      return product;
    } catch (error) {
      console.error('Failed to get product:', error);
      throw error;
    }
  };

  // Search products
  const searchProducts = (query) => {
    setSearchQuery(query);
    setCurrentPage(0); // Reset to first page on new search
  };

  // Set category
  const setCategory = async (category) => {
    setSelectedCategory(category);
    setSearchQuery(''); // Clear search when changing category
    setCurrentPage(0);
    
    if (category === 'All') {
      loadProducts();
    } else {
      // You can implement category filtering here
      // For now, we'll just load all products
      loadProducts();
    }
  };

  // Get flash deals
  const getFlashDeals = async () => {
    try {
      const deals = await productService.getTopDeals(4);
      return deals;
    } catch (error) {
      console.error('Failed to load flash deals:', error);
      return [];
    }
  };

  // Get top deals
  const getTopDeals = async () => {
    try {
      const deals = await productService.getTopDeals(6);
      return deals;
    } catch (error) {
      console.error('Failed to load top deals:', error);
      return [];
    }
  };

  // Get products by category
  const getProductsByCategory = async (categoryId, page = 0, size = 20) => {
    try {
      const response = await productService.getProductsByCategory(categoryId, page, size);
      return response;
    } catch (error) {
      console.error('Failed to get products by category:', error);
      return { content: [], totalPages: 0 };
    }
  };

  const value = {
    products,
    filteredProducts,
    categories,
    selectedCategory,
    searchQuery,
    isLoading,
    error,
    currentPage,
    totalPages,
    getProductById,
    searchProducts,
    setCategory,
    getFlashDeals,
    getTopDeals,
    getProductsByCategory,
    setCurrentPage,
    loadProducts,
  };

  return <ProductContext.Provider value={value}>{children}</ProductContext.Provider>;
};