# Handoff
2026-12-20 | R01 baseline complete on main at bb105ed with local test and documentation changes. See [T-14 evidence](evidence/r01-checkout.md) and `tools/r01/`.

R-06 / T-14 is blocked. Four Docker cases passed. Lost reserve replies and simultaneous HTTP release and RabbitMQ failures left stock deducted without an order during the observation window. The 59 Maven tests and record checks passed. The release check stops at T-14.

Next roadmap task on approval is R02, rejecting mixed currencies before reservation. Recovery fixes remain under R05 and A02. R10 must rerun the matrix before closing T-14. No application changes or publication.
