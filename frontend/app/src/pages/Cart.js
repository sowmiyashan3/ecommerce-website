import React from 'react';
import { useNavigate } from 'react-router-dom';
import Header from '../components/Header';
import Footer from '../components/Footer';
import { useCart } from '../context/CartContext';
import { Trash2, Plus, Minus } from 'lucide-react';
import ProductImage from '../components/ProductImage';
import { formatPrice } from '../utils/format';

const Cart = () => {
  const navigate = useNavigate();
  const { cartItems, removeFromCart, updateQuantity, getCartTotal, clearCart } = useCart();

  const handleCheckout = () => {
    if (cartItems.length > 0) {
      navigate('/checkout');
    }
  };

  const handleContinueShopping = () => {
    navigate('/products');
  };

  if (cartItems.length === 0) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="page-container py-12">
          <div className="bg-white rounded-3xl shadow-soft-lg p-12 text-center">
            <div className="text-8xl mb-6">🛒</div>
            <h2 className="text-3xl font-black text-ink-800 mb-4">
              Your cart is empty
            </h2>
            <p className="text-ink-600 mb-6">
              Looks like you haven't added anything to your cart yet
            </p>
            <button
              onClick={handleContinueShopping}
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
        <h1 className="text-3xl font-black text-ink-800 mb-6">Shopping Cart</h1>

        <div className="grid lg:grid-cols-3 gap-6">
          {/* Cart Items */}
          <div className="lg:col-span-2 space-y-4">
            {cartItems.map((item) => (
              <div
                key={item.id}
                className="bg-white rounded-3xl shadow-soft p-6 flex gap-6"
              >
                {/* Product Image */}
                <div className="flex-shrink-0 w-24 h-24 bg-ink-50 rounded-xl flex items-center justify-center">
                  <ProductImage src={item.productImage} alt={item.productName} className="h-full w-full" />
                </div>

                {/* Product Info */}
                <div className="flex-1">
                  <h3 className="font-bold text-lg text-ink-800 mb-2">
                    {item.productName}
                  </h3>

                  <div className="flex items-center gap-4">
                    {/* Quantity Controls */}
                    <div className="flex items-center gap-2 border border-ink-200 rounded-xl">
                      <button
                        onClick={() => updateQuantity(item.id, item.quantity - 1)}
                        className="p-2 hover:bg-ink-100"
                      >
                        <Minus size={16} />
                      </button>
                      <span className="px-4 font-semibold">{item.quantity}</span>
                      <button
                        onClick={() => updateQuantity(item.id, item.quantity + 1)}
                        className="p-2 hover:bg-ink-100"
                      >
                        <Plus size={16} />
                      </button>
                    </div>

                    {/* Remove Button */}
                    <button
                      onClick={() => removeFromCart(item.id)}
                      className="flex items-center gap-1 text-rose-600 hover:text-rose-700 text-sm"
                    >
                      <Trash2 size={16} />
                      Remove
                    </button>
                  </div>
                </div>

                {/* Price */}
                <div className="text-right">
                  <div className="text-2xl font-extrabold text-lavender-600 mb-2">
                    {formatPrice(item.subtotal)}
                  </div>
                  <div className="text-sm text-ink-500">
                    {formatPrice(item.price)} each
                  </div>
                </div>
              </div>
            ))}

            {/* Clear Cart Button */}
            <button
              onClick={clearCart}
              className="text-rose-600 hover:text-rose-700 font-semibold"
            >
              Clear Cart
            </button>
          </div>

          {/* Order Summary */}
          <div className="lg:col-span-1">
            <div className="bg-white rounded-3xl shadow-soft-lg p-6 sticky top-24">
              <h2 className="text-2xl font-extrabold text-ink-800 mb-6">
                Order Summary
              </h2>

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
                <p className="text-xs text-ink-500">Prices include taxes. This is the amount you will be charged.</p>
              </div>

              <button
                onClick={handleCheckout}
                className="w-full bg-blush-300 text-blush-700 py-3 rounded-full font-bold hover:bg-blush-400 hover:text-white transition text-lg mb-3"
              >
                Proceed to Checkout
              </button>

              <button
                onClick={handleContinueShopping}
                className="w-full bg-lavender-500 text-white py-3 rounded-full font-bold hover:bg-lavender-600 transition"
              >
                Continue Shopping
              </button>

              <div className="mt-6 p-4 bg-lavender-50 rounded-3xl">
                <p className="text-sm text-lavender-800 font-semibold mb-2">
                  💳 T-mart+ members save more!
                </p>
                <p className="text-xs text-lavender-700">
                  Get free delivery on orders over $35
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default Cart;