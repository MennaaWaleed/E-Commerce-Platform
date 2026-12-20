# R01 checkout baseline — T-14 / R-06

2026-12-20 · Application revision `bb105ed` · **4 passed, 2 failed**. T-14 remains open.

## Reproduce

Use JDK 17, Python 3.10+ and Docker with Linux containers and Compose v2 supporting `cp` and `start --wait`. From the repository root in PowerShell run

```powershell
.\mvnw.cmd package -DskipTests
python -B tools/r01/run.py
```

The runner copies the six packaged services and fault proxy into a new Compose project with five PostgreSQL databases, RabbitMQ and Mailpit. Only the gateway and proxy publish random loopback ports. Test users register and log in via the gateway. SQL verifies their emails and seeds products and stock. The runner tears down its own project and volumes on exit.

Each case uses a fresh product and customer data. Two threads start the race requests together. The runner checks HTTP replies, proxy counters, orders, cart lines and inventory reservations. A completed run exits 1 for any failed case and 0 for all passes. A traceback indicates an incomplete run.

## Results

| Case | Expected | Observed | Result |
| --- | --- | --- | --- |
| Two customers, one unit | Only the winner buys it | 201 and 409 `OUT_OF_STOCK`, one confirmed order, one cart line, zero available | Pass |
| Two submissions with one key, two units | One order and one deduction, identical replay | 201 and 409 `CHECKOUT_IN_PROGRESS`, replay 201 with the same body, one available | Pass |
| Drop a successful reserve reply | Restore the unit without creating an order | 503 `INVENTORY_SERVICE_UNAVAILABLE`, no order, cart retained, zero available, one `DEDUCTED` | Fail |
| Reject order write | Release over HTTP | 409 `DATA_CONFLICT`, no order, cart retained, one HTTP release, one available | Pass |
| Reject write and block HTTP release | Recover via RabbitMQ | 409 `DATA_CONFLICT`, no order, cart retained, one blocked release, one available and one `RELEASED` | Pass |
| Reject write, block HTTP release and stop RabbitMQ | Recover after both paths return | 409 `DATA_CONFLICT` or 504 `GATEWAY_ERROR` across runs, no order, cart retained, zero available, one `DEDUCTED` | Fail |

The proxy drops a reply only after Inventory returns success. A temporary check constraint on the test product in `order_items` forces a real database rollback in the three write-failure cases. Recovery polling uses a 15-second budget, starting after broker restart in the outage case. The two failures show unrecovered stock within that window. This is a regression baseline, not a load test or proof of permanent loss.

The first run completed with a 409 in the outage case. The second run verified winner and cart ownership and kept HTTP blocked throughout the RabbitMQ fallback check. Its final case returned 504 after the proxy saw the reserve and blocked release. The runner initially raised an exception for that response. It now reports unexpected HTTP responses as failures while preserving the database result. Missing proxy evidence still aborts the run.

## Follow-up

- `CheckoutService` sets its reservation flag after the response arrives. A lost reply skips the release branch. Reconcile uncertain reservations under R05.
- `OrderEventPublisher.publishCompensatingRelease` logs a publish failure without persisting a retry. Persist rollback compensation separately under A02.
- Repeat the matrix under R10 before closing T-14.
