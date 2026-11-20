import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, parseError, qs, request, tokenStore, UNAUTHORIZED_EVENT } from './api';
import { addDays, expiryLabel, formatQuantity, initials, isoDate } from './format';

describe('format', () => {
  it('describes expiry in human terms', () => {
    expect(expiryLabel(-3)).toBe('Expired 3 days ago');
    expect(expiryLabel(-1)).toBe('Expired yesterday');
    expect(expiryLabel(0)).toBe('Expires today');
    expect(expiryLabel(1)).toBe('Expires tomorrow');
    expect(expiryLabel(5)).toBe('5 days left');
    expect(expiryLabel(21)).toBe('3 weeks left');
    expect(expiryLabel(300)).toBe('10 months left');
  });

  it('uses local dates, not UTC', () => {
    const d = new Date(2026, 0, 31, 23, 30);
    expect(isoDate(d)).toBe('2026-01-31');
    expect(addDays('2026-01-31', 1)).toBe('2026-02-01');
    expect(addDays('2026-03-01', -1)).toBe('2026-02-28');
  });

  it('formats quantities without trailing zeros', () => {
    expect(formatQuantity(2, 'KG')).toBe('2 kg');
    expect(formatQuantity(1.5, 'L')).toBe('1.5 L');
    expect(formatQuantity(3, 'UNITS')).toBe('3 pcs');
  });

  it('builds initials', () => {
    expect(initials('Alex Demo')).toBe('AD');
    expect(initials('  sam  ')).toBe('S');
  });
});

describe('api', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    tokenStore.set(null);
  });

  it('builds query strings and skips empty / ALL values', () => {
    expect(qs({ search: 'milk', status: 'ALL', category: undefined, sort: '' })).toBe('?search=milk');
    expect(qs({})).toBe('');
  });

  it('parses RFC 7807 problem details', async () => {
    const res = new Response(JSON.stringify({ detail: 'name: must not be blank', errors: { name: 'must not be blank' } }), { status: 400 });
    const err = await parseError(res);
    expect(err).toBeInstanceOf(ApiError);
    expect(err.message).toBe('name: must not be blank');
    expect(err.fieldErrors).toEqual({ name: 'must not be blank' });
  });

  it('sends auth + time zone headers and signals 401s', async () => {
    tokenStore.set('abc');
    const fetchMock = vi.fn().mockResolvedValue(new Response('{"detail":"expired"}', { status: 401 }));
    vi.stubGlobal('fetch', fetchMock);
    const onUnauthorized = vi.fn();
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);

    await expect(request('GET', '/pantry')).rejects.toMatchObject({ status: 401 });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/pantry');
    expect(init.headers.Authorization).toBe('Bearer abc');
    expect(init.headers['X-Time-Zone']).toBeTruthy();
    expect(onUnauthorized).toHaveBeenCalledOnce();
    window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  });

  it('reports network failures clearly', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(request('GET', '/me')).rejects.toMatchObject({ status: 0 });
  });
});
