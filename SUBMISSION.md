# Problem 5 – Autonomous Portfolio Management System

**Candidate:** Sanjana Moturi  
**Institution / Roll Number:** Vellore Institute of Technology, Chennai | 23BPS1155  
**GitHub:** https://github.com/Sanjana-Moturi/autonomous-portfolio-management-system  
**Commit SHA:** 4888cc19f0f26cb8bf64337de5ffb61fe4578ba6

## 1. Problem Definition

Designed and implemented an autonomous, multi-agent portfolio management system for 50 client accounts over a simulated 730-day investment horizon. It enforces suitability, risk limits, financial integrity and compliance, targeting zero breaches and unsuitable executed trades.

## 2. Solution Approach

- **Client onboarding and profiling:** Seeds 50 clients with risk profiles, investment objectives, exposure limits and 21 issuer-, sector- and instrument-level restrictions; initializes 12 bonds rated AAA to BBB-.
- **Simulation orchestration:** Accepts start date, duration and random seed through a REST API for reproducible runs.
- **Multi-agent workflow:** Coordinates eight agents across profiling, market intelligence, allocation, risk, compliance, execution, rebalancing and monitoring.
- **Market simulation:** Generates deterministic, run-scoped quotes with seed-driven pricing and time-dependent stress.
- **Portfolio operations:** Executes policy-based purchases, concentration-limit rebalancing and coupon reinvestment through idempotent transaction processing.
- **Monitoring:** Exposes REST APIs for core portfolio, risk and compliance operations.

Rule-based allocation prioritizes explainability and auditability. Compliance and suitability checks run during trade submission; orchestration is synchronous.

## 3. User Interface

Built a React, TypeScript and Vite console for authentication, client and instrument management, portfolios, simulations, risk and compliance. Overview and Audit pages remain incomplete.

## 4. Architecture and Technical Implementation

Implemented a **Java 21, Spring Boot 3.5 modular monolith** with PostgreSQL 16, Spring Data JPA, Hibernate and Flyway (V1–V10). Modules cover client, instrument, portfolio, market, allocation, risk, compliance, trading, agents and simulation.

Bond dirty price is calculated from discounted contractual cash flows:

\[
P_{\text{dirty}}=\sum_i CF_i(1+y/f)^{-(w+i)}
\]

Clean price equals dirty price less accrued interest. BUY orders execute at ask and SELL orders at bid; settlement includes accrued interest and uses `BigDecimal` arithmetic.

Quotes are deterministic by seed, instrument and date, using `SplittableRandom` and an FNV-1a-derived key. Synthetic stress applies rating-sensitive yield shifts.

Allocation accounts for liquidity reserves and minimum cash, with issuer and sector exposure limits. Rebalancing reduces breached concentrations to 95% of the applicable limit.

## 5. Invariants and Validation

- Approved compliance decision required for every executed trade.
- Non-negative cash and reconciliation against signed trade movements and coupons.
- Simulation-run quote isolation and prevention of future-dated market-data access.
- Idempotency keys and request fingerprints to prevent duplicate submissions.
- Pessimistic portfolio locking and transactional rollback for concurrent operations.
- Pre-trade suitability, duration, liquidity, issuer, sector and client-restriction validation.

The last recorded full test run reported **689 tests, zero failures and zero errors**. Testcontainers cover restrictions, limits, cash, overselling, idempotency, concurrency, rollback, verifier failures and determinism. A live API probe rejected five unsuitable trades without changing cash or holdings.

## 6. Benchmarks and Performance

**Environment:** Windows laptop, Docker Desktop, Java 21, PostgreSQL 16.6, synthetic data, seed 42. Timings are from limited runs.

| Metric | 30 days | 365 days |
|---|---:|---:|
| Simulation time | ~28 s | 257–319 s |
| BUY / SELL orders | 151 / 0 | 311 / 0 |
| Rejections | 0 | 0 |
| Minimum cash | ₹78,083 | ₹85,984 |

Cold-start one-command execution for 30 days takes approximately 100 seconds.

**365-day agent time:** Execution 128 s; Risk 57 s; Rebalancing 33 s; Allocation 19 s; other agents under 5 s each. The stress scenario widened a BBB-rated bond's yield from approximately 10% to 13.5%, followed by recovery.

**730-day run:** Completed in 637 seconds simulation time (731 seconds end-to-end), with 491 BUYs, zero SELLs and zero rejections. Minimum cash was INR 81,099. All eight agents completed 730 days; the daily compliance verifier passed every day. Cash reconciled exactly to starting cash plus coupons plus signed trade cash movements.

## 7. Trade-Offs and Scalability

Allocation prioritizes explainability over target-weight optimization; rebalancing is concentration-cap driven. Maturity redemption, comprehensive P&L accounting and a separate compliance approval stage with rollback are not implemented.

Repeated valuation is the primary 10× bottleneck; Execution, Risk and Rebalancing consume approximately 89% of measured agent time. Optimizations include incremental caching, dirty-portfolio tracking, batched quotes and asynchronous processing. The standard demonstration uses 30 days because longer runs exceed the three-minute execution target.

## 8. AI Assistance Audit

Claude (Anthropic) was used selectively for technical clarification, implementation support and debugging. Suggestions were reviewed and validated through code inspection and automated tests. Engineering decisions and final verification remained under candidate oversight.
