import axios from 'axios';

/**
 * Where the API lives.
 *  - Local dev: leave REACT_APP_API_URL empty. `npm start` proxies /api/* to the
 *    services on localhost (see src/setupProxy.js).
 *  - Production: set REACT_APP_API_URL at build time, e.g. https://internal.thangamart.co.in
 *    (the ALB that routes /api/auth, /api/products, ... to each ECS service).
 */
export const API_BASE_URL = (process.env.REACT_APP_API_URL || '').replace(/\/$/, '');

/**
 * The access token is kept in memory only (not localStorage), so a malicious script
 * cannot steal a long-lived login. The refresh token lives in an HttpOnly cookie
 * that only the auth service can read; on page load we call /api/auth/refresh to
 * get a fresh access token.
 */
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

/**
 * A real API reply is JSON. If we get an HTML page instead, the request never
 * reached the backend: the web server answered with the React app's index.html
 * (e.g. the backend isn't deployed yet). Treat that as "service unavailable"
 * instead of handing a string of HTML to code that expects an object or array.
 */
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
