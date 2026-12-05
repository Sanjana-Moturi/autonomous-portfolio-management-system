# Autonomous Portfolio Management System

**Yubi Engineering Campus Challenge - Problem 5**

A Java 21 and Spring Boot modular-monolith backend for client and portfolio management, market data, portfolio valuation, selected risk assessment, trade suitability, trade execution, and multi-day simulation orchestration.

## Current implementation status

- Backend: REST APIs and PostgreSQL persistence.
- Trading: trade submission, suitability evaluation, compliance decision persistence, execution, and idempotency.
- Simulation: synchronous simulation runs supporting 1-730 days.
- Agent orchestration: eight registered agent types.
- Frontend: not implemented.
- External live market-data integration: not implemented.

An agent being registered does not mean every business workflow assigned to that agent is complete. See the agent implementation scope below.

## Technology stack

- Java 21
- Spring Boot 3.5.16
- Maven Wrapper
- Spring Data JPA and Hibernate
- PostgreSQL 16
- Flyway database migrations
- Spring Web, Validation, and Security
- Spring Boot Actuator
- JUnit 5, Mockito, Spring Boot Test, and Testcontainers
- Docker and Docker Compose

## Architecture and modules

The application is structured as a modular monolith.

| Module | Responsibility |
|---|---|
| Client | Client records, investment profiles, and restrictions |
| Portfolio | Portfolio records, holdings, and portfolio data |
| Instrument | Financial instrument reference data |
| Market | Stored market quotes and quote history |
| Risk | Portfolio valuation, exposure calculations, and selected risk metrics |
| Compliance | Trade suitability, restriction evaluation, and compliance decisions |
| Trading | Trade submission, order, and execution persistence |
| Agent | Agent registration, execution orchestration, and execution history |
| Simulation | Simulation run lifecycle and day-by-day orchestration |
| Common / Config | Shared API handling and application configuration |

## REST API

All application API routes use the `/api/v1` prefix.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/clients` | Create a client |
| GET | `/clients/{clientId}` | Retrieve a client |
| PATCH | `/clients/{clientId}/display-name` | Update client display name |
| PATCH | `/clients/{clientId}/status` | Change client status |
| POST | `/portfolios` | Create a portfolio |
| GET | `/portfolios/{portfolioId}` | Retrieve a portfolio |
| GET | `/portfolios/client/{clientId}` | Retrieve portfolios for a client |
| POST | `/instruments` | Create an instrument |
| GET | `/instruments/{instrumentCode}` | Retrieve an instrument |
| GET | `/instruments` | List active instruments |
| POST | `/market/quotes` | Record a market quote |
| GET | `/market/quotes/{instrumentCode}/latest` | Retrieve the latest quote |
| GET | `/market/quotes/{instrumentCode}/history` | Retrieve quote history |
| POST | `/trades` | Submit a trade proposal for compliance evaluation and execution |
| POST | `/simulations` | Create and synchronously execute a simulation |
| GET | `/simulations/{simulationRunId}` | Retrieve a simulation run |
| GET | `/simulations` | List simulation runs, optionally filtered by status |

The table lists paths relative to `/api/v1`.

### Trade submission

`POST /api/v1/trades` requires an `Idempotency-Key` request header. The key must be nonblank and no longer than 128 characters.

Example request body:

```json
{
  "portfolioId": "00000000-0000-0000-0000-000000000001",
  "instrumentId": "00000000-0000-0000-0000-000000000002",
  "side": "BUY",
  "quantity": 10,
  "limitPrice": 1002
}

