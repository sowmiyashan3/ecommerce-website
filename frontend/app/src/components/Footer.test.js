import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Footer from './Footer';
import ProtectedRoute from './ProtectedRoute';
import ProductDetail from '../pages/ProductDetail';

jest.mock('./Header', () => ({
  __esModule: true,
  default: () => null,
  Logo: () => null,
}));
jest.mock('../context/AuthContext', () => ({ useAuth: () => ({ isLoading: true }) }));
jest.mock('../context/CartContext', () => ({ useCart: () => ({ addToCart: jest.fn() }) }));
jest.mock('../context/ProductContext', () => ({
  useProducts: () => ({ getProductById: () => new Promise(() => {}) }),
}));

test('footer shows the requested copyright', () => {
  render(<Footer />);
  expect(screen.getByText('© T-mart 2026')).toBeInTheDocument();
});

test('footer is shown while a product is loading', () => {
  render(<MemoryRouter><ProductDetail /></MemoryRouter>);
  expect(screen.getByText('© T-mart 2026')).toBeInTheDocument();
});

test('footer is shown while a protected page is loading', () => {
  render(<MemoryRouter><ProtectedRoute><div>Protected page</div></ProtectedRoute></MemoryRouter>);
  expect(screen.getByText('© T-mart 2026')).toBeInTheDocument();
});
