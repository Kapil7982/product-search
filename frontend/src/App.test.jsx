import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App.jsx';

const product = (id, name, priceCents = 10000, category = 'TOOLS') => ({ id, name, category, priceCents });
const page = (items, { total = items.length, page = 0, size = 20 } = {}) => ({
  items, page, size, total, totalPages: total === 0 ? 0 : Math.ceil(total / size),
});
const json = (body, status = 200) =>
  Promise.resolve(new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }));

/** Parameters of every fetch call made so far. */
const calls = () => fetch.mock.calls.map(([url]) => Object.fromEntries(new URL(url, 'http://x').searchParams));

describe('App', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn());
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('shows results with total and USD prices', async () => {
    fetch.mockImplementation(() => json(page([product('FIX-001', 'Alpha Drill', 10000)], { total: 1 })));
    render(<App />);

    expect(await screen.findByText('Alpha Drill')).toBeInTheDocument();
    expect(screen.getByText('$100.00')).toBeInTheDocument();
    expect(screen.getByTestId('total')).toHaveTextContent('1 product found');
  });

  it('debounces typing into a single request for the final text', async () => {
    fetch.mockImplementation(() => json(page([])));
    const user = userEvent.setup();
    render(<App />);
    await screen.findByText('No products match your search.');
    fetch.mockClear();

    await user.type(screen.getByLabelText('Product name starts with'), 'alpha');

    await waitFor(() => expect(fetch).toHaveBeenCalledTimes(1));
    expect(calls()[0]).toMatchObject({ q: 'alpha', page: '0' });
    // nothing else fires after the debounce window
    await new Promise((r) => setTimeout(r, 400));
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  it('ignores a slow stale response that arrives after a newer one', async () => {
    let releaseSlow;
    fetch.mockImplementation((url) => {
      const q = new URL(url, 'http://x').searchParams.get('q');
      if (q === 'a') {
        // older request: resolves late, and ignores the abort signal on purpose
        return new Promise((resolve) => {
          releaseSlow = () => resolve(new Response(JSON.stringify(page([product('OLD', 'Stale result')]))));
        });
      }
      if (q === 'ab') return json(page([product('NEW', 'Fresh result')]));
      return json(page([]));
    });
    const user = userEvent.setup();
    render(<App />);
    const input = screen.getByLabelText('Product name starts with');

    await user.type(input, 'a');
    await waitFor(() => expect(calls().some((c) => c.q === 'a')).toBe(true));
    await user.type(input, 'b');
    expect(await screen.findByText('Fresh result')).toBeInTheDocument();

    releaseSlow();
    await new Promise((r) => setTimeout(r, 50));
    expect(screen.queryByText('Stale result')).not.toBeInTheDocument();
    expect(screen.getByText('Fresh result')).toBeInTheDocument();
  });

  it('pages with Next and resets to the first page when the category changes', async () => {
    fetch.mockImplementation((url) => {
      const p = Number(new URL(url, 'http://x').searchParams.get('page'));
      return json(page([product(`P${p}`, `Item on page ${p}`)], { total: 45, page: p }));
    });
    const user = userEvent.setup();
    render(<App />);
    await screen.findByText('Item on page 0');

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Item on page 1')).toBeInTheDocument();
    expect(screen.getByText('Page 2 of 3')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Category'), 'OFFICE');
    expect(await screen.findByText('Item on page 0')).toBeInTheDocument();
    expect(calls().at(-1)).toMatchObject({ category: 'OFFICE', page: '0' });
    expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled();
  });

  it('shows the server error message when the API rejects the request', async () => {
    fetch.mockImplementation(() => json({ error: 'category must be one of TOOLS, OFFICE, ELECTRONICS' }, 400));
    render(<App />);

    const alert = await screen.findByRole('alert');
    expect(within(alert).getByText(/category must be one of/)).toBeInTheDocument();
  });
});
