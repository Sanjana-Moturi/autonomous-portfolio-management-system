# Tests

The automated suite lives with the backend code: `src/backend/src/test/java`.

Run from `src/backend`:

    .\mvnw.cmd test

Invariant and adversarial coverage (Testcontainers / PostgreSQL):
- restricted issuer, sector and instrument rejections
- cash, issuer-cap, sector-cap and duration breaches
- selling more than held
- duplicate and conflicting idempotency keys
- concurrent submissions against one cap
- transaction rollback
- invariant verifier negative cases (corrupted state is detected)
- same-seed determinism (10 days) and different-seed divergence

Live-system probe: `bash scripts/probe-rejections.sh` (after `make run`).

Post-run invariant verification against the live database: `bash tests/run-invariants.sh`