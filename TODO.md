# KINETIC roadmap

**Next up is R02** in [Phase 3](#phase-3--reliability--fault-tolerance). Run one task at a time and check it off after verification.
Parentheses list prerequisites. Optional tasks depend on measured need.

**Already working**
- [x] Catalog, cart, cash on delivery, order tracking and admin controls
- [x] JWT roles, email verification and gateway routing
- [x] Separate PostgreSQL databases, stock locking and completed checkout replay
- [x] RabbitMQ retries, dead-letter queues and Docker health checks

**Suggested order**
1. Checkout safety — R01–R06 → M01 → R07–R09 → A01–A05 → R10
2. Store features — F01–F07 → A06 → F08–F12 → A07 → F13–F14
3. Performance — P01–P03 → M02–M04 → P04–P09
4. Operations — A08 → M05–M07 → optional A09–A14 and M08–M09

## Phase 1 – Customer & Admin Features

- [ ] **F01** اعرض كل صفحات المنتجات والطلبات، وميّز الكمية غير المحمّلة عن الصفر.
- [ ] **F02** اعرض آخر المنتجات المشاهدة مع خيار مسح السجل.
- [ ] **F03** أضف مفضلة خاصة بكل عميل وامنع تكرار المنتج.
- [ ] **F04** اعرض مراحل الطلب وتاريخ كل تغيير لصاحب الطلب. (R06)
- [ ] **F05** سجّل من عدّل المنتجات والمخزون والطلبات وما تغيّر. (R06)
- [ ] **F06** اسمح للمشتري بتقييم المنتج بعد التسليم فقط. (R06)
- [ ] **F07** نبّه الإدارة مرة واحدة عند انخفاض المخزون عن الحد المحدد. (F05, A02)
- [ ] **F08** أضف صندوق إشعارات للطلبات والمخزون مع حالة القراءة. (A03, A04, F07)
- [ ] **F09** أنشئ كوبونات بنسبة أو مبلغ ثابت مع تاريخ انتهاء وحدود استخدام. (R02, F05)
- [ ] **F10** احسب الخصم عند الدفع وامنع تجاوز حد الاستخدام عند تزامن الطلبات. (F09, A05)
- [ ] **F11** أرسل إشعارات العروض للمشتركين فقط. (F08, F10)
- [ ] **F12** اسمح بإرجاع المنتجات المسلّمة ومراجعة الطلب من الإدارة. (F04, F05)
- [ ] **F13** تتبّع رد المبلغ وأعد القطع الصالحة للمخزون مرة واحدة. (A07, F10)
- [ ] **F14** اعرض المبيعات والطلبات والمرتجعات والأكثر مبيعًا حسب الفترة والعملة. (A06, F13)

## Phase 2 – Performance & Caching

- [ ] **P01** Measure latency, throughput and errors with a repeatable k6 workload. (R10)
- [ ] **P02** Match PostgreSQL indexes to actual search and filter queries. (P01)
- [ ] **P03** Batch repeated reads and compare results with P01. (P02)
- [ ] **P04** Optional · Use Redis cache-aside for frequent catalog reads only if the database is slow. (P03)
- [ ] **P05** Invalidate updated products and set TTLs to limit stale results. (P04, A02)
- [ ] **P06** Optional · Compress product images and test a CDN if downloads remain slow. (P01)
- [ ] **P07** Optional · Run multiple service instances if one cannot handle demand. (P03, M04)
- [ ] **P08** Balance gateway traffic across healthy instances and test failover. (P07, R08)
- [ ] **P09** Optional · Use a read replica for heavy reports. Keep stock and checkout on the primary. (P03, A06, M04)

## Phase 3 – Reliability & Fault Tolerance

- [x] **R01** Run isolated Docker tests for last-unit races, duplicate checkout, lost replies and failed compensation. [T-14 baseline](docs/evidence/r01-checkout.md) recorded two failures.
- [ ] **R02** Reject mixed currencies before reserving stock. (R01)
- [ ] **R03** Keep concurrent cart edits and retry failed guest merges without duplicates. (R01)
- [ ] **R04** Persist checkout keys and cart versions so retries and reloads cannot duplicate orders. (R02, R03)
- [ ] **R05** Reconcile lost reservation replies before retrying or releasing stock. (R04)
- [ ] **R06** Test role and ownership checks. Secure internal APIs and restrict allowed origins. (R01)
- [ ] **R07** Set timeout budgets. Show unknown stock on failure and block unsafe checkout. (R05, M01)
- [ ] **R08** Use Resilience4j circuit breakers and bounded exponential backoff for safe retries. (R07)
- [ ] **R09** Rate-limit login, verification, search and checkout at the gateway. (R06, M01)
- [ ] **R10** Repeat R01 after fixes. Close T-14 only with evidence of correct orders and stock. (R08, R09, A05)

## Phase 4 – Advanced Microservices Architecture

- [ ] **A01** Version events and add sequence numbers to detect missing or reordered messages. (R05, M01)
- [ ] **A02** Use a transactional outbox and RabbitMQ publisher confirms. Persist rollback compensation separately. (A01)
- [ ] **A03** Deduplicate events before applying changes and acknowledge after commit. Reconcile uncertain email sends. (A02)
- [ ] **A04** Add bounded retry queues and test safe replay from existing dead-letter queues. (A03)
- [ ] **A05** Compare saga choreography and orchestration. Recover interrupted checkouts and compensate failed orders. (A04, R08)
- [ ] **A06** Build a CQRS sales read model and verify it can be rebuilt from events. (A04, F04)
- [ ] **A07** Coordinate returns, restocking and refunds with a recoverable saga. (A05, F12)
- [ ] **A08** Check database isolation and reconcile stale data through APIs or events. (R06, A04)
### Optional services

- [ ] **A09** Compare native DNS with Consul. Add dynamic registration only if needed. (P08)
- [ ] **A10** Payment Service — isolate provider callbacks and settlement when online payments launch. (A05, F13, A08)
- [ ] **A11** Shipping Service — separate tracking when multiple carriers need independent integrations. (F04, F12, A08)
- [ ] **A12** Promotion Service — extract coupon rules when multiple sales channels share them. (F10, A08)
- [ ] **A13** Review Service — separate moderation or storage if review volume warrants it. (F06, A08)
- [ ] **A14** Recommendation Service — test personalized ranking against best sellers before extraction. (F02, F14, A08)

## Phase 5 – Monitoring & Production Readiness

- [ ] **M01** Carry correlation IDs through REST and RabbitMQ. Log request timing without sensitive data. (R06)
- [ ] **M02** Trace checkout across services with OpenTelemetry and Jaeger. (M01, A01)
- [ ] **M03** Centralize logs and make failures searchable by trace ID. (M01)
- [ ] **M04** Use Prometheus and Grafana to monitor latency, errors, queues and stuck reservations. (P01, A05)
- [ ] **M05** Test Docker health checks, readiness and recovery during dependency outages. (R10)
- [ ] **M06** Automate builds and tests. Rehearse database restore and release rollback. (M05, A08)
- [ ] **M07** Run k6 stress and soak tests to find capacity limits and verify recovery. (M04, M06)
- [ ] **M08** Optional · Pilot Kubernetes if deployment or availability requirements justify the cost. (M07, P08)
- [ ] **M09** Optional · Test Horizontal Pod Autoscaling under bursts without overloading databases. (M08)
