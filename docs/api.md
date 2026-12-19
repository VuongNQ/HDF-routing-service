# Contract quick reference

`PlanRequest` sample: see `fixtures/urban-30.json`. All fields required; IDs generic pseudonyms. `shift` and `window` use `{start,end}` seconds from local midnight, end is latest finish. `rest` is a mandatory named break at an explicit location; `seconds` must fit in its window. `tasks` max 60, `priority` integer 0..100, `eligible`, `locationVerified`, `mandatory` booleans; `maxVisits` excludes rest. `solveSeconds` 1..10 is solver search limit (not total HTTP latency). Planning date YYYY-MM-DD. Modes AUTO, MOTORCYCLE, MOTOR_SCOOTER. Validation rejects unknown request fields. Requests are synchronous and POC process limits concurrent planning requests to two; this is not a production gateway.

Result status:
- `FEASIBLE`: schedule validated against matrix, and against route leg times when requested. Not globally optimal and not an approval to visit.
- `REVIEW_REQUIRED`: route unavailable or leg timings violate plan constraints; do not dispatch. Stops/metrics remain matrix-based.
- `BLOCKED_BY_VALIDATION`: mandatory task excluded (no schedule).
- `NO_SOLUTION_FOUND`: no schedule found before limit or baseline failure (not proof impossible).

Stops include START, TASK, REST, END. `arrival` is scheduled service-start; `departure` is service-end. `unscheduled` includes NOT_ELIGIBLE, LOCATION_UNVERIFIED, WINDOW_OUTSIDE_SHIFT, NOT_SELECTED_BY_SOLVER (not a causal infeasibility diagnosis), or NO_FEASIBLE_PLAN_FOUND. `metrics=null` on failure. `route` absent/null if not requested or unavailable; synthetic legs intentionally have null geometry. `routeNeedsReview` does not represent approval. `elapsedMillis` end-to-end server time. `graphVersion` operator-supplied. Matrix rows/columns correspond to exact request order; `null` unreachable, no zero substitution. Route leg shapes have polyline6 precision. No credentials or customer IDs in payload.

HTTP 400 malformed/invalid request, 429 planner busy, 502 upstream matrix or direct route unavailable. API listens only loopback by default / host port restricted in Compose. No auth, CORS, persistence, retry, caching or asynchronous jobs yet; keep isolated for research.
