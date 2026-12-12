// src/pages/Home.js
import React, { useCallback, useState, useEffect } from 'react';
import Header from '../components/Header';
import ProductCard from '../components/ProductCard';
import Footer from '../components/Footer';
import { useProducts } from '../context/ProductContext';
import { useNavigate } from 'react-router-dom';

const Home = () => {
  const { getFlashDeals, getTopDeals, setCategory, categories } = useProducts();
  const navigate = useNavigate();
  const [flashDeals, setFlashDeals] = useState([]);
  const [topDeals, setTopDeals] = useState([]);
  const [loading, setLoading] = useState(true);

  const loadDeals = useCallback(async () => {
    setLoading(true);
    try {
      const [flash, top] = await Promise.all([
        getFlashDeals(),
        getTopDeals()
      ]);
      setFlashDeals(flash);
      setTopDeals(top);
    } catch (error) {
      console.error('Failed to load deals:', error);
    } finally {
      setLoading(false);
    }
  },[getFlashDeals, getTopDeals]);

  useEffect(() => {
    loadDeals();
  }, [loadDeals]);



  const shopByCategory = [
    { name: 'Electronics', icon: '💻', color: 'bg-blue-100' },
    { name: 'Clothing', icon: '👕', color: 'bg-pink-100' },
    { name: 'Home', icon: '🏠', color: 'bg-green-100' },
    { name: 'Sports', icon: '⚽', color: 'bg-orange-100' },
    { name: 'Toys', icon: '🧸', color: 'bg-purple-100' },
    { name: 'Beauty', icon: '💄', color: 'bg-red-100' },
    { name: 'Garden', icon: '🌱', color: 'bg-lime-100' },
    { name: 'Books', icon: '📚', color: 'bg-indigo-100' },
  ];

  const handleCategoryClick = (categoryName) => {
    setCategory(categories.includes(categoryName) ? categoryName : 'All');
    navigate('/products');
  };

  const handleViewAllDeals = () => {
    navigate('/products');
  };

  if (loading) {
    return (
      <div className="min-h-screen bg-gray-50">
        <Header />
        <div className="flex items-center justify-center h-96">
          <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600"></div>
        </div>
        <Footer />
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gray-50">
      <Header />

      {/* Hero Banner */}
      <div className="bg-gradient-to-r from-blue-500 to-blue-700 text-white py-12">
        <div className="max-w-7xl mx-auto px-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-4xl font-bold mb-2">Holiday Savings Are Here! 🎄</h2>
              <p className="text-xl mb-4">Save big on everything you need this season</p>
              <button 
                onClick={() => navigate('/products')}
                className="bg-yellow-400 text-blue-800 px-8 py-3 rounded-full font-bold hover:bg-yellow-500 transition"
              >
                Shop Now
              </button>
            </div>
            <div className="text-8xl">🎁</div>
          </div>
        </div>
      </div>

      {/* Flash Deals Banner */}
      {flashDeals.length > 0 && (
        <>
          <div className="bg-red-600 text-white py-3">
            <div className="max-w-7xl mx-auto px-4">
              <div className="flex items-center justify-between">
                <h3 className="text-xl font-bold">⚡ Flash Deals - Ending Soon!</h3>
                <span className="text-lg font-semibold">Limited Time!</span>
              </div>
            </div>
          </div>

          <div className="max-w-7xl mx-auto px-4 py-6">
            {/* Flash Deals Section */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
              {flashDeals.map(deal => (
                <ProductCard 
                  key={deal.id} 
                  product={deal} 
                  isFlashDeal={true}
                />
              ))}
            </div>
          </div>
        </>
      )}

      <div className="max-w-7xl mx-auto px-4 py-6">
        {/* Shop by Category */}
        <div className="mb-8">
          <h3 className="text-2xl font-bold mb-4 text-gray-800">Shop by Category</h3>
          <div className="grid grid-cols-4 md:grid-cols-8 gap-4">
            {shopByCategory.map((cat, idx) => (
              <button 
                key={idx} 
                onClick={() => handleCategoryClick(cat.name)}
                className={`${cat.color} rounded-lg p-4 hover:scale-105 transition flex flex-col items-center gap-2`}
              >
                <span className="text-4xl">{cat.icon}</span>
                <span className="text-xs font-semibold text-gray-700">{cat.name}</span>
              </button>
            ))}
          </div>
        </div>

        {/* Top Deals Section */}
        {topDeals.length > 0 && (
          <div>
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-2xl font-bold text-gray-800">Top Deals</h3>
              <button 
                onClick={handleViewAllDeals}
                className="text-blue-600 hover:underline font-semibold"
              >
                View All
              </button>
            </div>
            
            <div className="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-6 gap-4">
              {topDeals.map(deal => (
                <ProductCard 
                  key={deal.id} 
                  product={deal}
                />
              ))}
            </div>
          </div>
        )}

        {/* mart+ Banner */}
        <div className="mt-8 bg-gradient-to-r from-yellow-400 to-yellow-500 rounded-lg p-8 flex items-center justify-between">
          <div>
            <h3 className="text-3xl font-bold text-blue-900 mb-2">Try Thanga-mart+ free for 30 days</h3>
            <p className="text-blue-800 mb-4">Free delivery, member prices, and more!</p>
            <button className="bg-blue-600 text-white px-6 py-3 rounded-full font-bold hover:bg-blue-700">
              Start Free Trial
            </button>
          </div>
          <div className="text-8xl">⭐</div>
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default Home;