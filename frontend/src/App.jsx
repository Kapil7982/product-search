import { useEffect, useState } from 'react';
import { CATEGORIES, formatPrice, searchProducts } from './api.js';
import { useDebouncedValue } from './useDebouncedValue.js';

export const PAGE_SIZE = 20;
export const DEBOUNCE_MS = 300;
const MAX_QUERY_LENGTH = 80;

export default function App() {
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(0);
  const [state, setState] = useState({ status: 'loading', data: null, error: null });

  const debouncedQuery = useDebouncedValue(query, DEBOUNCE_MS);

  // New search terms always start from the first page.
  useEffect(() => {
    setPage(0);
  }, [debouncedQuery, category]);

  useEffect(() => {
    // Each run aborts the previous request; a response that arrives after its request was
    // superseded is ignored, so an old slow response can never overwrite newer results.
    const controller = new AbortController();
    setState((s) => ({ ...s, status: 'loading', error: null }));

    searchProducts({ q: debouncedQuery, category, page, size: PAGE_SIZE }, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setState({ status: 'success', data, error: null });
      })
      .catch((err) => {
        if (!controller.signal.aborted) setState({ status: 'error', data: null, error: err.message });
      });

    return () => controller.abort();
  }, [debouncedQuery, category, page]);

  const { status, data, error } = state;
  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;

  return (
    <main className="container py-4" style={{ maxWidth: 960 }}>
      <h1 className="h3 mb-4">Product search</h1>

      <form className="row g-3 mb-3" role="search" onSubmit={(e) => e.preventDefault()}>
        <div className="col-12 col-md-8">
          <label htmlFor="q" className="form-label">Product name starts with</label>
          <input
            id="q"
            type="search"
            className="form-control"
            placeholder="e.g. alpha"
            maxLength={MAX_QUERY_LENGTH}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            autoFocus
          />
        </div>
        <div className="col-12 col-md-4">
          <label htmlFor="category" className="form-label">Category</label>
          <select
            id="category"
            className="form-select"
            value={category}
            onChange={(e) => setCategory(e.target.value)}
          >
            <option value="">All categories</option>
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>{c.charAt(0) + c.slice(1).toLowerCase()}</option>
            ))}
          </select>
        </div>
      </form>

      <div aria-live="polite" className="mb-2 d-flex align-items-center gap-2" style={{ minHeight: 24 }}>
        {status === 'loading' && (
          <>
            <span className="spinner-border spinner-border-sm" aria-hidden="true" />
            <span>Searching…</span>
          </>
        )}
        {status === 'success' && (
          <span data-testid="total">
            {data.total.toLocaleString('en-US')} {data.total === 1 ? 'product' : 'products'} found
          </span>
        )}
      </div>

      {status === 'error' && (
        <div className="alert alert-danger" role="alert">{error}</div>
      )}

      {status === 'success' && items.length === 0 && (
        <div className="alert alert-secondary">No products match your search.</div>
      )}

      {items.length > 0 && (
        <div className="table-responsive">
          <table className="table table-striped align-middle">
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Name</th>
                <th scope="col">Category</th>
                <th scope="col" className="text-end">Price</th>
              </tr>
            </thead>
            <tbody>
              {items.map((p) => (
                <tr key={p.id}>
                  <td><code>{p.id}</code></td>
                  <td>{p.name}</td>
                  <td>{p.category}</td>
                  <td className="text-end">{formatPrice(p.priceCents)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {totalPages > 0 && (
        <nav aria-label="Search results pages" className="d-flex align-items-center gap-3">
          <button
            type="button"
            className="btn btn-outline-primary"
            onClick={() => setPage((p) => p - 1)}
            disabled={page === 0 || status === 'loading'}
          >
            Previous
          </button>
          <span>Page {page + 1} of {totalPages.toLocaleString('en-US')}</span>
          <button
            type="button"
            className="btn btn-outline-primary"
            onClick={() => setPage((p) => p + 1)}
            disabled={page + 1 >= totalPages || status === 'loading'}
          >
            Next
          </button>
        </nav>
      )}
    </main>
  );
}
