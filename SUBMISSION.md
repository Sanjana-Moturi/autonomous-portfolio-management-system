# Autonomous Portfolio Management System

## Candidate information

- **Candidate:** Sanjana Moturi
- **Institution:** VIT Chennai
- **Roll number:** 23BPS1155
- **GitHub repository:** https://github.com/Sanjana-Moturi/autonomous-portfolio-management-system

## 1. Solution overview

This submission implements a Java 21 and Spring Boot modular monolith for portfolio management. Its backend covers client and portfolio management, financial instruments, market quotes, portfolio valuation, selected risk assessments, compliance evaluation, trade submission and execution, and synchronous multi-agent simulation orchestration.

The implementation prioritizes transactional trade processing, suitability checks, idempotency, persistence, and test coverage. The simulation framework invokes eight registered agent types in sequence for each simulated day.

The implementation is a working backend foundation and demonstration, not a claim that every proposed autonomous investment capability is complete.

## 2. Technology stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Backend framework | Spring Boot 3.5.x |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL 16 |
| Database migrations | Flyway |
| API validation | Jakarta Bean Validation |
| Application monitoring | Spring Boot Actuator |
| Testing | JUnit, Mockito, Spring integration tests |
| Containerization | Docker and Docker Compose |
| Build | Maven Wrapper |

A React/TypeScript frontend is not included in this submission.

## 3. Backend architecture

The backend is organized as a modular monolith. Domain responsibilities are separated into packages for:

- Client management
- Portfolio management and holdings
- Financial instruments
- Market data and quotes
- Risk assessment
- Compliance and suitability
- Trading and execution
- Agent execution
- Simulation orchestration
- Shared configuration and API infrastructure

Database schema changes are versioned through Flyway migrations V1 through V8.

## 4. Implemented capabilities

### 4.1 Client and portfolio management

The backend provides APIs to create and retrieve clients and portfolios, update client display names and statuses, and retrieve portfolios belonging to a client.

The demonstration dataset contains 50 distinct client accounts and 50 portfolios. Each portfolio is associated with a client.

### 4.2 Instruments and market data

The instrument module supports instrument creation and retrieval. The market module supports quote recording and retrieval of latest and historical quotes.

Market intelligence currently uses available instrument and quote records. No external live market-data provider is connected.

### 4.3 Portfolio valuation and risk assessment

Portfolio valuation uses persisted holdings and market quotes. It validates instrument status, currency consistency, quote availability, and the requested valuation time.

The implemented risk assessment evaluates selected portfolio exposure and liquidity measures, including:

- Cash liquidity percentage
- Largest issuer exposure
- Largest sector exposure

This is a limited risk assessment implementation. It should not be interpreted as a complete market-risk engine or as evidence that every proposed risk metric is implemented.

### 4.4 Compliance and suitability

The trade workflow evaluates proposals against client information, investment horizon, client restrictions, instrument information, and market quote conditions.

Compliance decisions and associated violations are persisted. Rejected proposals do not proceed to execution.

The suitability workflow includes an investment-horizon check. A demonstration proposal involving an instrument maturing beyond the client's investment horizon was rejected with an `INVESTMENT_HORIZON_MISMATCH` violation.

### 4.5 Trade submission and execution

The trade API is exposed through:

`POST /api/v1/trades`

The request requires an `Idempotency-Key` header and includes the portfolio ID, instrument ID, trade side, quantity, and limit price.

The workflow:

1. Validates the request and its identifiers.
2. Acquires a pessimistic lock on the target portfolio.
3. Checks for an existing order with the same idempotency key.
4. Compares the request fingerprint when a key has already been used.
5. Validates the client, portfolio, instrument, quote, and limit price.
6. Evaluates compliance and suitability.
7. Persists the decision.
8. Executes an approved trade and updates cash and holdings.

A repeated identical request with the same idempotency key returns the existing result. Reusing the key for a different request is rejected.

A demonstration BUY order was successfully executed, updating the portfolio cash balance and holdings. Replaying the same request returned the existing order and execution. A separate unsuitable proposal was rejected before execution.

The trade service uses a transactional boundary and pessimistic portfolio locking. These measures address the demonstrated trade workflow; they are not a claim of comprehensive concurrency testing under production-scale load.

### 4.6 Simulation and agent orchestration

The simulation API accepts a start date, a duration from 1 to 730 days, and a random seed. The coordinator executes each simulated day synchronously and invokes the registered agent types in sequence:

