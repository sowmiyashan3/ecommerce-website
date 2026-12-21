import { render, screen } from '@testing-library/react';
import ProductCard from './components/ProductCard';
import { formatPrice } from './utils/format';

jest.mock('./context/CartContext', () => ({ useCart: () => ({ addToCart: jest.fn() }) }));
jest.mock('react-router-dom', () => ({ useNavigate: () => jest.fn() }), { virtual: true });

const product = {
  id: 1,
  name: 'Wireless Headphones',
  price: 2499,
  originalPrice: 3999,
  rating: 4.5,
  reviewCount: 10,
  primaryImage: '/images/products/headphones.svg',
};

test('product card shows the name, price and real image from the API', () => {
  render(<ProductCard product={product} />);
  expect(screen.getByText('Wireless Headphones')).toBeInTheDocument();
  expect(screen.getByText(formatPrice(2499))).toBeInTheDocument();
  expect(screen.getByAltText('Wireless Headphones')).toHaveAttribute('src', '/images/products/headphones.svg');
});

test('product card falls back to a placeholder when there is no image', () => {
  render(<ProductCard product={{ ...product, primaryImage: null }} />);
  expect(screen.getByAltText('Wireless Headphones')).toHaveAttribute('src', '/images/placeholder.svg');
});
