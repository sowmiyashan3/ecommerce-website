// CloudFront Function, runs at the edge before the S3 lookup (viewer request).
// React Router pages like /product/12 or /cart aren't files in the bucket, so
// send index.html for any path whose last part has no dot, and let React show
// the right page. Real files (/static/js/main.3f2a1c.js, /favicon.ico) pass
// through untouched. /api/* never comes here: it goes to the load balancer.
function handler(event) {
  var request = event.request;
  var last = request.uri.split('/').pop();
  if (last.indexOf('.') === -1) {
    request.uri = '/index.html';
  }
  return request;
}
