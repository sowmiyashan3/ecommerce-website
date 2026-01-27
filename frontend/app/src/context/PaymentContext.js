// src/context/PaymentContext.js
import React, { createContext, useContext, useState } from 'react';
import { paymentService } from '../services/paymentService';

const PaymentContext = createContext();

export const usePayment = () => {
  const context = useContext(PaymentContext);
  if (!context) {
    throw new Error('usePayment must be used within a PaymentProvider');
  }
  return context;
};

export const PaymentProvider = ({ children }) => {
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);

  // Process payment
  const processPayment = async (paymentData) => {
    setIsLoading(true);
    setError(null);
    try {
      const payment = await paymentService.processPayment({
        orderId: paymentData.orderId,
        paymentMethod: paymentData.paymentMethod || 'CREDIT_CARD',
        amount: paymentData.amount,
        cardNumber: paymentData.cardNumber,
        cardName: paymentData.cardName,
        expiryDate: paymentData.expiryDate,
        cvv: paymentData.cvv
      });
      
      return { success: true, payment };
    } catch (error) {
      console.error('Failed to process payment:', error);
      const errorMessage = error.message || 'Payment processing failed';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  // Get payment by order ID
  const getPaymentByOrderId = async (orderId) => {
    setIsLoading(true);
    setError(null);
    try {
      const payment = await paymentService.getPaymentByOrderId(orderId);
      return { success: true, payment };
    } catch (error) {
      console.error('Failed to get payment:', error);
      const errorMessage = error.message || 'Failed to get payment details';
      setError(errorMessage);
      return { success: false, error: errorMessage };
    } finally {
      setIsLoading(false);
    }
  };

  const value = {
    isLoading,
    error,
    processPayment,
    getPaymentByOrderId
  };

  return <PaymentContext.Provider value={value}>{children}</PaymentContext.Provider>;
};