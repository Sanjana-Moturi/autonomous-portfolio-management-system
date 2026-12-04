# Problem 5 – Autonomous Portfolio Management System

**Candidate Name:** Sanjana Moturi

**Institution & Roll Identifier:** VIT Chennai | 23BPS1155

**GitHub Repository Link:** https://github.com/Sanjana-Moturi/autonomous-portfolio-management-system

**Target Commit Hash:** 1c5519e (implementation baseline)

## 1. Problem Definition

Portfolio management requires maintaining client information, investment portfolios, financial instruments, market valuations, risk exposure and compliance checks. Handling these responsibilities independently can lead to inconsistent records, incomplete suitability checks and limited visibility into portfolio-level risk.

The objective of this project is to build a backend portfolio management system that organizes these responsibilities into connected modules. It provides APIs and application services for client, portfolio, instrument and market data management, portfolio valuation, risk assessment and trade compliance evaluation.

The implementation focuses on:

- Managing clients and their investment profiles.
- Creating and retrieving portfolios and their holdings.
- Maintaining financial instrument information.
- Recording and retrieving market quotes.
- Valuing portfolios using stored holdings and market quotes.
- Calculating issuer and sector exposure.
- Assessing selected portfolio risk metrics against configured limits.
- Evaluating proposed trades against suitability and client restrictions.
- Persisting compliance decisions and their associated violations.

The current implementation is a backend foundation. It does not execute trades or connect to a brokerage platform.

## 2. Solution Approach with Use Case

The system follows a modular workflow in which each domain is responsible for a specific part of portfolio management.

### Example use case

A portfolio management application needs to evaluate a proposed purchase for a client's portfolio.

1. Client information and investment profile are maintained in the client module.
2. The portfolio and its holdings are managed through the portfolio module.
3. Instrument details, including issuer, sector, currency and maturity information, are maintained in the instrument module.
4. Market quote records are stored through the market module.
5. The compliance evaluation service retrieves the relevant portfolio, client profile, instrument, latest quote and existing holding information.
6. The trade suitability evaluator checks ownership, active status, currency compatibility, investment horizon and relevant financial constraints.
7. The client restriction evaluator checks restrictions associated with the issuer, sector and instrument.
8. The resulting decision and any violations are persisted for retrieval.

The portfolio valuation workflow retrieves portfolio holdings and their corresponding instruments and latest quotes. It produces position-level valuation data that can be used by the risk assessment module.

### Design decisions

- A modular monolith was selected to keep the application deployable as one service while maintaining separation between business domains.
- PostgreSQL provides relational persistence for clients, portfolios, instruments, quotes, risk assessments and compliance decisions.
- Spring Data JPA and Hibernate are used for persistence operations.
- Flyway manages database schema changes through versioned migrations.
- Financial calculations use `BigDecimal` with explicit scale and rounding where required, avoiding ordinary floating-point arithmetic for monetary calculations.
- Transactional service methods are used where related database operations must be persisted together.

## 3. User Interface Design

The submitted repository implements a backend REST API. It does not currently contain a web frontend, dashboard or graphical user interface.

The application exposes REST endpoints that can be consumed by a future frontend or another authorized client.

Implemented API groups include:

| Module | API path | Purpose |
|---|---|---|
| Client | `/api/v1/clients` | Create and retrieve clients; update display name and status |
| Portfolio | `/api/v1/portfolios` | Create and retrieve portfolios; retrieve portfolios by client |
| Instrument | `/api/v1/instruments` | Create and retrieve instruments; list active instruments |
| Market | `/api/v1/market/quotes` | Record quotes and retrieve latest quote or quote history |

Compliance evaluation is implemented as an application service. A dedicated externally exposed compliance REST endpoint was not verified in this submission.

A frontend could later provide client views, portfolio summaries, risk visualizations and compliance decision history using these backend capabilities. Those screens are future work and are not claimed as implemented features.

## 4. System Architecture & Technical Approach

### Architecture

The application uses a layered, modular Spring Boot architecture.

The six main business domains are:

- **Client:** Client records, investment profiles and restrictions.
- **Portfolio:** Portfolio information, holdings and valuation.
- **Instrument:** Financial instrument information and attributes.
- **Market:** Stored market quote records and quote history.
- **Risk:** Portfolio exposure calculations and risk assessment.
- **Compliance:** Trade suitability evaluation, restriction checks and decision persistence.

