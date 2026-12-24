import { test } from 'node:test';
import { strict as assert } from 'node:assert';
import { formatMoney, formatDate, isSafeTokenOrigin } from './api.js';
import { parse, parseNumberAndBigInt } from 'lossless-json';
test('formats large amounts without losing precision', () => {
  const data = parse('{"amountMinor":9223372036854775807}', null, parseNumberAndBigInt);
  assert.equal(formatMoney(data.amountMinor, 'USD'), 'USD 92,233,720,368,547,758.07');
});
test('handles currency minor units and negative amounts', () => {
  assert.equal(formatMoney(123, 'JPY'), 'JPY 123');
  assert.equal(formatMoney(-5, 'USD'), '−USD 0.05');
  assert.equal(formatMoney(1234, 'KWD'), 'KWD 1.234');
});
test('handles missing dates', () => assert.equal(formatDate(null), '—'));

test('API sends the token only to the relative ledger endpoint and preserves large integers', async () => {
  const { get } = await import('./api.js');
  const original = globalThis.fetch;
  try {
    globalThis.fetch = async (url, options) => {
      assert.equal(url, '/api/v1/accounts?page=0');
      assert.equal(options.headers.Authorization, 'Bearer test-token');
      return new Response('{"balanceMinor":9223372036854775807}', { status: 200 });
    };
    const result = await get('/accounts?page=0', 'test-token');
    assert.equal(result.balanceMinor, 9223372036854775807n);
  } finally { globalThis.fetch = original; }
});

test('API presents permission errors without exposing response details', async () => {
  const { get } = await import('./api.js');
  const original = globalThis.fetch;
  try {
    globalThis.fetch = async () => new Response('{}', { status: 403 });
    await assert.rejects(get('/accounts', 'test-token'), /does not have permission/);
  } finally { globalThis.fetch = original; }
});

test('only accepts HTTPS or loopback HTTP for bearer token entry', () => {
  assert.equal(isSafeTokenOrigin({ protocol: 'https:', hostname: 'example.com' }), true);
  assert.equal(isSafeTokenOrigin({ protocol: 'http:', hostname: 'localhost' }), true);
  assert.equal(isSafeTokenOrigin({ protocol: 'http:', hostname: '127.0.0.1' }), true);
  assert.equal(isSafeTokenOrigin({ protocol: 'http:', hostname: 'example.com' }), false);
  assert.equal(isSafeTokenOrigin({ protocol: 'file:', hostname: '' }), false);
});
