// src/components/Header.js
import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Search, ShoppingBag, User, LogOut, Package, Sparkles } from 'lucide-react';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { useProducts } from '../context/ProductContext';

export const Logo = ({ className = '' }) => (
  <Link to="/" className={`group flex items-center gap-2 ${className}`} aria-label="T-mart home">
    <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-lavender-300 via-blush-300 to-peach-200 text-white shadow-soft transition group-hover:rotate-6">
      <Sparkles size={20} strokeWidth={2.5} />
    </span>
    <span className="text-2xl font-black tracking-tight text-ink-900">
      T<span className="text-lavender-500">-</span>mart
    </span>
  </Link>
);

const Header = () => {
  const navigate = useNavigate();
  const { getCartCount } = useCart();
  const { user, isAuthenticated, logout } = useAuth();
  const { searchProducts, categories, selectedCategory, setCategory } = useProducts();
  const [searchQuery, setSearchQuery] = useState('');
  const [showUserMenu, setShowUserMenu] = useState(false);
  const cartCount = getCartCount();

  const handleSearch = (e) => {
    e.preventDefault();
    if (searchQuery.trim()) {
      searchProducts(searchQuery);
      navigate('/products');
    }
  };

  const handleLogout = async () => {
    await logout();
    setShowUserMenu(false);
    navigate('/');
  };

  const goToCategory = (category) => {
    setCategory(category);
    navigate('/products');
  };

  const searchForm = (extraClass) => (
    <form onSubmit={handleSearch} className={extraClass} role="search">
      <div className="relative">
        <Search size={18} className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-ink-400" />
        <input
          type="text"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search everything at T-mart"
          aria-label="Search products"
          className="w-full rounded-full border border-transparent bg-lavender-50 py-2.5 pl-11 pr-24 text-sm text-ink-900 placeholder-ink-400 transition focus:border-lavender-300 focus:bg-white focus:outline-none focus:ring-4 focus:ring-lavender-100"
        />
        <button
          type="submit"
          className="absolute right-1.5 top-1/2 -translate-y-1/2 rounded-full bg-lavender-500 px-4 py-1.5 text-sm font-bold text-white transition hover:bg-lavender-600"
        >
          Search
        </button>
      </div>
    </form>
  );

  return (
    <header className="sticky top-0 z-50 border-b border-lavender-100 bg-white/80 backdrop-blur-md">
      <div className="page-container">
        <div className="flex items-center justify-between gap-4 py-3">
          <Logo />

          {searchForm('mx-6 hidden max-w-xl flex-1 md:block')}

          <div className="flex items-center gap-1 sm:gap-2">
            {/* Account */}
            <div className="relative">
              <button
                onClick={() => {
                  if (!isAuthenticated) {
                    navigate('/login');
                  } else {
                    setShowUserMenu(!showUserMenu);
                  }
                }}
                className="flex items-center gap-2 rounded-full px-2 py-1.5 text-ink-700 transition hover:bg-lavender-50 sm:px-3"
              >
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-lavender-100 text-lavender-600">
                  <User size={18} />
                </span>
                <span className="hidden text-left leading-tight sm:block">
                  <span className="block text-xs text-ink-500">
                    {isAuthenticated ? `Hi, ${user?.firstName || 'there'}` : 'Sign in'}
                  </span>
                  <span className="block text-sm font-bold text-ink-900">Account</span>
                </span>
              </button>

              {showUserMenu && isAuthenticated && (
                <div className="absolute right-0 z-50 mt-2 w-52 overflow-hidden rounded-2xl border border-ink-100 bg-white p-1.5 shadow-soft-lg">
                  <button
                    onClick={() => {
                      navigate('/profile');
                      setShowUserMenu(false);
                    }}
                    className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-sm text-ink-700 hover:bg-lavender-50"
                  >
                    <User size={16} />
                    My Profile
                  </button>
                  <button
                    onClick={() => {
                      navigate('/orders');
                      setShowUserMenu(false);
                    }}
                    className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-sm text-ink-700 hover:bg-lavender-50"
                  >
                    <Package size={16} />
                    My Orders
                  </button>
                  <div className="my-1 h-px bg-ink-100" />
                  <button
                    onClick={handleLogout}
                    className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-sm text-blush-600 hover:bg-blush-50"
                  >
                    <LogOut size={16} />
                    Logout
                  </button>
                </div>
              )}
            </div>

            {/* Cart */}
            <button
              onClick={() => navigate('/cart')}
              aria-label={`Cart, ${cartCount} items`}
              className="relative flex h-11 w-11 items-center justify-center rounded-full bg-blush-100 text-blush-600 transition hover:bg-blush-200"
            >
              <ShoppingBag size={20} />
              {cartCount > 0 && (
                <span className="absolute -right-1 -top-1 flex h-5 min-w-[1.25rem] items-center justify-center rounded-full bg-lavender-500 px-1 text-[11px] font-bold text-white ring-2 ring-white">
                  {cartCount}
                </span>
              )}
            </button>
          </div>
        </div>

        {searchForm('pb-3 md:hidden')}

        {/* Category strip (only once categories have loaded from the backend) */}
        {categories.length > 1 && (
          <nav className="-mx-1 flex gap-1 overflow-x-auto pb-2 text-sm" aria-label="Categories">
            {categories.map((category) => (
              <button
                key={category}
                onClick={() => goToCategory(category)}
                className={`whitespace-nowrap rounded-full px-3 py-1 font-semibold transition ${
                  selectedCategory === category
                    ? 'bg-lavender-100 text-lavender-700'
                    : 'text-ink-500 hover:bg-lavender-50 hover:text-lavender-700'
                }`}
              >
                {category === 'All' ? 'All products' : category}
              </button>
            ))}
          </nav>
        )}
      </div>
    </header>
  );
};

export default Header;
