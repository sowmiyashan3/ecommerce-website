// src/context/OrderContext.js
import React, { createContext, useCallback, useContext, useState } from 'react';
import { orderService } from '../services/orderService';
import { useAuth } from './AuthContext';

const OrderContext = createContext();

export const useOrders = () => {
  const context = useContext(OrderContext);
  if (!context) {
    throw new Error('useOrders must be used within an OrderProvider');
  }
  return context;
};

export const OrderProvider = ({ children }) => {
  const { user } = useAuth();
  const [orders, setOrders] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);

  // Create a new order
  const createOrder = async (orderData) => {
    if (!user?.id) {
      return { success: false, error: 'Not authenticated' };
    }

    setIsLoading(true);
    setError(null);
    try {
      // No userId or prices: the server takes the user from the login token
      // and the prices from product-service.
      const order = await orderService.createOrder({
        shippingAddressId: orderData.shippingAddressId,
        shippingAddress: orderData.shippingAddress,
        items: orderData.items
      });
      
      return { success: true, order };
    } catch (error) {
      console.error('Failed to create order:', error);
      const errorMessage = error.message || 'Failed to create order';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Load user's orders. useCallback keeps the function stable; without it the
  // Orders page re-fetched forever and stayed on the loading spinner.
  const loadUserOrders = useCallback(async () => {
    if (!user?.id) return { success: false, error: 'Not logged in' };

    setIsLoading(true);
    setError(null);
    try {
      const userOrders = await orderService.getUserOrders(user.id);
      setOrders(userOrders);
      return { success: true, orders: userOrders };
    } catch (error) {
      console.error('Failed to load orders:', error);
      const errorMessage = error.message || 'Failed to load orders';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  }, [user?.id]);

  // Get specific order
  const getOrder = async (orderId) => {
    setIsLoading(true);
    setError(null);
    try {
      const order = await orderService.getOrderById(orderId);
      return { success: true, order };
    } catch (error) {
      console.error('Failed to get order:', error);
      const errorMessage = error.message || 'Failed to get order';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  const value = {
    orders,
    isLoading,
    error,
    createOrder,
    loadUserOrders,
    getOrder
  };

  return <OrderContext.Provider value={value}>{children}</OrderContext.Provider>;
};