# Autonomous Portfolio Management System

**Yubi Engineering Campus Challenge — Problem 5**

A Java 21, Spring Boot modular monolith with a React and TypeScript operations frontend for client and portfolio management, market data, selected risk assessment, trade suitability and execution, and simulation orchestration.

## Implementation status

- Backend REST APIs with PostgreSQL persistence and Flyway migrations.
- Trade submission with suitability evaluation, compliance persistence, execution, and idempotency.
- Synchronous simulation runs supporting configured durations from 1 to 730 days.
- Eight registered simulation agent types.
- Frontend modules for clients, portfolios, simulations, and risk/compliance.
- Instrument register and authenticated sign-in.
- Overview and Audit Trail frontend workflows remain incomplete.
- No external live market-data provider is connected.

Agent registration does not imply that every assigned business workflow is complete. See the simulation scope below.

## Technology stack

- Java 21, Spring Boot 3.5.16, Maven Wrapper
- Spring Data JPA, Hibernate, PostgreSQL 16, Flyway
- Spring Web, Validation, Security, Actuator
- React 19, TypeScript, Vite, Tailwind CSS
- Axios, Recharts, Lucide React
- JUnit 5, Mockito, Spring Boot Test, Testcontainers
- Docker and Docker Compose

## Backend architecture

The application is a modular monolith.

| Module | Responsibility |
|---|---|
| Client | Client records, investment profiles, restrictions |
| Portfolio | Portfolios and holdings |
| Instrument | Financial instrument reference data |
| Market | Stored quotes and quote history |
| Risk | Portfolio valuation and selected exposure metrics |
| Compliance | Suitability, restrictions, compliance decisions |
| Trading | Trade submission, orders, execution |
| Agent | Agent registration and execution history |
| Simulation | Simulation lifecycle and day orchestration |
| Common / Config | Shared API handling and configuration |

## Frontend

The React application provides:
- Authenticated sign-in using backend credentials.
- Instrument register and environment snapshot.
- Client management.
- Portfolio management.
- Simulation controls and run views.
- Risk assessment and compliance decision views with paginated lists.

The overview currently displays live instrument data, not consolidated portfolio or risk KPIs. The Audit Trail navigation is a placeholder, not a complete audit interface.

## REST API

All application routes use `/api/v1`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/clients` | Create a client |
| GET | `/clients/{clientId}` | Retrieve a client |
| PATCH | `/clients/{clientId}/display-name` | Update client display name |
| PATCH | `/clients/{clientId}/status` | Change client status |
| POST | `/portfolios` | Create a portfolio |
| GET | `/portfolios/{portfolioId}` | Retrieve a portfolio |
| GET | `/portfolios/client/{clientId}` | Retrieve client portfolios |
| POST | `/instruments` | Create an instrument |
| GET | `/instruments/{instrumentCode}` | Retrieve an instrument |
| GET | `/instruments` | List active instruments |
| POST | `/market/quotes` | Record a market quote |
| GET | `/market/quotes/{instrumentCode}/latest` | Retrieve latest quote |
| GET | `/market/quotes/{instrumentCode}/history` | Retrieve quote history |
| POST | `/trades` | Submit a trade |
| POST | `/simulations` | Create and execute a simulation |
| GET | `/simulations/{simulationRunId}` | Retrieve a simulation |
| GET | `/simulations` | List simulation runs |
| GET | `/risk/assessments` | Paginated risk assessments |
| GET | `/compliance/decisions` | Paginated compliance decisions |

Risk and compliance list endpoints accept `page` and `size` parameters. Maximum page size is 100.

### Trade submission

`POST /api/v1/trades` requires an `Idempotency-Key` header (nonblank, maximum 128 characters).

The workflow validates the request, locks the target portfolio pessimistically, checks idempotency and its request fingerprint, validates client/portfolio/instrument/quote/limit price, evaluates suitability, and persists the compliance decision. Approved proposals proceed to execution and update cash and holdings. Rejected proposals are not executed.

An identical retry returns the existing result. Reusing the key with a different request is rejected.

## Simulation and agent scope

The simulation coordinator invokes these agent types sequentially for each simulated day:

1. `CLIENT_PROFILING`
2. `MARKET_INTELLIGENCE`
3. `ALLOCATION`
4. `RISK`
5. `COMPLIANCE_SUITABILITY`
6. `EXECUTION`
7. `REBALANCING`
8. `MONITORING_AUDIT`

Current handler scope:
- Client profiling processes active client accounts.
- Market intelligence checks active instruments with available stored quotes; it does not ingest external live prices.
- Allocation validates portfolio valuation; it does not calculate or apply target allocations.
- Risk assesses selected cash, issuer, and sector exposures.
- Monitoring/audit checks preceding agent executions for the simulated day.
- Simulation compliance suitability, execution, and rebalancing handlers are registered but do not perform substantive processing.

The separate trade submission workflow implements compliance evaluation and approved trade execution. This is distinct from the incomplete simulation handlers.

A five-day run was verified against 50 clients and 50 portfolios, producing 40 successful agent execution records. A complete 730-day run has not been verified.

## Risk assessment scope

Implemented measures:
- Cash liquidity percentage.
- Largest issuer exposure percentage.
- Largest sector exposure percentage.

These are compared with configured profile limits. This is not a comprehensive market-risk model; Value at Risk, volatility, Sharpe ratio, and full duration analysis are not claimed as implemented.

## Database

PostgreSQL is the primary persistence store. Flyway migrations V1–V8 are under:

`src/backend/src/main/resources/db/migration/`

## Prerequisites

- Java 21
- Docker Desktop with Docker Compose
- Git

The Maven Wrapper is included in `src/backend`.

## Run with Docker Compose

From the repository root:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs --tail=100 application
```

Services:
- Backend: http://localhost:8080
- PostgreSQL: localhost:5433

Check health:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

A healthy application returns `status: UP`.

Stop services:

```powershell
docker compose down
```

The database volume is retained. `docker compose down -v` deletes the volume and stored database data.

The local Compose development credentials are configured as `user` / `password`. Change these before any non-local deployment.

## Run the frontend

In a separate terminal:

```powershell
Set-Location .\src\frontend
npm install
npm run dev
```

Vite serves the frontend at http://localhost:5173 and proxies API requests to the backend at port 8080.

## Run the backend locally

Start PostgreSQL from the repository root:

```powershell
docker compose up -d database
```

Then start the backend:

```powershell
Set-Location .\src\backend
.\mvnw.cmd spring-boot:run
```

Do not start a second backend while the Docker application is already using port 8080.

## Verification

From `src/backend`:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean package
```

The latest complete Maven test run reported **564 tests, zero failures, zero errors, and zero skipped tests**.

Frontend checks from `src/frontend`:

```powershell
npm run lint
npm run build
```

Both lint and production build passed in the recorded verification.

## Known limitations

- Simulation compliance, execution, and rebalancing handlers are incomplete.
- Allocation does not perform actual asset allocation.
- Risk coverage is limited to selected exposure and liquidity metrics.
- No external live market-data provider is integrated.
- Simulation execution is synchronous; pause/resume is not implemented.
- The demonstration universe is limited. The 50 clients share a conservative, capital-preservation profile and 730-day horizon.
- Only a five-day simulation has been verified.
- No dedicated throughput, latency, or large-scale load benchmark is claimed.

See [SUBMISSION.md](SUBMISSION.md) for the concise solution description, verification evidence, and implementation limitations.
