import React from 'react';
import { SearchX, CloudOff, RefreshCw, SlidersHorizontal, ChevronLeft, ChevronRight } from 'lucide-react';
import Header from '../components/Header';
import ProductCard from '../components/ProductCard';
import Footer from '../components/Footer';
import EmptyState, { LoadingState } from '../components/EmptyState';
import { useProducts } from '../context/ProductContext';

const priceRanges = ['Under ₹500', '₹500 – ₹1,000', '₹1,000 – ₹2,500', '₹2,500 – ₹5,000', 'Over ₹5,000'];
const sortOptions = ['Best match', 'Price: low to high', 'Price: high to low', 'Customer rating'];

const ProductList = () => {
  const {
    filteredProducts, categories, selectedCategory, setCategory,
    searchQuery, clearSearch, isLoading, error, loadProducts,
    currentPage, totalPages, setCurrentPage,
  } = useProducts();

  // The API sends 20 products per page; with 50 products there are 3 pages.
  const goToPage = (page) => {
    setCurrentPage(page);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleClearFilters = () => {
    setCategory('All');
    clearSearch();
  };

  const count = filteredProducts.length;
  const title = searchQuery
    ? `Results for “${searchQuery}”`
    : selectedCategory && selectedCategory !== 'All' ? selectedCategory : 'All products';

  let content;
  if (isLoading) {
    content = <LoadingState label="Loading products…" />;
  } else if (error) {
    content = (
      <EmptyState
        icon={CloudOff}
        tint="peach"
        title="We couldn't reach the store"
        message="Our product catalogue isn't available right now. Please try again in a moment."
        action={
          <button onClick={loadProducts} className="btn-primary">
            <RefreshCw size={16} /> Try again
          </button>
        }
      />
    );
  } else if (count === 0) {
    content = (
      <EmptyState
        icon={SearchX}
        title="No products found"
        message={searchQuery
          ? `Nothing matched “${searchQuery}”. Try a different word or browse all products.`
          : 'There is nothing in this category yet. Try another one or clear your filters.'}
        action={<button onClick={handleClearFilters} className="btn-secondary">Clear filters</button>}
      />
    );
  } else {
    content = (
      <>
        <div className="grid grid-cols-2 gap-4 sm:gap-5 md:grid-cols-3 xl:grid-cols-4 2xl:grid-cols-5">
          {filteredProducts.map((product) => (
            <ProductCard key={product.id} product={product} />
          ))}
        </div>
        {totalPages > 1 && (
          <nav className="mt-8 flex items-center justify-center gap-3" aria-label="Pages">
            <button
              onClick={() => goToPage(currentPage - 1)}
              disabled={currentPage === 0}
              className="btn-secondary disabled:cursor-not-allowed disabled:opacity-40"
            >
              <ChevronLeft size={16} /> Previous
            </button>
            <span className="text-sm font-semibold text-ink-500">
              Page {currentPage + 1} of {totalPages}
            </span>
            <button
              onClick={() => goToPage(currentPage + 1)}
              disabled={currentPage >= totalPages - 1}
              className="btn-secondary disabled:cursor-not-allowed disabled:opacity-40"
            >
              Next <ChevronRight size={16} />
            </button>
          </nav>
        )}
      </>
    );
  }

  return (
    <div className="min-h-screen bg-cream">
      <Header />

      <div className="page-container py-8">
        {/* Page heading */}
        <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
          <div>
            <h1 className="text-3xl font-black text-ink-900">{title}</h1>
            {!isLoading && !error && (
              <p className="mt-1 text-ink-500">
                {count} {count === 1 ? 'product' : 'products'}
              </p>
            )}
          </div>
          {(searchQuery || selectedCategory !== 'All') && (
            <button onClick={handleClearFilters} className="btn-ghost px-4 py-2">Clear filters</button>
          )}
        </div>

        <div className="flex flex-col gap-6 lg:flex-row">
          {/* Sidebar filters */}
          <aside className="lg:w-64 lg:flex-shrink-0">
            <div className="card space-y-6 p-5 lg:sticky lg:top-32">
              <div>
                <h3 className="mb-3 flex items-center gap-2 font-extrabold text-ink-900">
                  <SlidersHorizontal size={16} className="text-lavender-500" /> Categories
                </h3>
                <div className="flex flex-wrap gap-2 lg:flex-col lg:gap-1">
                  {categories.map((category) => (
                    <button
                      key={category}
                      onClick={() => setCategory(category)}
                      className={`rounded-full px-4 py-2 text-left text-sm font-semibold transition lg:rounded-2xl ${
                        selectedCategory === category
                          ? 'bg-lavender-500 text-white shadow-glow'
                          : 'bg-ink-50 text-ink-600 hover:bg-lavender-50 hover:text-lavender-700 lg:bg-transparent'
                      }`}
                    >
                      {category}
                    </button>
                  ))}
                </div>
              </div>

              <div className="hidden border-t border-ink-100 pt-5 lg:block">
                <h3 className="mb-3 font-extrabold text-ink-900">Price</h3>
                <div className="space-y-2">
                  {priceRanges.map((range) => (
                    <label key={range} className="flex cursor-pointer items-center gap-2 text-sm text-ink-600">
                      <input type="checkbox" className="h-4 w-4 rounded accent-lavender-500" />
                      {range}
                    </label>
                  ))}
                </div>
              </div>

              <div className="hidden border-t border-ink-100 pt-5 lg:block">
                <h3 className="mb-3 font-extrabold text-ink-900">Rating</h3>
                <div className="space-y-2">
                  {['4 ★ & up', '3 ★ & up'].map((r) => (
                    <label key={r} className="flex cursor-pointer items-center gap-2 text-sm text-ink-600">
                      <input type="checkbox" className="h-4 w-4 rounded accent-lavender-500" />
                      {r}
                    </label>
                  ))}
                </div>
              </div>
            </div>
          </aside>

          {/* Products */}
          <div className="min-w-0 flex-1">
            <div className="card mb-6 flex flex-wrap items-center gap-2 p-2 pl-5">
              <span className="mr-2 text-sm font-bold text-ink-500">Sort by</span>
              {sortOptions.map((option, i) => (
                <button
                  key={option}
                  className={`rounded-full px-4 py-1.5 text-sm font-semibold transition ${
                    i === 0 ? 'bg-lavender-100 text-lavender-700' : 'text-ink-500 hover:bg-lavender-50 hover:text-lavender-700'
                  }`}
                >
                  {option}
                </button>
              ))}
            </div>

            {content}
          </div>
        </div>
      </div>

      <Footer />
    </div>
  );
};

export default ProductList;
