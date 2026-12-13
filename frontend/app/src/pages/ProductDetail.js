import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import Header from '../components/Header';
import Footer from '../components/Footer';
import { useProducts } from '../context/ProductContext';
import { useCart } from '../context/CartContext';
import { Star, Truck, Shield, ArrowLeft } from 'lucide-react';
import ProductImage from '../components/ProductImage';
import { formatPrice } from '../utils/format';

const ProductDetail = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const { getProductById } = useProducts();
  const { addToCart } = useCart();
  const [quantity, setQuantity] = useState(1);
  const [product, setProduct] = useState(null);
  const [selectedImage, setSelectedImage] = useState(null);
  const [loading, setLoading] = useState(true);

  // getProductById calls the API, so wait for it (it used to render a Promise).
  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    getProductById(id)
      .then((p) => { if (!cancelled) { setProduct(p); setSelectedImage(p.primaryImage); } })
      .catch(() => { if (!cancelled) setProduct(null); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [id, getProductById]);

  if (loading) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="flex justify-center py-24">
          <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-lavender-400"></div>
        </div>
      </div>
    );
  }

  if (!product) {
    return (
      <div className="min-h-screen bg-cream">
        <Header />
        <div className="page-container py-12 text-center">
          <h2 className="text-2xl font-extrabold text-ink-800 mb-4">Product not found</h2>
          <button
            onClick={() => navigate('/')}
            className="bg-lavender-500 text-white px-6 py-2 rounded-xl hover:bg-lavender-600"
          >
            Back to Home
          </button>
        </div>
        <Footer />
      </div>
    );
  }

  // stockQuantity comes from product-service. null means "not tracked" (treat as in stock).
  const stock = product?.stockQuantity;
  const outOfStock = stock === 0;
  const lowStock = stock != null && stock > 0 && stock <= 5;
  const maxQuantity = stock != null && stock > 0 ? Math.min(99, stock) : 99;

  const handleAddToCart = async () => {
    const result = await addToCart(product, quantity);
    if (result?.success) {
      navigate('/cart');
    }
  };

  const handleBuyNow = () => {
    handleAddToCart();
  };

  return (
    <div className="min-h-screen bg-cream">
      <Header />

      <div className="page-container py-6">
        {/* Breadcrumb */}
        <button
          onClick={() => navigate(-1)}
          className="flex items-center gap-2 text-lavender-600 hover:underline mb-6"
        >
          <ArrowLeft size={20} />
          Back to products
        </button>

        <div className="bg-white rounded-3xl shadow-soft-lg overflow-hidden">
          <div className="grid md:grid-cols-2 gap-8 p-8">
            {/* Product Image */}
            <div>
              <div className="flex items-center justify-center bg-ink-50 rounded-3xl p-6 h-96">
                <ProductImage src={selectedImage} alt={product.name} className="h-full w-full" />
              </div>
              {product.imageUrls && product.imageUrls.length > 1 && (
                <div className="flex gap-2 mt-4">
                  {product.imageUrls.map((url) => (
                    <button
                      key={url}
                      onClick={() => setSelectedImage(url)}
                      className={`w-16 h-16 bg-ink-50 rounded-xl border-2 ${selectedImage === url ? 'border-lavender-400' : 'border-transparent'}`}
                    >
                      <ProductImage src={url} alt={product.name} className="h-full w-full" />
                    </button>
                  ))}
                </div>
              )}
            </div>

            {/* Product Info */}
            <div>
              <h1 className="text-3xl font-black text-ink-800 mb-4">
                {product.name}
              </h1>

              {/* Rating */}
              <div className="flex items-center gap-2 mb-4">
                <div className="flex items-center gap-1">
                  {[...Array(5)].map((_, i) => (
                    <Star
                      key={i}
                      size={20}
                      fill={i < Math.floor(product.rating) ? '#FFA500' : 'none'}
                      color="#FFA500"
                    />
                  ))}
                </div>
                <span className="font-semibold">{product.rating}</span>
                <span className="text-ink-500">({product.reviewCount || 0} reviews)</span>
              </div>

              {/* Price */}
              <div className="mb-6">
                <div className="flex items-baseline gap-3 mb-2">
                  <span className="text-4xl font-black text-lavender-600">
                    {formatPrice(product.price)}
                  </span>
                  {product.originalPrice && (
                    <>
                      <span className="text-xl text-ink-500 line-through">
                        {formatPrice(product.originalPrice)}
                      </span>
                      <span className="bg-rose-100 text-rose-600 px-2 py-1 rounded-xl text-sm font-bold">
                        Save {formatPrice(product.originalPrice - product.price)}
                      </span>
                    </>
                  )}
                </div>
                <p className="text-sm text-ink-600">Price when purchased online</p>
              </div>

              {/* Description */}
              <div className="mb-6 pb-6 border-b border-ink-100">
                <h3 className="font-bold text-lg mb-2">About this item</h3>
                <p className="text-ink-700">{product.description}</p>
              </div>

              {/* Features */}
              <div className="mb-6 space-y-3">
                <div className="flex items-center gap-3">
                  <Truck className="text-mint-600" size={24} />
                  <div>
                    <p className="font-semibold">Free shipping</p>
                    <p className="text-sm text-ink-600">Arrives by Dec 28</p>
                  </div>
                </div>
                <div className="flex items-center gap-3">
                  <Shield className="text-lavender-600" size={24} />
                  <div>
                    <p className="font-semibold">90-day returns</p>
                    <p className="text-sm text-ink-600">Free & easy returns</p>
                  </div>
                </div>
              </div>

              {/* Quantity Selector */}
              <div className="mb-6">
                <label className="block font-semibold mb-2">Quantity:</label>
                <div className="flex items-center gap-3">
                  <button
                    onClick={() => setQuantity(Math.max(1, quantity - 1))}
                    className="bg-ink-200 hover:bg-ink-300 px-4 py-2 rounded-xl font-bold"
                  >
                    -
                  </button>
                  <span className="text-xl font-semibold w-12 text-center">
                    {quantity}
                  </span>
                  <button
                    onClick={() => setQuantity(Math.min(maxQuantity, quantity + 1))}
                    className="bg-ink-200 hover:bg-ink-300 px-4 py-2 rounded-xl font-bold"
                  >
                    +
                  </button>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="space-y-3">
                <button
                  onClick={handleAddToCart}
                  disabled={outOfStock}
                  className="w-full bg-lavender-500 text-white py-3 rounded-full font-bold hover:bg-lavender-600 transition text-lg disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {outOfStock ? 'Out of stock' : 'Add to Cart'}
                </button>
                <button
                  onClick={handleBuyNow}
                  disabled={outOfStock}
                  className="w-full bg-blush-300 text-blush-700 py-3 rounded-full font-bold hover:bg-blush-400 hover:text-white transition text-lg disabled:cursor-not-allowed disabled:opacity-50"
                >
                  Buy Now
                </button>
              </div>
            </div>
          </div>

          {/* Additional Info */}
          <div className="border-t border-ink-100 p-8">
            <h3 className="text-2xl font-extrabold mb-4">Product Specifications</h3>
            <div className="grid md:grid-cols-2 gap-4">
              <div className="flex justify-between py-2 border-b border-ink-100">
                <span className="font-semibold">Category:</span>
                <span>{product.category}</span>
              </div>
              <div className="flex justify-between py-2 border-b border-ink-100">
                <span className="font-semibold">Item ID:</span>
                <span>#{product.id.toString().padStart(6, '0')}</span>
              </div>
              <div className="flex justify-between py-2 border-b border-ink-100">
                <span className="font-semibold">Availability:</span>
                {outOfStock ? (
                  <span className="text-blush-600 font-semibold">Out of stock</span>
                ) : lowStock ? (
                  <span className="text-peach-600 font-semibold">Only {stock} left</span>
                ) : (
                  <span className="text-mint-600 font-semibold">In Stock</span>
                )}
              </div>
              <div className="flex justify-between py-2 border-b border-ink-100">
                <span className="font-semibold">Shipping:</span>
                <span>Free 2-day shipping</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default ProductDetail;