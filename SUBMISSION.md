# Autonomous Portfolio Management System

## Candidate information
- **Candidate:** Sanjana Moturi
- **Institution:** VIT Chennai
- **Roll number:** 23BPS1155
- **Repository:** https://github.com/Sanjana-Moturi/autonomous-portfolio-management-system

## 1. Solution overview
A Java 21 and Spring Boot modular monolith for client and portfolio management, market data, portfolio valuation, selected risk assessment, trade suitability and execution, and multi-day simulation orchestration. A React and TypeScript frontend provides an operations interface.

The implementation prioritizes transactional trade processing, suitability checks, idempotency, persistence, and tested application workflows. It is a working foundation, not a claim that every proposed autonomous investment capability is complete.

## 2. Technology stack
- Java 21, Spring Boot 3.5.16, Maven
- Spring Data JPA, Hibernate, PostgreSQL 16, Flyway
- Spring Web, Validation, Security, Actuator
- React 19, TypeScript, Vite, Tailwind CSS
- Axios, Recharts, Lucide React
- JUnit 5, Mockito, Spring Boot Test, Testcontainers
- Docker and Docker Compose

## 3. Backend architecture
The modular monolith separates Client, Portfolio, Instrument, Market, Risk, Compliance, Trading, Agent, Simulation, and shared configuration/API responsibilities. PostgreSQL schema changes are managed through Flyway migrations V1–V8.

## 4. Implemented capabilities

**Client and portfolio management:** APIs create and retrieve clients and portfolios, update client display names and statuses, and retrieve client portfolios. The demonstration dataset contains 50 clients and 50 portfolios.

**Instruments and market data:** Instrument creation and retrieval, quote recording, latest quote retrieval, and quote history. No external live market-data provider is connected.

**Risk:** Portfolio valuation and selected cash-liquidity, issuer-exposure, and sector-exposure metrics. This is not a comprehensive market-risk engine.

**Compliance and trading:** Trade proposals are checked against client information, investment horizon, restrictions, instrument details, and market quotes. Decisions and violations are persisted. Rejected proposals are not executed. Approved trades update cash and holdings.

Trade submission uses a required `Idempotency-Key`, request fingerprinting, a transactional workflow, and pessimistic portfolio locking. Identical retries return the existing result; reuse of a key for a different request is rejected.

**Frontend:** Authenticated sign-in and instrument register, client management, portfolio management, simulation controls, and risk/compliance views with paginated assessment and decision lists. Overview and Audit Trail are not complete operational modules.

**Simulation:** A synchronous coordinator accepts a start date, random seed, and duration of 1–730 days. It invokes eight agent types daily: client profiling, market intelligence, allocation, risk, compliance suitability, execution, rebalancing, and monitoring/audit.

A five-day demonstration against the 50-client dataset produced 40 successful agent execution records and zero failed records. Each agent type ran five times. These are orchestration results, not evidence of 40 trades or completed allocations. Profiling and risk process active accounts and portfolios; market intelligence checks available quote records; allocation validates portfolio valuation; monitoring checks preceding agent executions. Simulation compliance, execution, and rebalancing handlers currently perform no substantive processing. The separate trade API has its own working compliance and execution workflow.

A complete 730-day simulation has not been run or verified.

## 5. REST API
All routes use `/api/v1`. Main endpoints include:
- Clients: `/clients`, `/clients/{clientId}`
- Portfolios: `/portfolios`, `/portfolios/{portfolioId}`, `/portfolios/client/{clientId}`
- Instruments: `/instruments`, `/instruments/{instrumentCode}`
- Market data: `/market/quotes`, `/market/quotes/{instrumentCode}/latest`, `/market/quotes/{instrumentCode}/history`
- Trading: `POST /trades`
- Simulations: `/simulations`, `/simulations/{simulationRunId}`
- Risk: `/risk/assessments`
- Compliance: `/compliance/decisions`

Risk and compliance list endpoints support pagination, with a maximum page size of 100.

## 6. Testing and verification
The latest complete Maven test run reported **564 tests, zero failures, zero errors, and zero skipped tests (BUILD SUCCESS)**.

Additional verification includes a successful five-day simulation, a successful BUY workflow, rejection of an unsuitable proposal, and idempotency replay. The Docker-hosted application started successfully, its Actuator health endpoint returned `UP`, and risk/compliance pagination returned valid page metadata. These results do not establish production readiness or zero breaches over an unexecuted 730-day horizon.

Run tests from `src/backend`:

```powershell
.\mvnw.cmd test
```

## 7. Known limitations and future work
- Simulation compliance, execution, and rebalancing handlers are incomplete.
- Allocation validates valuation but does not calculate or apply target allocations.
- Risk coverage is limited to selected liquidity and exposure metrics.
- No external live market-data integration exists.
- Simulation execution is synchronous; pause/resume is not implemented.
- The demonstration universe is limited. All 50 clients share a conservative, capital-preservation profile and 730-day horizon.
- Only a five-day simulation has been verified; no large-scale performance benchmark is claimed.
- Overview and Audit Trail frontend workflows remain incomplete.

Future work includes completing simulation agents, allocation and rebalancing, expanding risk coverage and market data, and implementing the remaining dashboard workflows.

## 8. Use of AI assistance
ChatGPT assisted with technical guidance, debugging, test design, and implementation review. Code changes and commands were applied and verified in the development environment. Reported capabilities and test results reflect the observed implementation.
