// Only for npm start, sends /api/<service> to the local service
const { createProxyMiddleware } = require('http-proxy-middleware');

const services = {
  '/api/auth': 8081,
  '/api/users': 8082,
  '/api/products': 8083,
  '/api/cart': 8084,
  '/api/orders': 8085,
  '/api/payments': 8086,
  '/api/chat': 8087,
};

module.exports = function setupProxy(app) {
  Object.entries(services).forEach(([path, port]) => {
    app.use(
      path,
      createProxyMiddleware({
        target: `http://localhost:${port}`, // keeps the full /api path
        changeOrigin: true,
      })
    );
  });
};
