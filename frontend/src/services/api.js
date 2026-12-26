import axios from 'axios';

const configuredBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();
const API_BASE_URL = (configuredBaseUrl || 'http://localhost:8080/api').replace(/\/+$/, '');

if (import.meta.env.PROD && !configuredBaseUrl) {
  console.error(
    '[ReLink API] VITE_API_BASE_URL is not set in production. Falling back to http://localhost:8080/api, which will fail for deployed users.'
  );
}

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json'
  }
});

// Automatically attach JWT token to protected API requests
api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('relinkToken');

  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }

  return config;
});

// Log API and network errors with diagnostic context
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const method = error.config?.method?.toUpperCase() || 'REQUEST';
    const url = `${error.config?.baseURL || ''}${error.config?.url || ''}`;

    if (error.response) {
      console.error(`[ReLink API] ${method} ${url} failed with HTTP ${error.response.status}:`, error.response.data);
    } else if (error.request) {
      console.error(`[ReLink API] ${method} ${url} received no response (network or CORS error):`, error.message);
    } else {
      console.error(`[ReLink API] ${method} ${url} setup error:`, error.message);
    }

    return Promise.reject(error);
  }
);

/**
 * Extracts a user-friendly error message from an Axios error while distinguishing
 * network/CORS failures, validation field errors, and backend error payloads.
 */
export function getApiErrorMessage(err, fallbackMessage) {
  if (!err.response) {
    return 'Unable to reach the server. Please check your connection or try again later.';
  }

  const data = err.response.data;
  if (data?.details && typeof data.details === 'object') {
    const fieldMessages = Object.values(data.details).filter(Boolean);
    if (fieldMessages.length > 0) {
      return fieldMessages.join(' ');
    }
  }

  return data?.message || err.message || fallbackMessage;
}

export default api;
