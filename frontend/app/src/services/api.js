import axios from 'axios';

// API base URL, empty means same site
export const API_BASE_URL = (process.env.REACT_APP_API_URL || '').replace(/\/$/, '');

// Access token stays in memory, refresh token is in a cookie
let accessToken = null;

export const setAccessToken = (token) => {
  accessToken = token;
};

export const getAccessToken = () => accessToken;

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
  withCredentials: true, // send the refresh cookie to /api/auth
  timeout: 15000,
});

api.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  return config;
});

// If we get HTML instead of JSON, the backend isn't reachable
const isHtmlResponse = (response) => {
  const type = String(response?.headers?.['content-type'] || '');
  return type.includes('text/html') || (typeof response?.data === 'string' && response.data.trimStart().startsWith('<'));
};

const backendUnavailable = (config) => {
  const error = new Error('The server is not available right now.');
  error.config = config;
  error.response = { status: 503, data: { message: 'The server is not available right now. Please try again later.' } };
  return error;
};

// Only one refresh call at a time, even if several requests fail together.
let refreshPromise = null;

export const refreshAccessToken = () => {
  if (!refreshPromise) {
    refreshPromise = axios
      .post(`${API_BASE_URL}/api/auth/refresh`, null, { withCredentials: true })
      .then((response) => {
        if (isHtmlResponse(response) || !response.data?.accessToken) {
          throw backendUnavailable(response.config);
        }
        setAccessToken(response.data.accessToken);
        return response.data;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
};

const isAuthCall = (url = '') =>
  ['/api/auth/login', '/api/auth/register', '/api/auth/refresh', '/api/auth/logout'].some((p) => url.includes(p));

api.interceptors.response.use(
  (response) => (isHtmlResponse(response) ? Promise.reject(backendUnavailable(response.config)) : response),
  async (error) => {
    const original = error.config || {};

    // Access token expired: refresh once and retry the original request.
    if (error.response?.status === 401 && !original._retry && !isAuthCall(original.url)) {
      original._retry = true;
      try {
        await refreshAccessToken();
        original.headers = { ...original.headers, Authorization: `Bearer ${accessToken}` };
        return api(original);
      } catch (refreshError) {
        setAccessToken(null);
        // Tell AuthContext the session is over; it updates the UI.
        window.dispatchEvent(new Event('auth:logout'));
      }
    }

    if (!error.response) {
      console.error('No response from server. Is the backend running?');
    }
    return Promise.reject(error);
  }
);

/** Turns an axios error into { message, fieldErrors } for the UI. */
export const toApiError = (error, fallback) => {
  const data = error?.response?.data;
  return {
    status: error?.response?.status,
    message: data?.message || fallback,
    fieldErrors: data?.fieldErrors || null,
  };
};

export default api;