1. `CLIENT_PROFILING`
2. `MARKET_INTELLIGENCE`
3. `ALLOCATION`
4. `RISK`
5. `COMPLIANCE_SUITABILITY`
6. `EXECUTION`
7. `REBALANCING`
8. `MONITORING_AUDIT`

A five-day simulation was completed against the 50-client demonstration dataset.

Observed execution evidence:

| Measure | Result |
|---|---:|
| Distinct clients | 50 |
| Distinct portfolios | 50 |
| Simulated days | 5 |
| Agent types invoked | 8 |
| Total agent execution records | 40 |
| Successful agent execution records | 40 |
| Failed agent execution records | 0 |

Each agent type was invoked five times. The recorded processing counts were:

| Agent type | Executions | Total processed |
|---|---:|---:|
| CLIENT_PROFILING | 5 | 250 |
| MARKET_INTELLIGENCE | 5 | 10 |
| ALLOCATION | 5 | 250 |
| RISK | 5 | 250 |
| COMPLIANCE_SUITABILITY | 5 | 0 |
| EXECUTION | 5 | 0 |
| REBALANCING | 5 | 0 |
| MONITORING_AUDIT | 5 | 35 |

These counts represent handler-reported processing, not completed trades or portfolio allocations.

The client profiling and risk handlers process active accounts and portfolios. Market intelligence counts active instruments with available quotes. The allocation handler validates portfolio valuation; it does not calculate or apply target asset allocations. Monitoring and audit checks the preceding seven agent executions for the simulated day.

The simulation handlers for compliance suitability, execution, and rebalancing are registered but currently do not perform substantive simulation processing. The separate trade submission workflow does implement compliance evaluation and approved trade execution.

The five-day run is an integration demonstration. A complete 730-day simulation has not been performed or verified.

## 5. REST API

All routes use the `/api/v1` prefix.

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
| GET | `/market/quotes/{instrumentCode}/latest` | Retrieve the latest quote |
| GET | `/market/quotes/{instrumentCode}/history` | Retrieve quote history |
| POST | `/trades` | Submit a trade |
| POST | `/simulations` | Create and execute a simulation |
| GET | `/simulations/{simulationRunId}` | Retrieve a simulation run |
| GET | `/simulations` | List simulation runs |

## 6. Testing and verification

The latest recorded complete Maven test run reported:

- **560 tests**
- **0 failures**
- **0 errors**
- **0 skipped tests**
- **BUILD SUCCESS**

The test suite includes unit tests and persistence/application integration tests across the implemented modules.

The trade workflow was also exercised through API requests, including a successful BUY, an unsuitable trade rejection, and an idempotency replay.

The five-day simulation was verified against persisted execution records, with all 40 recorded agent executions reporting success.

These results describe the tested implementation and demonstration dataset. They do not establish production readiness, a completed 730-day run, or zero compliance breaches across an unexecuted simulation horizon.

To reproduce the backend test suite, run from `src/backend`:

```powershell
.\mvnw.cmd test
```

To build the backend package:

```powershell
.\mvnw.cmd clean package
```

## 7. Known limitations and future work

The following capabilities remain incomplete:

- No React, TypeScript, or dashboard frontend is included.
- No external live market-data provider is integrated.
- The compliance suitability, execution, and rebalancing simulation handlers are placeholders.
- The allocation handler validates portfolio valuation but does not perform asset allocation.
- Risk assessment currently covers selected liquidity, issuer, and sector exposure measures rather than a comprehensive risk model.
- Pause/resume controls and asynchronous simulation execution are not implemented.
- The demonstration dataset has a limited instrument universe and is not representative of a diversified investment market.
- The 50 demonstration clients use the same conservative, capital-preservation profile and 730-day investment horizon.
- Only a five-day simulation has been verified; a 730-day simulation has not been run.
- No dedicated throughput, latency, or large-scale load benchmark is claimed.

Further development should focus on completing the remaining simulation handlers, implementing portfolio allocation and rebalancing, expanding the risk model and market-data universe, adding simulation lifecycle controls, and building the dashboard.

## 8. Use of AI assistance

ChatGPT was used as a development aid for technical guidance, debugging, test design, and review of implementation details. Commands and code changes were applied and verified in the development environment. Build and test results were used to validate changes.

The submitted implementation and its stated limitations are described according to the observed code and verification evidence.