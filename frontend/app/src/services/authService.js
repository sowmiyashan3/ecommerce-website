import api, { refreshAccessToken, setAccessToken, toApiError } from './api';

export const authService = {
  async register(userData) {
    try {
      const { data } = await api.post('/api/auth/register', userData);
      setAccessToken(data.accessToken);
      return data;
    } catch (error) {
      const err = toApiError(error, 'Registration failed');
      if (err.fieldErrors) {
        err.message = Object.values(err.fieldErrors).join('. ');
      }
      throw err;
    }
  },

  async login(email, password) {
    try {
      const { data } = await api.post('/api/auth/login', { email, password });
      setAccessToken(data.accessToken);
      return data;
    } catch (error) {
      throw toApiError(error, 'Login failed');
    }
  },

  async logout() {
    try {
      await api.post('/api/auth/logout');
    } catch (error) {
      console.error('Logout call failed:', error);
    } finally {
      setAccessToken(null);
    }
  },

  /** Uses the refresh cookie to get a new access token. Returns the user, or null if not logged in. */
  async restoreSession() {
    try {
      const data = await refreshAccessToken();
      return data.user;
    } catch (error) {
      setAccessToken(null);
      return null;
    }
  },

  async getCurrentUser() {
    try {
      const { data } = await api.get('/api/auth/me');
      return data;
    } catch (error) {
      throw toApiError(error, 'Failed to get user data');
    }
  },
};
