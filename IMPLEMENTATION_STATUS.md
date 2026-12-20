# Mandatory implementation status

This status describes source changes in this working package. It is not a
runtime test report.

## Changes applied

- Added runtime copies of the official model pricing, seed key, gateway config,
  routing evaluation and sample request datasets.
- Added startup loading for model prices.
- Added idempotent seeding of the four official tenants using hashed API keys.
- Added startup loading of model aliases, provider mappings and fallback chains.
- Replaced in-process canned provider responses with HTTP adapters for the two
  official mock-provider processes on ports 9001 and 9002.
- Added connect/request timeouts and retryable upstream error classification.
- Added SSE pass-through parsing with provider-reported stream usage.
- Corrected streaming `x-prism-cache` header values to lowercase.
- Added single-process concurrent budget reservations around in-flight requests.
- Added request audit columns for requested model and `auto` routing tier/reason.
- Expanded the request-log API to return provider, status, cache, fallback,
  latency and routing metadata.
- Persisted rate-limit and budget rejections for authenticated tenants.
- Added local deterministic semantic embeddings as a fallback when Ollama is
  unavailable. Ollama remains preferred when available.
- Added `.env.local` for the React dashboard and replaced the committed
  database password with environment-variable configuration.
- Added project setup, smoke-test, load-test and failover instructions.

## Checks completed in this packaging environment

- Official pack validator passed: 4 priced models, 2 providers, 3 aliases,
  4 seed tenants, 14 sample requests and 20 routing evaluation cases.
- Python syntax compilation passed for the supplied mock-provider, smoke-test,
  load-test and pack-validation scripts.
- The local semantic fallback was checked against the official cache paraphrase
  pair A (cosine similarity approximately 0.9245, above the 0.92 search-key
  threshold); the unrelated two-factor prompt scored approximately 0.5313.
- The official routing classifier logic was independently mirrored against the
  20-case JSONL dataset and classified 20/20 cases correctly. The Java JUnit
  runner still needs to be executed locally.

## Verification still required on the developer machine

The build/test commands could not be completed in this environment because the
Maven wrapper could not download Maven 3.9.16 from Maven Central. No claim is
made that the Java test suite or frontend production build passed.

Run these commands locally and retain their output:

1. `cd gateway; mvn clean test`
2. Start both official mock providers and the gateway.
3. Run the official `smoke_test.py`.
4. Run the official `load_test.py` with the free-tier key and RPM limit 10.
5. Run `mvn -Dtest=RoutingEvaluationRunnerTest test`.
6. Verify live alpha-down / beta-fallback behavior.
7. Verify paraphrase cache hit and unrelated-prompt cache miss.
8. Reconcile client-side load-test request/token/cost totals against
   `/v1/usage/summary` and `/v1/usage/logs`.
9. Run `npm ci && npm run build` in `dashboard`.

## Known scope limitations to close before final submission

- The rate limiter and budget reservations are correct only within one gateway
  process; multi-instance coordination is Stretch, not a Must Have.
- Invalid/unrecognized API keys cannot be associated with a tenant usage row;
  they are returned as 401 but are not currently persisted in the per-tenant
  usage table.
- The seeded budget-demo amount is adjusted in the runtime copy to make the
  required first-success/second-rejected demo possible.
- The dashboard is scoped to the authenticated tenant key; an authenticated
  cross-tenant admin reporting endpoint is not implemented.
