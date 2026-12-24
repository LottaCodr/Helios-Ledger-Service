// @vitest-environment jsdom
import React from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { App } from './main';

const page = (items = [], overrides = {}) => ({ items, page: 0, size: 10, totalElements: items.length, totalPages: 1, hasNext: false, ...overrides });
const response = (data, status = 200) => new Response(JSON.stringify(data), { status });
const account = { id: '12345678-1234-1234-1234-123456789abc', ownerReference: 'Operations', currency: 'USD', balanceMinor: 1250, status: 'ACTIVE', createdAt: '2026-01-01T00:00:00Z' };

beforeEach(() => { vi.stubGlobal('fetch', vi.fn()); });
afterEach(() => { cleanup(); vi.unstubAllGlobals(); });

describe('console session', () => {
  it('does not show connected until the token is verified and does not persist it', async () => {
    let resolveCheck;
    fetch.mockImplementationOnce(() => new Promise(resolve => { resolveCheck = resolve; }))
      .mockResolvedValue(response(page([account])));
    const user = userEvent.setup(); render(<App/>);
    await user.type(screen.getByLabelText('Access token'), 'test-token');
    await user.click(screen.getByRole('button', { name: /^connect/i }));
    expect(screen.getByText(/verifying access/i)).toBeTruthy();
    expect(screen.queryByText('Session connected')).toBeNull();
    resolveCheck(response(page()));
    expect(await screen.findByText('Session connected')).toBeTruthy();
    expect(await screen.findByText('Operations')).toBeTruthy();
    expect(fetch.mock.calls[0][0]).toBe('/api/v1/accounts?page=0&size=1');
    expect(fetch.mock.calls[0][1]).toMatchObject({ credentials: 'omit', cache: 'no-store', redirect: 'error' });
    expect(localStorage.getItem('token')).toBeNull();
    expect(sessionStorage.getItem('token')).toBeNull();
    await user.click(screen.getAllByRole('button', { name: 'Disconnect' })[0]);
    expect(screen.getByLabelText('Access token')).toBeTruthy();
    expect(screen.queryByText('Operations')).toBeNull();
  });

  it('shows an authorization error and permits retry', async () => {
    fetch.mockResolvedValueOnce(response({}, 401)).mockResolvedValue(response(page()));
    const user = userEvent.setup(); render(<App/>);
    await user.type(screen.getByLabelText('Access token'), 'bad-token');
    await user.click(screen.getByRole('button', { name: /^connect/i }));
    expect((await screen.findByRole('alert')).textContent).toMatch(/invalid or expired/i);
    expect(screen.queryByText('Session connected')).toBeNull();
    await user.type(screen.getByLabelText('Access token'), 'good-token');
    await user.click(screen.getByRole('button', { name: /^connect/i }));
    expect(await screen.findByText('Session connected')).toBeTruthy();
  });

  it('keeps previous-page navigation available if a later page becomes empty', async () => {
    fetch.mockResolvedValueOnce(response(page())).mockResolvedValueOnce(response(page([account], { hasNext: true, totalElements: 11 })))
      .mockResolvedValueOnce(response(page([], { page: 1, totalElements: 10 })));
    const user = userEvent.setup(); render(<App/>);
    await user.type(screen.getByLabelText('Access token'), 'test-token');
    await user.click(screen.getByRole('button', { name: /^connect/i }));
    await screen.findByText('Operations');
    await user.click(screen.getByRole('button', { name: 'Next page' }));
    expect(await screen.findByText(/this page is empty/i)).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Previous page' }).disabled).toBe(false);
  });
});

describe('invalid backend responses', () => {
  it('does not claim to be connected for a malformed successful response', async () => {
    fetch.mockResolvedValue(response({}));
    const user = userEvent.setup(); render(<App/>);
    await user.type(screen.getByLabelText('Access token'), 'test-token');
    await user.click(screen.getByRole('button', { name: /^connect/i }));
    expect((await screen.findByRole('alert')).textContent).toMatch(/unexpected response/i);
    expect(screen.queryByText('Session connected')).toBeNull();
  });
});
