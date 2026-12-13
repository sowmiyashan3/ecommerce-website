import api, { refreshAccessToken } from './api';

// The response interceptor we added (index 0 = the only one).
const onResponse = api.interceptors.response.handlers[0].fulfilled;

test('an HTML page instead of JSON counts as "server unavailable"', async () => {
  const htmlReply = {
    status: 200,
    headers: { 'content-type': 'text/html' },
    data: '<!doctype html><html>...</html>',
    config: { url: '/api/products/categories' },
  };
  await expect(onResponse(htmlReply)).rejects.toMatchObject({ response: { status: 503 } });
});

test('a normal JSON reply passes through untouched', () => {
  const jsonReply = { status: 200, headers: { 'content-type': 'application/json' }, data: [{ id: 1 }], config: {} };
  expect(onResponse(jsonReply)).toBe(jsonReply);
});

test('refreshAccessToken is exported for the auth flow', () => {
  expect(typeof refreshAccessToken).toBe('function');
});
