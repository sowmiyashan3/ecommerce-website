import React from 'react';
import { Star, ShoppingBag, Clock } from 'lucide-react';
import { useCart } from '../context/CartContext';
import { useNavigate } from 'react-router-dom';
import ProductImage from './ProductImage';
import { formatPrice } from '../utils/format';

const ProductCard = ({ product, isFlashDeal = false }) => {
  const { addToCart } = useCart();
  const navigate = useNavigate();

  const discount = product.originalPrice && product.originalPrice > product.price
    ? Math.round(((product.originalPrice - product.price) / product.originalPrice) * 100)
    : null;

  const handleAddToCart = (e) => {
    e.stopPropagation();
    addToCart(product);
  };

  const handleCardClick = () => {
    navigate(`/product/${product.id}`);
  };

  return (
    <div
      onClick={handleCardClick}
      className={`group relative flex cursor-pointer flex-col rounded-3xl border bg-white p-3 shadow-soft transition duration-300 hover:-translate-y-1 hover:shadow-soft-lg ${
        isFlashDeal ? 'border-blush-200' : 'border-ink-100'
      }`}
    >
      {discount && (
        <span className={`chip absolute left-5 top-5 z-10 ${isFlashDeal ? 'bg-blush-400 text-white' : 'bg-blush-100 text-blush-600'}`}>
          {discount}% off
        </span>
      )}

      <div className="mb-3 flex h-44 items-center justify-center overflow-hidden rounded-2xl bg-gradient-to-br from-lavender-50 to-blush-50 p-3">
        <ProductImage
          src={product.primaryImage}
          alt={product.name}
          className="h-full w-full rounded-xl transition duration-300 group-hover:scale-105"
        />
      </div>

      <div className="flex flex-1 flex-col px-1">
        {product.brand && (
          <p className="mb-0.5 text-xs font-semibold uppercase tracking-wider text-ink-400">{product.brand}</p>
        )}
        <h4 className="line-clamp-2 mb-1.5 min-h-[2.5rem] text-sm font-bold leading-snug text-ink-900">
          {product.name}
        </h4>

        {product.rating && (
          <div className="mb-2 flex items-center gap-1 text-xs">
            <Star size={14} className="fill-butter-400 text-butter-400" />
            <span className="font-bold text-ink-700">{product.rating}</span>
            <span className="text-ink-400">({product.reviewCount || 0})</span>
          </div>
        )}

        <div className="mb-3 mt-auto flex items-baseline gap-2">
          <span className={`text-lg font-extrabold ${isFlashDeal ? 'text-blush-600' : 'text-ink-900'}`}>
            {formatPrice(product.price)}
          </span>
          {product.originalPrice && (
            <span className="text-xs text-ink-400 line-through">
              {formatPrice(product.originalPrice)}
            </span>
          )}
        </div>

        {isFlashDeal && product.timeLeft && (
          <div className="mb-2 flex items-center gap-1 text-xs text-ink-500">
            <Clock size={12} /> Ends in {product.timeLeft}
          </div>
        )}

        <button
          onClick={handleAddToCart}
          className="flex w-full items-center justify-center gap-2 rounded-full bg-lavender-100 py-2.5 text-sm font-bold text-lavender-700 transition hover:bg-lavender-500 hover:text-white"
        >
          <ShoppingBag size={16} />
          Add to cart
        </button>
      </div>
    </div>
  );
};

export default ProductCard;