The application separates REST controllers, application services, domain logic, repositories and persistence entities.

### Technology stack

- Java 21
- Spring Boot 3.5.16
- Maven
- Spring Web
- Spring Data JPA and Hibernate
- PostgreSQL 16
- Flyway
- Spring Validation
- Spring Security dependency
- Spring Boot Actuator
- JUnit 5 and Spring Boot Test
- Testcontainers
- Docker and Docker Compose

### Portfolio valuation

The valuation service retrieves the portfolio and its holdings. For each holding, it verifies that the instrument exists and is active, that its currency matches the portfolio base currency, and that a latest stored market quote is available.

The service then produces position-level valuation information, including quantity, face value, clean price, issuer, sector, credit rating and quote timestamp.

### Portfolio exposure

The exposure calculator aggregates position market values by issuer and sector. It uses sorted maps to maintain grouped exposure results.

For a group of positions \(G\), the exposure percentage is:

\[
\text{Exposure}(G) =
\frac{\sum_{i \in G} \text{MarketValue}_i}
{\text{TotalPortfolioValue}} \times 100
\]

### Portfolio risk assessment

The implemented risk assessor evaluates selected metrics:

1. Cash allocation percentage.
2. Largest issuer exposure percentage.
3. Largest sector exposure percentage.

The cash percentage is calculated as:

\[
\text{CashPercentage} =
\frac{\text{CashBalance}}{\text{TotalPortfolioValue}} \times 100
\]

Issuer and sector exposure percentages are compared with their configured maximum limits. Each metric is classified as LOW when it is within its limit and HIGH otherwise. The overall risk level is derived from the highest metric risk level.

The implementation does not currently calculate metrics such as Value at Risk, Sharpe ratio or portfolio volatility, and it does not use a trained machine learning risk model.

### Trade suitability and compliance

The compliance evaluation service retrieves the data required to evaluate a proposed trade and builds a suitability context.

The suitability evaluator checks:

- Portfolio, instrument and client profile ownership consistency.
- Active status of the portfolio and instrument.
- Currency compatibility between the portfolio, client profile and instrument.
- Whether the instrument's remaining maturity is positive and within the client's investment horizon.
- Whether a BUY proposal fits the available cash balance.
- Whether a SELL proposal exceeds the existing holding quantity.

For a BUY proposal, settlement value is calculated using quantity, face value, proposed price and accrued interest:

\[
\text{SettlementValue} =
\frac{
\text{Quantity} \times \text{FaceValue}
\times (\text{ProposedPrice} + \text{AccruedInterest})
}{100}
\]

The result is rounded to scale 8 using HALF_UP rounding before comparison with available cash.

The client restriction evaluator checks applicable issuer, sector and instrument restrictions. The resulting violations are used to construct a compliance decision.

The compliance decision persistence service saves the decision and its associated violations. The evaluation and persistence services use transactional boundaries for the operations they manage.

The system evaluates proposed trades; it does not submit orders or execute transactions.

### Database design

PostgreSQL is used for persistent storage. Four Flyway migrations establish the database schema:

- V1: Initial schema.
- V2: Portfolio schema.
- V3: Market and risk schema.
- V4: Compliance persistence.

Hibernate schema auto-generation is disabled in the application configuration, leaving schema evolution to Flyway.

## 5. Invariants, Concurrency & Edge Conditions

The implementation includes domain-level checks intended to prevent invalid portfolio operations and unsuitable trade proposals.

### Suitability and compliance checks

- A proposal referring to inconsistent portfolio, instrument or client profile ownership is rejected through a recorded violation.
- Inactive portfolios and instruments are not treated as suitable for the proposed trade.
- Currency mismatches are checked.
- Instruments with expired or otherwise unsuitable maturity periods are rejected.
- BUY proposals are checked against available cash.
- SELL proposals are checked against existing holding quantity.
- Client restrictions are checked against issuer, sector and instrument attributes.
- Missing critical evaluation data, such as the portfolio, profile, instrument or latest quote, causes a compliance evaluation exception instead of silently approving the proposal.

