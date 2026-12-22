export const CATEGORIES = ['TOOLS', 'OFFICE', 'ELECTRONICS'];

/** Calls the search API. Throws an Error carrying the server's message on non-2xx responses. */
export async function searchProducts({ q, category, page, size }, signal) {
  const params = new URLSearchParams({ q, page: String(page), size: String(size) });
  if (category) params.set('category', category);

  const res = await fetch(`/api/products/search?${params}`, { signal });
  if (!res.ok) {
    let message = `Search failed (HTTP ${res.status})`;
    try {
      const body = await res.json();
      if (body?.error) message = body.error;
    } catch {
      // non-JSON error body: keep the generic message
    }
    throw new Error(message);
  }
  return res.json();
}

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
export const formatPrice = (cents) => usd.format(cents / 100);
