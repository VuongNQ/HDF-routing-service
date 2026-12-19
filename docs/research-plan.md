# DRS routing research — single FC

## Purpose and data boundary

Research routing and scheduling of authorized field tasks. Public repo contains generic task contracts and fictional points only. Source system remains responsible for eligibility, territory, contact frequency, verification of appointment, disputes/holds, payment freshness and authorization at dispatch. Never treat a technical check-in flag or a contract's lifecycle status as eligibility. Reject stale/incomplete or unverified locations upstream; no inferred priority from demographics, vulnerability or third-party contact data. No collection probability predictions. Keep all real loan details/addresses/IDs in the authorized internal system. Store no GPS trails here.

## Architecture

```mermaid
flowchart LR
  Admin[Internal planning UI] --> API[Planning API]
  Geo[Existing internal geocoder] -. verified coordinates .-> API
  API --> Filter[Eligibility + normalization]
  Filter --> Matrix[Matrix adapter]
  Matrix --> V[Valhalla OSM road graph]
  Matrix --> O[OR-Tools Java VRPTW]
  O --> Validate[Independent schedule validator]
  Validate --> Route[Route adapter]
  Route --> V
  Route --> API
```

POC uses a single Java service with three logical boundaries (routing, matrix, optimization), not three independent Java containers. Separating deployment or introducing cache/queue/database is deferred until load is measured. Valhalla is a separate container. JSON makes the service usable from a frontend or an internal gateway independent of renderer.

## Business input mapping (generic, internal adapter to be confirmed)

| Source concept | Normalized planner use |
|---|---|
| Contract/payment/hold state and last action | Explicit `eligible` and `mandatory` after business verification; never raw money used by solver |
| Allocated territory, approved contact location | verified `location`, `locationVerified`; reject inconsistent geocode |
| Approved commitment / appointment | `window`, `mandatory` if policy requires attendance |
| Approved workflow urgency / task aging | bounded `priority` 0–100, not automatic collection value or demographic prediction |
| Estimated work duration | `serviceSeconds` |
| FC shift, depot, rest and travel mode | `shift`, `start`, `end`, `rest`, `mode`, `maxVisits` |

One task can represent a legitimately grouped visit, not automatically one loan per visit. Exact upstream schema, ETL freshness semantics and permissions must be validated in the internal repo; do not commit or export it here.

## Scenarios and acceptance

| Fixture | Candidate tasks | Characteristics |
|---|---:|---|
| urban-30 | 30 | dense synthetic clusters, several appointment windows |
| urban-50 | 50 | larger candidate pool |
| rural-20 | 20 | three spread-out synthetic clusters |
| rural-30 | 30 | more competition for limited travel time |

All fixtures are generated deterministically with fictional coordinates, not real borrowers. Rest has explicit assumed location/time; reserve last 30 minutes for admin by ending routing shift at 16:30. Two tasks each fixture excluded (one ineligible and one unverified). Appointments are optional in generated examples; mandatory conflicts tested separately. Synthetic model is not a traffic model or a road graph. Do not interpret visit counts as staffing targets.

## Optimization

For a single FC, starts/ends may differ; rest is mandatory. Node arrival time is start of service. Service must finish by the end of the allowed window. Time dimension includes previous node service + transit and allows waiting. End shift and max visits are hard. Optional nodes use a dropped-visit penalty; mandatory nodes remain non-droppable. Cost = sum(timeWeight*travelSeconds + distanceWeight*meters) + sum(basePenalty + priorityWeight*approvedPriority for omitted optional tasks). All costs are integer points; weights illustrative, not production defaults or lexicographic guarantees. TIME/DISTANCE profiles still use optional-visit penalties to avoid trivial empty schedules. COVERAGE uses stronger penalty, not strict max-visit proof. Waiting is reported but not independently weighted in POC. Timeout/no solution is not proof of infeasibility. Independent evaluation reconstructs earliest feasible arrivals, counts visits, verifies all mandatory nodes, window ends, reachable arcs and shift. Valhalla route leg times rechecked for hard constraints; if review required do not publish. Route geometry may diverge from matrix due costing/waypoint effects; metric schedule uses matrix, route totals separate.

Compare greedy cheapest insertion against OR-Tools on **same** provider, graph, tasks, windows and profile. Track scheduled count, rejected count and reason, travel s, meters, service/rest/wait s, total objective and elapsed ms. Measure multiple trials with fixed graph and explicit timing budgets before estimating P50/P95. No solver results asserted before runtime tests. Greedy failure is not infeasibility. The real provider currently uses static Valhalla matrix; do not claim congestion awareness. A brute-force oracle for tiny cases and route/matrix discrepancies are next tests.

## Roadmap and release gates

- P0 implemented in code: generic contracts, synthetic fixtures, data boundary and scenarios.
- P1 adapter and compose configuration written: real graph build, matrix limits, one-way/access, ETA and motorbike profile still require live verification.
- P2 solver and baseline implemented in code: Maven native tests and synthetic HTTP benchmark configured; run CI before review.
- P3 benchmark: profiles TIME, DISTANCE, COVERAGE, URBAN, RURAL, BALANCED; local JSON output; compare same profile. Add repeated trials, metrics distributions, controlled real Valhalla fixtures after verified data.
- P4 geocoder integration: approved internal API, coordinate-boundary confidence, fail closed when ambiguous. Do not send customer PII to public providers.
- P5 lifecycle: persistence, refresh payment/eligibility immediately before dispatch, human approval, audit, reoptimization of remaining eligible tasks preserving completed work/locked appointments, optional completed-rest semantics, flexible rest and multiple time windows. No automatic dispatch in POC.
- P6 internal admin integration: auth/RBAC, API gateway, request size/time limits, rate limiting, retention, monitoring; before deployment verify dependencies and image digests, license/attribution, Google Maps overlay and privacy terms. No public service deployment.

## Verification status

The authoring environment had no Maven, javac or Docker; syntax checks for Node scripts, basic XML/YAML/JSON parsing, fixture counts and static inspection were possible. Java compilation, native solver tests, Docker build, real Valhalla graph and ETA benchmark **not verified locally**. CI workflow is provided to run tests and synthetic benchmark; do not claim passing until observed. See PR checks.
