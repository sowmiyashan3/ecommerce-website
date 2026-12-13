import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Header from '../components/Header';
import Footer from '../components/Footer';
import { formatPrice } from '../utils/format';
import ProductImage from '../components/ProductImage';
import { useOrders } from '../context/OrderContext';
import { Package, Truck, CheckCircle, AlertCircle } from 'lucide-react';

const Orders = () => {
  const navigate = useNavigate();
  const { orders, loadUserOrders, isLoading } = useOrders();
  const [error, setError] = useState('');

  const fetchOrders = useCallback(async () => {
      const result = await loadUserOrders();
      if (!result.success) {
        setError(result.error || 'Failed to load orders');
      }
  },[ loadUserOrders]);

  useEffect(() => {
    fetchOrders();
  }, [fetchOrders]);

  const getStatusIcon = (status) => {
    switch (status) {
      case 'DELIVERED':
      case 'PAID':
        return <CheckCircle className="text-mint-600" size={24} />;
      case 'IN_TRANSIT':
        return <Truck className="text-lavender-600" size={24} />;
      case 'PROCESSING':
      case 'PENDING':
        return <Package className="text-butter-600" size={24} />;
      default:
        return <Package className="text-ink-600" size={24} />;
    }
  };

  const getStatusColor = (status) => {
    switch (status) {
      case 'DELIVERED':
      case 'PAID':
        return 'bg-mint-100 text-mint-700';
      case 'IN_TRANSIT':
        return 'bg-lavender-100 text-lavender-700';
      case 'PROCESSING':
      case 'PENDING':
        return 'bg-butter-100 text-butter-700';
      case 'CANCELLED':
      case 'PAYMENT_FAILED':
        return 'bg-rose-100 text-rose-700';
      default:
        return 'bg-ink-100 text-ink-700';
    }
  };

  const formatStatus = (status) => {
    return (status || 'UNKNOWN').replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
  };

  if (isLoading) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="page-container py-12 flex justify-center">
          <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-lavender-400"></div>
        </div>
        <Footer />
      </div>
    );
  }

  if (error) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="page-container py-12">
          <div className="bg-rose-50 border border-ink-200 border-rose-200 text-rose-700 px-4 py-3 rounded-xl flex items-center gap-2">
            <AlertCircle size={20} />
            <span>{error}</span>
          </div>
        </div>
        <Footer />
      </div>
    );
  }

  if (!orders || orders.length === 0) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="page-container py-12">
          <div className="bg-white rounded-3xl shadow-soft-lg p-12 text-center">
            <Package className="mx-auto mb-6 text-ink-400" size={80} />
            <h2 className="text-3xl font-black text-ink-800 mb-4">
              No Orders Yet
            </h2>
            <p className="text-ink-600 mb-6">
              You haven't placed any orders yet. Start shopping to see your orders here!
            </p>
            <button
              onClick={() => navigate('/products')}
              className="bg-lavender-500 text-white px-8 py-3 rounded-full font-bold hover:bg-lavender-600 transition"
            >
              Start Shopping
            </button>
          </div>
        </div>
        <Footer />
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-cream">
      <Header />

      <div className="page-container py-6">
        <h1 className="text-3xl font-black text-ink-800 mb-6">My Orders</h1>

        <div className="space-y-6">
          {orders.map((order) => (
            <div key={order.id} className="bg-white rounded-3xl shadow-soft overflow-hidden">
              {/* Order Header */}
              <div className="bg-ink-50 px-6 py-4 border-b border-ink-100">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-6">
                    <div>
                      <p className="text-sm text-ink-600">Order #</p>
                      <p className="font-bold">{order.id}</p>
                    </div>
                    <div>
                      <p className="text-sm text-ink-600">Date Placed</p>
                      <p className="font-semibold">
                        {new Date(order.createdAt).toLocaleDateString('en-US', {
                          month: 'long',
                          day: 'numeric',
                          year: 'numeric',
                        })}
                      </p>
                    </div>
                    <div>
                      <p className="text-sm text-ink-600">Total</p>
                      <p className="font-bold text-lavender-600">{formatPrice(order.totalAmount)}</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    {getStatusIcon(order.orderStatus)}
                    <span
                      className={`px-4 py-2 rounded-full text-sm font-bold ${getStatusColor(
                        order.orderStatus
                      )}`}
                    >
                      {formatStatus(order.orderStatus)}
                    </span>
                  </div>
                </div>
              </div>

              {/* Order Items */}
              <div className="p-6">
                <div className="space-y-4">
                  {order.items && order.items.map((item) => (
                    <div
                      key={item.id}
                      className="flex items-center gap-4 pb-4 border-b last:border-b-0"
                    >
                      <div className="w-20 h-20 bg-ink-50 rounded-xl flex items-center justify-center">
                        <ProductImage src={item.productImage} alt={item.productName} className="h-full w-full" />
                      </div>
                      <div className="flex-1">
                        <h3 className="font-semibold text-ink-800 mb-1">
                          {item.productName || `Product ID: ${item.productId}`}
                        </h3>
                        <p className="text-sm text-ink-600">
                          Quantity: {item.quantity}
                        </p>
                      </div>
                      <div className="text-right">
                        <p className="font-bold text-lavender-600">
                          {formatPrice(item.price)}
                        </p>
                        <p className="text-sm text-ink-500">
                          per item
                        </p>
                      </div>
                    </div>
                  ))}
                </div>

                {/* Order Actions */}
                <div className="flex gap-4 mt-6">
                  <button className="flex-1 bg-lavender-500 text-white py-2 px-4 rounded-xl hover:bg-lavender-600 transition font-semibold">
                    Track Order
                  </button>
                  <button
                    onClick={() => navigate('/products')}
                    className="flex-1 bg-ink-200 text-ink-800 py-2 px-4 rounded-xl hover:bg-ink-300 transition font-semibold"
                  >
                    Buy Again
                  </button>
                  <button className="flex-1 border border-ink-200 border-ink-300 text-ink-800 py-2 px-4 rounded-xl hover:bg-ink-50 transition font-semibold">
                    View Invoice
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default Orders;