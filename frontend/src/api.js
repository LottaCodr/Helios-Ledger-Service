import { parse, parseNumberAndBigInt } from 'lossless-json';

export async function get(path, token, signal) {
  const response = await fetch(`/api/v1${path}`, { headers: { Authorization: `Bearer ${token}`, Accept: 'application/json' }, cache: 'no-store', credentials: 'omit', redirect: 'error', signal });
  const text = await response.text();
  let body;
  try { body = text ? parse(text, null, parseNumberAndBigInt) : null; } catch { body = null; }
  if (!response.ok) {
    const message = response.status === 401 ? 'Your access token is invalid or expired. Connect with a valid token.' : response.status === 403 ? 'This token does not have permission to view this resource.' : body?.detail || `Request failed (${response.status}). Please try again.`;
    throw new Error(message);
  }
  if (body === null) throw new Error('The server returned an unexpected response.');
  return body;
}

export function formatMoney(minor, currency) {
  if (minor === null || minor === undefined || !currency) return '—';
  try {
    const units = BigInt(minor);
    const digits = new Intl.NumberFormat('en', { style: 'currency', currency }).resolvedOptions().maximumFractionDigits;
    const scale = 10n ** BigInt(digits);
    const negative = units < 0n;
    const absolute = negative ? -units : units;
    const whole = (absolute / scale).toLocaleString('en-US');
    const fraction = digits ? `.${(absolute % scale).toString().padStart(digits, '0')}` : '';
    return `${negative ? '−' : ''}${currency} ${whole}${fraction}`;
  } catch { return 'Amount unavailable'; }
}

export function formatDate(value) {
  if (!value || Number.isNaN(Date.parse(value))) return '—';
  return new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'UTC', hourCycle: 'h23' }).format(new Date(value)) + ' UTC';
}
export const shortId = (value) => value ? `${value.slice(0, 8)}…${value.slice(-4)}` : '—';

// HTTP is permitted only for loopback development; all other hosts need HTTPS.
export function isSafeTokenOrigin(location) {
  return location.protocol === 'https:' ||
    (location.protocol === 'http:' && ['localhost', '127.0.0.1', '[::1]'].includes(location.hostname));
}