### Persistence and transaction boundaries

Compliance evaluation and compliance decision persistence use transactional service methods. The persistence service saves the decision and its associated violations and supports retrieving the saved decision with its violations.

Risk assessment persistence similarly stores an assessment and its associated metrics.

### Edge conditions covered

The implementation includes checks for missing records, inactive entities, mismatched currencies, invalid maturity periods, insufficient cash, excessive sell quantities, missing quotes and configured exposure-limit breaches.

The automated test suite includes unit and integration tests for domain behavior, application services, persistence and REST controllers.

### Concurrency limitations

The project uses transactional persistence, but this submission does not claim that all concurrent portfolio updates are protected by explicit locking, optimistic version checks or idempotency mechanisms. These areas require additional implementation and dedicated concurrent-request testing before production use.

## 6. Empirical Benchmarks & Performance Metrics

The primary measured verification result is the automated Maven test suite.

| Metric | Result |
|---|---:|
| Automated tests executed | 301 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build result | BUILD SUCCESS |

The project was built and tested using Java 21 and Maven with the Spring Boot 3.5.16 application configuration.

### Docker deployment verification

The application was also built and started using Docker Compose with:

- A PostgreSQL 16.6 Alpine database container.
- A Spring Boot application container.
- A persistent PostgreSQL Docker volume.
- A database health check before application startup.

The application successfully connected to PostgreSQL. Flyway validated and applied the four database migrations, and the Spring Boot Actuator health endpoint returned HTTP 200 with status `UP`.

### Benchmarking limitations

The test count demonstrates automated functional verification; it is not a throughput or latency benchmark.

No dedicated load test, stress test, response-time benchmark, large-scale dataset benchmark or production workload evaluation was performed. Therefore, no claims are made about requests per second, concurrent-user capacity or production latency.

## 7. Trade-Off Analysis & Scalability Limits

### Modular monolith

The modular monolith keeps deployment and local development straightforward. It also allows related operations to use application-level transactions without introducing distributed transaction complexity.

However, all modules share one application deployment and runtime. As usage grows, individual domains cannot be independently scaled without architectural changes.

### Relational persistence

PostgreSQL provides structured storage and relational consistency for portfolio and compliance data. JPA simplifies persistence and repository operations.

The current design relies on a relational database for the application's primary data. High-volume market data ingestion or extensive historical quote storage may eventually require partitioning, archival policies or a separate time-series storage strategy.

### Stored market quotes

The market module records and retrieves quotes through application APIs. An external live market-data provider was not verified as part of this implementation. Consequently, valuation depends on the availability and freshness of stored quote records.

A future integration could introduce a market-data provider adapter, quote freshness checks and scheduled ingestion.

### Risk model scope

The current risk assessor evaluates cash allocation, issuer concentration and sector concentration. This provides a focused and explainable baseline, but does not represent a comprehensive investment risk model.

Additional measures such as volatility, duration, scenario analysis and Value at Risk could be added with suitable validated data and calculation methods.

### Future scalability improvements

Potential future improvements include:

- Introducing a frontend dashboard for portfolio and compliance visibility.
- Integrating an external market-data provider.
- Adding explicit concurrency controls and idempotency for sensitive operations.
- Introducing caching for frequently retrieved reference data.
- Adding pagination and filtering for larger data collections.
- Separating high-volume market-data ingestion from the core application.
- Adding load testing, monitoring and production deployment configuration.
- Expanding risk analytics and historical portfolio performance analysis.

These are proposed improvements, not features claimed as completed in the current repository.

## 8. AI Assistance Audit Log

**AI tool used:** ChatGPT (OpenAI).

**Areas of assistance:**

- Step-by-step implementation guidance.
- Debugging support and interpretation of command output.
- Maven build and automated test troubleshooting.
- Docker and Docker Compose configuration guidance.
- Documentation preparation and Git workflow guidance.

**Human verification:** Commands were executed in the local development environment. Build output, test results, Docker container status and application health were checked during development.

**AI-generated defect record:** No specific AI-generated code defect that was independently diagnosed and corrected was documented during this development process. Accordingly, no fabricated defect or correction is reported.

AI assistance was used as a development aid; the final implementation and its reported verification results are based on the repository and execution evidence.
