# Prism – LLM Gateway and Semantic Cache

This repository contains the Prism Spring Boot gateway, React operations dashboard,
and the official Airtribe capstone pack.

## Architecture

- `gateway/` – Java 21 / Spring Boot HTTP gateway, MySQL persistence and Flyway migrations.
- `dashboard/` – React + Vite operations console.
- `official-pack/prism-capstone-main/` – official problem statement, sample data,
  mock providers, smoke test, load test and evaluation documentation.
- `gateway/src/main/resources/data/` – runtime copies of official pricing, seed
  tenant and gateway configuration files.

The gateway exposes an OpenAI-compatible `POST /v1/chat/completions` endpoint.
It resolves `fast` and `smart` aliases, routes to two external mock providers,
streams SSE chunks through to the client, retries transient failures, and falls
back to the second provider. The `auto` alias uses the prompt complexity
classifier and stores the requested alias plus routing decision in usage records.

## Prerequisites

- Java 21
- Maven 3.9+
- MySQL 8+
- Node.js 20+
- Python 3.9+ (only for the supplied mock-provider and verification scripts)

## 1. Create the database

```sql
CREATE DATABASE prism CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Flyway creates and upgrades the tables when the gateway starts.

## 2. Start both official mock providers

You can start both providers in separate PowerShell windows with:

```powershell
.\scripts\start-mock-providers.ps1
```

Or open two PowerShell terminals manually.

Terminal 1:

```powershell
cd official-pack\prism-capstone-main\scripts
python .\mock_provider.py --port 9001 --name alpha
```

Terminal 2:

```powershell
cd official-pack\prism-capstone-main\scripts
python .\mock_provider.py --port 9002 --name beta
```

Provider health checks:

```powershell
Invoke-RestMethod http://localhost:9001/health
Invoke-RestMethod http://localhost:9002/health
```

## 3. Start the Spring Boot gateway

In a third PowerShell terminal, from the repository root:

```powershell
$env:PRISM_DB_URL = "jdbc:mysql://localhost:3306/prism"
$env:PRISM_DB_USERNAME = "root"
$env:PRISM_DB_PASSWORD = "YOUR_MYSQL_PASSWORD"

cd gateway
mvn spring-boot:run
```

Alternatively, use `.\mvnw.cmd spring-boot:run` if the Maven wrapper
distribution is available.

On startup the gateway:
- Loads `data/model_pricing.json`.
- Loads `data/gateway_config.sample.json` to configure aliases and fallback chains.
- Seeds the four official tenants from `data/seed_keys.json` if their hashed keys
  do not already exist.
- Applies Flyway migrations.

Health check:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

## 4. Start the React dashboard

Copy the example environment file:

```powershell
cd dashboard
Copy-Item .env.example .env.local
npm install
npm run dev
```

Open `http://localhost:5173`.

The sample key is for local demonstration only. A Vite environment variable is
bundled into browser code and must never contain a production secret.

## Seeded demo keys

| Team | Demo key | Budget | RPM | Allowed models |
|---|---|---:|---:|---|
| search | `prism-sk-search-1a2b3c` | $50 | 60 | fast |
| research | `prism-sk-research-4d5e6f` | $500 | 300 | fast, smart, auto |
| free-tier | `prism-sk-free-7g8h9i` | $5 | 10 | fast |
| budget-demo | `prism-sk-budget-demo-0j1k2l` | $0.00004 | 60 | fast |

The runtime `budget-demo` amount is adjusted from the starter value so one
canned mock completion can succeed and the next request is rejected. The
official source seed file remains unchanged in the official pack.

## 5. Run the mandatory verification

Run from the official pack scripts directory.

Smoke test:

```powershell
python .\smoke_test.py --url http://localhost:8080 --key prism-sk-search-1a2b3c --model fast
```

Concurrent RPM and accounting test:

```powershell
python .\load_test.py --url http://localhost:8080 --key prism-sk-free-7g8h9i --model fast --requests 30 --concurrency 10 --rpm-limit 10
```

Routing evaluation:

```powershell
cd ..\..\..\gateway
mvn -Dtest=RoutingEvaluationRunnerTest test
```

The test prints per-case expected and actual tiers, classifier accuracy,
length-baseline accuracy, short-hard accuracy and long-trivial accuracy.

## 6. Demonstrate provider failover

Send alpha down:

```powershell
Invoke-RestMethod -Method Post `
  -Uri http://localhost:9001/admin/config `
  -ContentType "application/json" `
  -Body '{"mode":"down"}'
```

Send a request using the `fast` alias. It should be served by beta and return
`x-prism-fallback: true`.

Restore alpha:

```powershell
Invoke-RestMethod -Method Post `
  -Uri http://localhost:9001/admin/config `
  -ContentType "application/json" `
  -Body '{"mode":"ok"}'
```

## API

- `POST /v1/chat/completions`
- `GET /v1/usage/summary` – authenticated key's current-month summary.
- `GET /v1/usage/logs` – authenticated key's recent request records.
- `GET /actuator/health`

Every non-streaming completion includes:
- `x-prism-provider`
- `x-prism-cache` (`hit` or `miss`)
- `x-prism-fallback` (`true` or `false`)
- `x-prism-cost-usd`

Streaming responses include provider, cache and fallback headers. Streaming
cost is calculated from upstream-reported usage and persisted in usage records.

## Security notes

- Database credentials are supplied through environment variables; never commit
  `.env.local`, passwords, provider credentials or real API keys.
- Seed keys are intentionally public demo credentials and must not be reused in
  production.
- The rate limiter and budget reservations are single-instance in-memory
  coordination mechanisms. For multiple gateway instances, use a shared
  transactional store such as Redis or MySQL.
- The semantic cache is scoped by virtual key and model.

## Run with Docker Compose

### Prerequisites
- Docker Desktop
- Docker Compose

### Configure environment
Copy .env.example to .env and configure PRISM_DB_PASSWORD and PRISM_ADMIN_TOKEN. Never commit .env.

### Build and start
``powershell
docker compose up --build -d
docker compose ps
``

### Access Prism
- Dashboard: http://localhost:5173
- Gateway: http://localhost:8080
- Provider Alpha: http://localhost:9001
- Provider Beta: http://localhost:9002
- MySQL: localhost:3307

### Verify health
``powershell
Invoke-RestMethod http://localhost:8080/actuator/health
``

### Logs and shutdown
``powershell
docker compose logs -f gateway
docker compose down
``

Use docker compose down -v only when you intend to delete the persisted MySQL data.


## Capstone Submission

This repository contains the completed Prism LLM Gateway and Semantic Cache capstone project.
