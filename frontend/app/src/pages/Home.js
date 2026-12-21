// src/pages/Home.js
import React, { useCallback, useState, useEffect } from 'react';
import { ArrowRight, Zap, Sparkles, PackageOpen, RefreshCw, Crown } from 'lucide-react';
import Header from '../components/Header';
import ProductCard from '../components/ProductCard';
import Footer from '../components/Footer';
import EmptyState, { LoadingState } from '../components/EmptyState';
import { useProducts } from '../context/ProductContext';
import { useNavigate } from 'react-router-dom';

const shopByCategory = [
  { name: 'Electronics', icon: '💻', color: 'bg-sky-100 hover:bg-sky-200' },
  { name: 'Clothing', icon: '👕', color: 'bg-blush-100 hover:bg-blush-200' },
  { name: 'Home', icon: '🏠', color: 'bg-mint-100 hover:bg-mint-200' },
  { name: 'Sports', icon: '⚽', color: 'bg-peach-100 hover:bg-peach-200' },
  { name: 'Toys', icon: '🧸', color: 'bg-lavender-100 hover:bg-lavender-200' },
  { name: 'Beauty', icon: '💄', color: 'bg-blush-50 hover:bg-blush-100' },
  { name: 'Garden', icon: '🌱', color: 'bg-mint-50 hover:bg-mint-100' },
  { name: 'Books', icon: '📚', color: 'bg-butter-100 hover:bg-butter-200' },
];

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

  const handleCategoryClick = (categoryName) => {
    setCategory(categories.includes(categoryName) ? categoryName : 'All');
    navigate('/products');
  };

  const noDeals = !loading && flashDeals.length === 0 && topDeals.length === 0;

  return (
    <div className="min-h-screen bg-cream">
      <Header />

      {/* Hero */}
      <section className="page-container pt-6">
        <div className="relative overflow-hidden rounded-4xl bg-gradient-to-br from-lavender-100 via-blush-100 to-peach-100 px-6 py-12 sm:px-12 lg:py-16">
          <div className="pointer-events-none absolute -right-16 -top-16 h-72 w-72 rounded-full bg-white/40 blur-2xl" />
          <div className="pointer-events-none absolute -bottom-24 left-1/3 h-72 w-72 rounded-full bg-mint-100/70 blur-3xl" />
          <div className="relative flex flex-col items-start justify-between gap-8 md:flex-row md:items-center">
            <div className="max-w-2xl">
              <span className="chip mb-4 bg-white/80 text-lavender-700">
                <Sparkles size={14} /> Holiday sale is live
              </span>
              <h1 className="mb-4 text-4xl font-black leading-tight text-ink-900 sm:text-5xl lg:text-6xl">
                Soft prices for the <span className="text-lavender-600">cosiest</span> season.
              </h1>
              <p className="mb-8 text-lg text-ink-600">
                Save big on gifts, gadgets and home comforts. Free delivery on every order.
              </p>
              <div className="flex flex-wrap gap-3">
                <button onClick={() => navigate('/products')} className="btn-primary px-8">
                  Shop now <ArrowRight size={18} />
                </button>
                <button onClick={() => handleCategoryClick('Electronics')} className="btn-secondary">
                  Browse gadgets
                </button>
              </div>
            </div>
            <div className="hidden select-none md:block">
              <div className="relative flex h-56 w-56 items-center justify-center rounded-full bg-white/60 text-9xl shadow-soft-lg lg:h-64 lg:w-64">
                🎁
                <span className="absolute -left-4 top-6 rounded-2xl bg-white px-3 py-2 text-sm font-extrabold text-blush-600 shadow-soft">
                  Up to 40% off
                </span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <main className="page-container space-y-14 py-10">
        {/* Shop by category */}
        <section>
          <h2 className="section-title mb-5">Shop by category</h2>
          <div className="grid grid-cols-4 gap-3 sm:gap-4 lg:grid-cols-8">
            {shopByCategory.map((cat) => (
              <button
                key={cat.name}
                onClick={() => handleCategoryClick(cat.name)}
                className={`${cat.color} group flex flex-col items-center gap-2 rounded-3xl px-2 py-5 transition duration-300 hover:-translate-y-1`}
              >
                <span className="text-4xl transition group-hover:scale-110">{cat.icon}</span>
                <span className="text-xs font-bold text-ink-700 sm:text-sm">{cat.name}</span>
              </button>
            ))}
          </div>
        </section>

        {loading && <LoadingState label="Finding today's best deals…" />}

        {/* Flash deals */}
        {flashDeals.length > 0 && (
          <section>
            <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
              <h2 className="section-title flex items-center gap-3">
                <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-blush-100 text-blush-500">
                  <Zap size={20} className="fill-blush-400" />
                </span>
                Flash deals
              </h2>
              <span className="chip bg-blush-100 px-4 py-1.5 text-sm text-blush-600">Ending soon · limited stock</span>
            </div>
            <div className="grid grid-cols-2 gap-4 sm:gap-5 lg:grid-cols-4">
              {flashDeals.map((deal) => (
                <ProductCard key={deal.id} product={deal} isFlashDeal={true} />
              ))}
            </div>
          </section>
        )}

        {/* Top deals */}
        {topDeals.length > 0 && (
          <section>
            <div className="mb-5 flex items-center justify-between">
              <h2 className="section-title">Top deals</h2>
              <button onClick={() => navigate('/products')} className="link flex items-center gap-1">
                View all <ArrowRight size={16} />
              </button>
            </div>
            <div className="grid grid-cols-2 gap-4 sm:gap-5 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5 2xl:grid-cols-6">
              {topDeals.map((deal) => (
                <ProductCard key={deal.id} product={deal} />
              ))}
            </div>
          </section>
        )}

        {/* No deals (e.g. the product service isn't running yet) */}
        {noDeals && (
          <EmptyState
            icon={PackageOpen}
            tint="peach"
            title="Our shelves are being stocked"
            message="We couldn't load today's deals just now. Please check back in a little while."
            action={
              <button onClick={loadDeals} className="btn-secondary">
                <RefreshCw size={16} /> Try again
              </button>
            }
          />
        )}

        {/* T-mart+ banner */}
        <section className="relative overflow-hidden rounded-4xl bg-gradient-to-r from-butter-100 via-peach-100 to-blush-100 p-8 sm:p-12">
          <div className="pointer-events-none absolute -right-10 -top-10 h-52 w-52 rounded-full bg-white/50 blur-2xl" />
          <div className="relative flex flex-col items-start justify-between gap-6 md:flex-row md:items-center">
            <div>
              <span className="chip mb-3 bg-white/80 text-peach-600">
                <Crown size={14} /> Membership
              </span>
              <h3 className="mb-2 text-3xl font-black text-ink-900">Try T-mart+ free for 30 days</h3>
              <p className="text-ink-600">Free delivery, member-only prices, early access to sales and more.</p>
            </div>
            <button className="btn-primary px-8">Start free trial</button>
          </div>
        </section>
      </main>

      <Footer />
    </div>
  );
};

export default Home;