```

The identifiers and prices above are illustrative, not pre-seeded credentials or guaranteed records.

The trade workflow validates the portfolio, client, instrument, market quote, and limit price; evaluates suitability and client restrictions; and persists the compliance decision. Approved proposals proceed through the trade execution workflow. Rejected proposals are recorded without execution.

The service uses a pessimistic portfolio lock and an idempotency fingerprint. Repeating an identical request with the same key returns the existing result; reusing the key for a different request is rejected.
## Simulation

POST /api/v1/simulations accepts a start date, a duration from 1 to 730 days, and a random seed.

Example request:

```json
{
  "startDate": "2026-12-05",
  "totalDays": 5,
  "randomSeed": 42
}
```

The example illustrates the request shape. The simulation executes synchronously and returns the resulting simulation-run response.

Simulation runs can be retrieved by ID or listed with pagination and an optional status filter.
## Agent orchestration

The simulation coordinator invokes the eight agent types in sequence for each simulated day:
1. CLIENT_PROFILING
2. MARKET_INTELLIGENCE
3. ALLOCATION
4. RISK
5. COMPLIANCE_SUITABILITY
6. EXECUTION
7. REBALANCING
8. MONITORING_AUDIT
Current implementation scope:
- Client profiling: processes active client accounts.
- Market intelligence: counts active instruments with available market data; it does not ingest live external prices.
- Allocation: values active portfolios and validates valuation currency and nonnegative value. It does not calculate or apply target asset allocations.
- Risk: performs portfolio assessments using the implemented cash, issuer, and sector exposure metrics.
- Monitoring and audit: checks the preceding agent executions for the simulated day.
- Compliance suitability, execution, and rebalancing: handlers are registered but currently do not perform substantive simulation processing.
The separate trade submission workflow does perform compliance evaluation and approved trade execution. This does not mean the corresponding simulation agent handlers are complete.
## Risk assessment scope
The current risk assessment evaluates:
- Cash allocation percentage.
- Largest issuer exposure percentage.
- Largest sector exposure percentage.
These metrics are compared with configured profile limits. This is a selected baseline risk assessment, not a complete market-risk model. Metrics such as Value at Risk, volatility, Sharpe ratio, and full duration analysis are not claimed as implemented.
Database and migrations
PostgreSQL is the primary persistence store. Flyway manages versioned SQL migrations under:

src/backend/src/main/resources/db/migration/

The repository contains migrations V1 through V8, covering the core domains, portfolio, risk, compliance, trading, agent execution, and simulation persistence.
Prerequisites
- Java 21
- Docker Desktop with Docker Compose
- Git
The Maven Wrapper is included in src/backend.
Run with Docker Compose
From the repository root:
docker compose up --build -d
docker compose ps
docker compose logs --tail=100 application


Services:
- Spring Boot backend: http://localhost:8080
- PostgreSQL: localhost:5433
Check application health:
Invoke-RestMethod http://localhost:8080/actuator/health


A healthy application returns status UP.

Stop the services:
docker compose down


The database volume is retained. docker compose down -v deletes the volume and its stored database data.
Run locally
Start PostgreSQL from the repository root:
docker compose up -d database


Then start the backend:
Set-Location .\src\backend
.\mvnw.cmd spring-boot:run


The backend runs at http://localhost:8080.

Do not start a second local backend while the Docker application is already using port 8080. Use the database settings configured for your local environment.
Run tests
From src/backend:
.\mvnw.cmd test


To build the application package:
.\mvnw.cmd clean package


The verified test result at the time of this documentation update is 560 tests, zero failures, zero errors, and zero skipped tests. Test results can change as the code evolves; rerun the command to verify the current checkout.
Known limitations
- No React, TypeScript, or dashboard frontend is included.
- No external live market-data provider is connected.
- The simulation's compliance suitability, execution, and rebalancing handlers are placeholders.
- The allocation agent validates portfolio valuation but does not perform actual asset allocation.
- Risk assessment covers selected exposure and liquidity metrics rather than a comprehensive risk model.
- The simulation coordinator runs synchronously; pause/resume and asynchronous job execution are not implemented.
- No dedicated throughput, latency, or large-scale load benchmark is claimed.
See SUBMISSION.md for the solution description, verification evidence, and implementation limitations.