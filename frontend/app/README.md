# Thanga-mart frontend

```bash
npm install
npm start        # dev server on http://localhost:3000; /api/* is proxied to the backend services
npm test         # unit tests
npm run build    # production build in build/
```

Settings (see `.env.example`):

* `REACT_APP_API_URL` - base URL of the API load balancer for production builds,
  e.g. `https://internal.thangamart.co.in`. Leave empty for local development.
* `REACT_APP_CURRENCY` / `REACT_APP_LOCALE` - how prices are shown (default INR / en-IN).

Product images come from the API (`primaryImage`, `imageUrls`). Sample placeholder images
live in `public/images/products/`; replace them with real photos (for example in S3 +
CloudFront) and update the product's image URLs.
