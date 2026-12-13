import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Header from '../components/Header';
import Footer from '../components/Footer';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { useOrders } from '../context/OrderContext';
import { usePayment } from '../context/PaymentContext';
import ProductImage from '../components/ProductImage';
import { formatPrice } from '../utils/format';
import { CreditCard, Truck, CheckCircle, AlertCircle, Clock } from 'lucide-react';

const Checkout = () => {
  const navigate = useNavigate();
  const { cartItems, getCartTotal, clearCart } = useCart();
  const { user } = useAuth();
  const { createOrder } = useOrders();
  const { processPayment } = usePayment();
  const [currentStep, setCurrentStep] = useState(1);
  const [orderPlaced, setOrderPlaced] = useState(false);
  const [processing, setProcessing] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');

  const [shippingInfo, setShippingInfo] = useState({
    fullName: user?.firstName && user?.lastName ? `${user.firstName} ${user.lastName}` : '',
    email: user?.email || '',
    phone: user?.phone || '',
    address: '',
    city: '',
    state: '',
    zipCode: '',
  });

  const [paymentInfo, setPaymentInfo] = useState({
    cardNumber: '',
    cardName: '',
    expiryDate: '',
    cvv: '',
  });

  const handleShippingChange = (e) => {
    setShippingInfo({
      ...shippingInfo,
      [e.target.name]: e.target.value,
    });
    setErrorMessage('');
  };

  const handlePaymentChange = (e) => {
    setPaymentInfo({
      ...paymentInfo,
      [e.target.name]: e.target.value,
    });
    setErrorMessage('');
  };

  const handleShippingSubmit = (e) => {
    e.preventDefault();
    setCurrentStep(2);
  };

  const handlePaymentSubmit = (e) => {
    e.preventDefault();
    setCurrentStep(3);
  };

  const handlePlaceOrder = async () => {
    setProcessing(true);
    setErrorMessage('');

    try {
      // 1. Create the order. Prices are worked out by the server, not sent from here.
      const orderResult = await createOrder({
        items: cartItems.map(item => ({ productId: item.productId, quantity: item.quantity })),
        shippingAddress: {
          fullName: shippingInfo.fullName,
          phone: shippingInfo.phone,
          addressLine1: shippingInfo.address,
          city: shippingInfo.city,
          state: shippingInfo.state,
          zipCode: shippingInfo.zipCode,
          country: 'India',
        },
      });

      if (!orderResult.success) {
        setErrorMessage(orderResult.error || 'Failed to create order');
        setProcessing(false);
        return;
      }

      // 2. Pay for it. The amount is taken from the order on the server.
      const paymentResult = await processPayment({
        orderId: orderResult.order.id,
        paymentMethod: 'CREDIT_CARD',
        cardNumber: paymentInfo.cardNumber,
        cardName: paymentInfo.cardName,
        expiryDate: paymentInfo.expiryDate,
        cvv: paymentInfo.cvv,
      });

      if (!paymentResult.success || paymentResult.payment.paymentStatus !== 'COMPLETED') {
        setErrorMessage('Your order was saved but the payment did not go through. You can see it under My Orders.');
        setProcessing(false);
        return;
      }

      setOrderPlaced(true);
      await clearCart();
      setTimeout(() => navigate('/orders'), 3000);

    } catch (error) {
      console.error('Order placement error:', error);
      setErrorMessage('An unexpected error occurred. Please try again.');
      setProcessing(false);
    }
  };

  if (cartItems.length === 0 && !orderPlaced) {
    navigate('/cart');
    return null;
  }

  if (orderPlaced) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="max-w-3xl mx-auto px-4 py-12">
          <div className="bg-white rounded-3xl shadow-soft-lg p-12 text-center">
            <CheckCircle className="mx-auto mb-6 text-mint-600" size={80} />
            <h2 className="text-3xl font-black text-ink-800 mb-4">
              Order Placed Successfully!
            </h2>
            <p className="text-ink-600 mb-2">
              Your order has been received and is being processed.
            </p>
            <div className="bg-lavender-50 border border-ink-200 border-lavender-200 rounded-3xl p-4 my-6">
              <Clock className="mx-auto mb-2 text-lavender-600" size={32} />
              <p className="text-lavender-800 text-sm font-semibold">
                Payment received
              </p>
              <p className="text-lavender-600 text-xs mt-1">
                Thanks! Your payment went through and your order is confirmed.
              </p>
            </div>
            <p className="text-ink-600 mb-8">
              Redirecting to your orders...
            </p>
            <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-lavender-400 mx-auto"></div>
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
        <h1 className="text-3xl font-black text-ink-800 mb-6">Checkout</h1>

        {errorMessage && (
          <div className="mb-6 bg-rose-50 border border-ink-200 border-rose-200 text-rose-700 px-4 py-3 rounded-xl flex items-center gap-2">
            <AlertCircle size={20} />
            <span>{errorMessage}</span>
          </div>
        )}

        {/* Progress Steps */}
        <div className="mb-8">
          <div className="flex items-center justify-center gap-4">
            <div className={`flex items-center ${currentStep >= 1 ? 'text-lavender-600' : 'text-ink-400'}`}>
              <div className={`w-10 h-10 rounded-full flex items-center justify-center font-bold ${currentStep >= 1 ? 'bg-lavender-500 text-white' : 'bg-ink-200'}`}>
                1
              </div>
              <span className="ml-2 font-semibold">Shipping</span>
            </div>
            <div className={`w-20 h-1 ${currentStep >= 2 ? 'bg-lavender-500' : 'bg-ink-200'}`}></div>
            <div className={`flex items-center ${currentStep >= 2 ? 'text-lavender-600' : 'text-ink-400'}`}>
              <div className={`w-10 h-10 rounded-full flex items-center justify-center font-bold ${currentStep >= 2 ? 'bg-lavender-500 text-white' : 'bg-ink-200'}`}>
                2
              </div>
              <span className="ml-2 font-semibold">Payment</span>
            </div>
            <div className={`w-20 h-1 ${currentStep >= 3 ? 'bg-lavender-500' : 'bg-ink-200'}`}></div>
            <div className={`flex items-center ${currentStep >= 3 ? 'text-lavender-600' : 'text-ink-400'}`}>
              <div className={`w-10 h-10 rounded-full flex items-center justify-center font-bold ${currentStep >= 3 ? 'bg-lavender-500 text-white' : 'bg-ink-200'}`}>
                3
              </div>
              <span className="ml-2 font-semibold">Review</span>
            </div>
          </div>
        </div>

        <div className="grid lg:grid-cols-3 gap-6">
          {/* Main Content */}
          <div className="lg:col-span-2">
            {/* Step 1: Shipping Information */}
            {currentStep === 1 && (
              <div className="bg-white rounded-3xl shadow-soft-lg p-6">
                <div className="flex items-center gap-3 mb-6">
                  <Truck className="text-lavender-600" size={28} />
                  <h2 className="text-2xl font-extrabold text-ink-800">
                    Shipping Information
                  </h2>
                </div>

                <form onSubmit={handleShippingSubmit} className="space-y-4">
                  <div className="grid md:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        Full Name *
                      </label>
                      <input
                        type="text"
                        name="fullName"
                        value={shippingInfo.fullName}
                        onChange={handleShippingChange}
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        Email *
                      </label>
                      <input
                        type="email"
                        name="email"
                        value={shippingInfo.email}
                        onChange={handleShippingChange}
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                  </div>

                  <div>
                    <label className="block text-sm font-semibold mb-2">
                      Phone Number *
                    </label>
                    <input
                      type="tel"
                      name="phone"
                      value={shippingInfo.phone}
                      onChange={handleShippingChange}
                      required
                      className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                    />
                  </div>

                  <div>
                    <label className="block text-sm font-semibold mb-2">
                      Street Address *
                    </label>
                    <input
                      type="text"
                      name="address"
                      value={shippingInfo.address}
                      onChange={handleShippingChange}
                      required
                      className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                    />
                  </div>

                  <div className="grid md:grid-cols-3 gap-4">
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        City *
                      </label>
                      <input
                        type="text"
                        name="city"
                        value={shippingInfo.city}
                        onChange={handleShippingChange}
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        State *
                      </label>
                      <input
                        type="text"
                        name="state"
                        value={shippingInfo.state}
                        onChange={handleShippingChange}
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        ZIP Code *
                      </label>
                      <input
                        type="text"
                        name="zipCode"
                        value={shippingInfo.zipCode}
                        onChange={handleShippingChange}
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                  </div>

                  <button
                    type="submit"
                    className="w-full bg-lavender-500 text-white py-3 rounded-full font-bold hover:bg-lavender-600 transition"
                  >
                    Continue to Payment
                  </button>
                </form>
              </div>
            )}

            {/* Step 2: Payment Information */}
            {currentStep === 2 && (
              <div className="bg-white rounded-3xl shadow-soft-lg p-6">
                <div className="flex items-center gap-3 mb-6">
                  <CreditCard className="text-lavender-600" size={28} />
                  <h2 className="text-2xl font-extrabold text-ink-800">
                    Payment Information
                  </h2>
                </div>

                <form onSubmit={handlePaymentSubmit} className="space-y-4">
                  <div>
                    <label className="block text-sm font-semibold mb-2">
                      Card Number *
                    </label>
                    <input
                      type="text"
                      name="cardNumber"
                      value={paymentInfo.cardNumber}
                      onChange={handlePaymentChange}
                      placeholder="1234 5678 9012 3456"
                      required
                      className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                    />
                  </div>

                  <div>
                    <label className="block text-sm font-semibold mb-2">
                      Cardholder Name *
                    </label>
                    <input
                      type="text"
                      name="cardName"
                      value={paymentInfo.cardName}
                      onChange={handlePaymentChange}
                      required
                      className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                    />
                  </div>

                  <div className="grid md:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        Expiry Date *
                      </label>
                      <input
                        type="text"
                        name="expiryDate"
                        value={paymentInfo.expiryDate}
                        onChange={handlePaymentChange}
                        placeholder="MM/YY"
                        required
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-semibold mb-2">
                        CVV *
                      </label>
                      <input
                        type="text"
                        name="cvv"
                        value={paymentInfo.cvv}
                        onChange={handlePaymentChange}
                        placeholder="123"
                        required
                        maxLength="4"
                        className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none"
                      />
                    </div>
                  </div>

                  <div className="flex gap-4">
                    <button
                      type="button"
                      onClick={() => setCurrentStep(1)}
                      className="flex-1 bg-ink-200 text-ink-800 py-3 rounded-full font-bold hover:bg-ink-300 transition"
                    >
                      Back
                    </button>
                    <button
                      type="submit"
                      className="flex-1 bg-lavender-500 text-white py-3 rounded-full font-bold hover:bg-lavender-600 transition"
                    >
                      Review Order
                    </button>
                  </div>
                </form>
              </div>
            )}

            {/* Step 3: Review Order */}
            {currentStep === 3 && (
              <div className="bg-white rounded-3xl shadow-soft-lg p-6">
                <h2 className="text-2xl font-extrabold text-ink-800 mb-6">
                  Review Your Order
                </h2>

                <div className="space-y-6">
                  {/* Shipping Info */}
                  <div className="border-b pb-4">
                    <h3 className="font-bold text-lg mb-2">Shipping Address</h3>
                    <p>{shippingInfo.fullName}</p>
                    <p>{shippingInfo.address}</p>
                    <p>{shippingInfo.city}, {shippingInfo.state} {shippingInfo.zipCode}</p>
                    <p>{shippingInfo.phone}</p>
                    <button
                      onClick={() => setCurrentStep(1)}
                      className="text-lavender-600 hover:underline text-sm mt-2"
                    >
                      Edit
                    </button>
                  </div>

                  {/* Payment Info */}
                  <div className="border-b pb-4">
                    <h3 className="font-bold text-lg mb-2">Payment Method</h3>
                    <p>Card ending in {paymentInfo.cardNumber.slice(-4)}</p>
                    <button
                      onClick={() => setCurrentStep(2)}
                      className="text-lavender-600 hover:underline text-sm mt-2"
                    >
                      Edit
                    </button>
                  </div>

                  {/* Order Items */}
                  <div>
                    <h3 className="font-bold text-lg mb-4">Order Items</h3>
                    {cartItems.map((item) => (
                      <div key={item.id} className="flex gap-4 mb-4">
                        <div className="w-16 h-16 bg-ink-50 rounded-xl flex items-center justify-center">
                          <ProductImage src={item.productImage} alt={item.productName} className="w-full h-full rounded-xl" />
                        </div>
                        <div className="flex-1">
                          <p className="font-semibold">{item.productName || 'Product'}</p>
                          <p className="text-sm text-ink-600">Qty: {item.quantity}</p>
                        </div>
                        <div className="text-right">
                          <p className="font-bold">{formatPrice(item.subtotal)}</p>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>

                <button
                  onClick={handlePlaceOrder}
                  disabled={processing}
                  className="w-full bg-blush-300 text-blush-700 py-3 rounded-full font-bold hover:bg-blush-400 hover:text-white transition text-lg mt-6 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  {processing ? 'Processing...' : 'Place Order'}
                </button>
              </div>
            )}
          </div>

          {/* Order Summary Sidebar */}
          <div className="lg:col-span-1">
            <div className="bg-white rounded-3xl shadow-soft-lg p-6 sticky top-24">
              <h3 className="text-xl font-bold text-ink-800 mb-4">
                Order Summary
              </h3>

              <div className="space-y-3 mb-6">
                <div className="flex justify-between">
                  <span className="text-ink-600">Subtotal</span>
                  <span className="font-semibold">{formatPrice(getCartTotal())}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-ink-600">Shipping</span>
                  <span className="font-semibold text-mint-600">FREE</span>
                </div>
                <div className="border-t border-ink-100 pt-3 flex justify-between text-xl">
                  <span className="font-bold">Total</span>
                  <span className="font-bold text-lavender-600">
                    {formatPrice(getCartTotal())}
                  </span>
                </div>
              </div>

              <div className="space-y-2 text-sm">
                {cartItems.map((item) => (
                  <div key={item.id} className="flex justify-between">
                    <span className="text-ink-600">
                      {item.productName ? 
                        (item.productName.length > 20 ? item.productName.substring(0, 20) + '...' : item.productName)
                        : 'Product'
                      } x{item.quantity}
                    </span>
                    <span>{formatPrice(item.subtotal)}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default Checkout;