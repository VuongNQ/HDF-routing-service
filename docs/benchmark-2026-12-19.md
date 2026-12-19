# Synthetic benchmark — 2026-12-19

## Provenance

GitHub Actions [run 50422855907](https://github.com/VuongNQ/HDF-routing-service/actions/runs/50422855907), job `verify`, source commit `5f823893592769e4d9318e5b97ead36cdba04bc9`. The job completed successfully. Maven: 8 tests, 0 failures, 0 errors, 0 skipped. Spring Boot started successfully; deterministic fixture test passed. Artifact `synthetic-benchmark` contains the JSON result. The following figures are transcribed from the job output; they are **synthetic-model measurements**, not estimates of real FC performance, road-network accuracy or savings.

## Comparison (same scenario and objective profile)

Each cell is greedy → OR-Tools. Candidate counts are 30 urban, 20 rural; each fixture includes two deliberately excluded tasks. All 24 calls returned FEASIBLE. Search budget configured at three seconds per OR-Tools call. Distances in km, time in seconds; objective points are comparable only within row.

| Fixture | Profile | Scheduled | Travel (s) | Distance (km) | Objective points |
|---|---|---:|---:|---:|---:|
| urban-30 | TIME | 17 → 18 | 3705 → 3652 | 14.864 → 13.410 | 1357050 → 1236520 |
| urban-30 | DISTANCE | 18 → 18 | 4129 → 3796 | 16.270 → 12.726 | 1236669 → 1229248 |
| urban-30 | COVERAGE | 17 → 18 | 3705 → 3652 | 14.864 → 13.410 | 2764820 → 2514608 |
| urban-30 | URBAN | 16 → 17 | 6267 → 5653 | 31.636 → 28.144 | 2759136 → 2345224 |
| urban-30 | RURAL | 16 → 17 | 6230 → 5583 | 30.556 → 27.117 | 2758246 → 2343866 |
| urban-30 | BALANCED | 16 → 17 | 6230 → 5653 | 30.556 → 28.144 | 2770706 → 2356409 |
| rural-20 | TIME | 11 → 13 | 9215 → 10272 | 55.455 → 62.445 | 932150 → 702720 |
| rural-20 | DISTANCE | 11 → 13 | 9215 → 10327 | 55.455 → 62.219 | 960125 → 734765 |
| rural-20 | COVERAGE | 11 → 13 | 9215 → 10272 | 55.455 → 62.445 | 1786860 → 1291088 |
| rural-20 | URBAN | 12 → 13 | 10704 → 10803 | 65.800 → 65.163 | 1801632 → 1423424 |
| rural-20 | RURAL | 12 → 13 | 10704 → 10714 | 65.800 → 64.536 | 1813912 → 1436678 |
| rural-20 | BALANCED | 12 → 13 | 10704 → 10803 | 65.800 → 65.163 | 1835320 → 1456178 |

## Interpretation and limitations

- Urban profile on urban fixture: one additional scheduled task, travel time 9.8% lower, distance 11.0% lower than the greedy baseline for this single run.
- Rural profile on rural fixture: one additional scheduled task, distance 1.9% lower, travel time almost unchanged (+10 seconds).
- Rural TIME/DISTANCE profiles selected two more tasks but traveled further. That is consistent with the model's finite drop penalty, not a guarantee of globally minimum raw time/distance.
- Greedy elapsed request time 0–30 ms; OR-Tools 3000–3343 ms based on console output. These are not P50/P95 measurements. Benchmark uses synchronous calls, same synthetic costs, not live traffic; no real road graph was used.
- Objective lower in 12/12 paired comparisons for this run; not a general guarantee or a staff target.
- CI passed eight tests including mocked Valhalla matrix parsing and native OR-Tools constraints. Real Valhalla graph build, container runtime, regional accessibility/ETA, repeatability under network load, 50/30 larger fixtures, user acceptance and integration remain open.
- Runner reports legacy action versions using Node 20 compatibility. Update CI action major versions in maintenance after checking official supported releases.

Next: run the same API on an approved Valhalla snapshot with verified synthetic road points, repeat benchmark across multiple seeds / execution budgets, compare hard-constraint outcomes and ETA discrepancy, then decide profile weights.
