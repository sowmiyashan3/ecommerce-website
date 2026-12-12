// Used only by `npm start` (local development). Sends /api/<service>/* to the
// service running on your machine, so the browser sees one origin like it does
// behind the ALB in production. Not part of the production build.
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
        target: `http://localhost:${port}`, // the full /api/... path is kept
        changeOrigin: true,
      })
    );
  });
};
