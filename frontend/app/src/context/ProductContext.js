// src/context/ProductContext.js
import React, { useCallback, createContext, useContext, useState, useEffect, useMemo } from 'react';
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
  const [categoryList, setCategoryList] = useState([]); // [{ id, name }] from the API
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Categories come from the backend instead of a hard-coded list.
  useEffect(() => {
    productService.getCategories()
      .then((list) => setCategoryList(Array.isArray(list) ? list : []))
      .catch((err) => console.error('Failed to load categories:', err));
  }, []);

  const loadProducts = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const category = categoryList.find((c) => c.name === selectedCategory);
      let response;
      if (searchQuery) {
        response = await productService.searchProducts(searchQuery, currentPage, 20);
      } else if (category) {
        response = await productService.getProductsByCategory(category.id, currentPage, 20);
      } else {
        response = await productService.getAllProducts(currentPage, 20);
      }
      setProducts(Array.isArray(response?.content) ? response.content : []);
      setTotalPages(response?.totalPages || 0);
    } catch (err) {
      console.error('Failed to load products:', err);
      setError('Failed to load products');
      setProducts([]);
    } finally {
      setIsLoading(false);
    }
  }, [currentPage, searchQuery, selectedCategory, categoryList]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  const getProductById = useCallback((id) => productService.getProductById(id), []);

  const searchProducts = useCallback((query) => {
    setSearchQuery(query);
    setSelectedCategory('All');
    setCurrentPage(0);
  }, []);

  const clearSearch = useCallback(() => setSearchQuery(''), []);

  const setCategory = useCallback((category) => {
    setSelectedCategory(category);
    setSearchQuery('');
    setCurrentPage(0);
  }, []);

  const getFlashDeals = useCallback(async () => {
    try {
      const deals = await productService.getTopDeals(4);
      return Array.isArray(deals) ? deals : [];
    } catch (err) {
      console.error('Failed to load flash deals:', err);
      return [];
    }
  }, []);

  const getTopDeals = useCallback(async () => {
    try {
      const deals = await productService.getTopDeals(8);
      return Array.isArray(deals) ? deals : [];
    } catch (err) {
      console.error('Failed to load top deals:', err);
      return [];
    }
  }, []);

  const categories = useMemo(() => ['All', ...categoryList.map((c) => c.name)], [categoryList]);

  const value = {
    products,
    filteredProducts: products,
    categories,
    selectedCategory,
    searchQuery,
    isLoading,
    error,
    currentPage,
    totalPages,
    getProductById,
    searchProducts,
    clearSearch,
    setCategory,
    getFlashDeals,
    getTopDeals,
    setCurrentPage,
    loadProducts,
  };

  return <ProductContext.Provider value={value}>{children}</ProductContext.Provider>;
};
