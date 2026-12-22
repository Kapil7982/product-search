# Product search

A small Spring Boot search API and a React search page. They implement the **search requirements** of the Greenfield product search spec.
Login, admin features and deployment are out of scope.

| Part | Stack |
|---|---|
| `backend/` | Java 21, Spring Boot 3.4, JdbcTemplate, H2 (in-memory) |
| `frontend/` | React 19, Vite, Bootstrap 5, Vitest + Testing Library |

## Run it

Prerequisites: JDK 21, Maven 3.9+, Node.js 20+. The commands work in PowerShell, cmd and bash.

Terminal 1, the API on http://localhost:8085 (it seeds 50,007 products at startup, about 2 s):

```sh
cd backend
mvn spring-boot:run
```

Terminal 2, the UI on http://localhost:5173:

```sh
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The UI calls relative `/api` URLs, and the Vite dev server proxies them to the API.

If port 8085 is busy, run the API on another port and point the proxy at it:

```powershell
# PowerShell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8090"
$env:API_URL="http://localhost:8090"; npm run dev
```
```sh
# bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8090
API_URL=http://localhost:8090 npm run dev
```

## Run the tests

```sh
cd backend;  mvn test      # 37 tests: unit (validation/normalization) + API tests on the full seed
cd frontend; npm test      # 5 tests: rendering, debounce, stale responses, paging, errors
```

## API

`GET /api/products/search?q=alpha&category=TOOLS&page=0&size=2`

```json
{
  "items": [
    {"id":"FIX-001","name":"Alpha Drill","category":"TOOLS","priceCents":10000},
    {"id":"FIX-002","name":"Alpha Drill","category":"TOOLS","priceCents":12000}
  ],
  "page":0,"size":2,"total":3,"totalPages":2
}
```

| Param | Default | Rules |
|---|---|---|
| `q` | empty | Trimmed and lower-cased (`Locale.ROOT`), max 80 chars. It is a **literal prefix** match on the name: `%`, `_`, `.*` and `+` are plain characters, never patterns. Blank matches all products. |
| `category` | all | `TOOLS`, `OFFICE` or `ELECTRONICS` (exact, case-sensitive) |
| `page` | 0 | 0–1000 |
| `size` | 20 | 1–100 |

Any invalid value, including a non-numeric `page` or `size`, returns `400 {"error": "..."}`.
Only active products are ever returned. Results are sorted by name, then id, so the order is stable.
`total` is the exact match count, and `totalPages = ceil(total / size)`, or 0 when nothing matches.
A valid page past the end returns no items, with the real `total`.

## Design notes

- **Data.** The API seeds the spec's dataset (7 named fixtures + 50,000 generated items, every 17th item inactive) into in-memory H2 on startup. This lets you run the project with no Docker or database setup.
  The spec uses MongoDB. The query shape is the same: an equality filter on `active` and `category`, a prefix range on the normalized name, a sort and a limit.
- **Queries.** The SQL is written out by hand in `ProductRepository`. Filtering, sorting, `LIMIT/OFFSET` and `COUNT` all run in the database, so nothing is loaded into Java and filtered there.
  The user's text is bound as a parameter. LIKE wildcards in it are escaped, so it can't change the query.
- **Indexes.** `(active, name_key, id)` and `(active, category, name_key, id)` match the two query shapes and the `ORDER BY name_key, id`.
  A test checks with `EXPLAIN` that the database uses them.
- **Validation** lives in `SearchQuery.parse`, a pure function. It is easy to unit-test, and every kind of bad input gets the same 400.
- **UI request lifecycle.** Typing is debounced (300 ms). Each new search aborts the previous request, and a response that arrives after its request was replaced is ignored, so a slow old response can't overwrite newer results.
  Changing the query or category resets to page 0. Paging happens on the server; the UI never fetches everything.

### Trade-offs / not done
- Exact counts cost an extra `COUNT(*)` per request. That is fine for 50k rows. On much larger data I'd consider capped or estimated counts, or keyset ("search after") paging instead of deep `OFFSET`. Page depth is already capped at 1000 by the spec.
- Data is in memory and is reset on every restart.
- No browser end-to-end (Playwright) tests. The UI behaviour is covered by component tests with a mocked `fetch`.
