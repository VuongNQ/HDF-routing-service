# Repository instructions

- Read README and `docs/research-plan.md` before code changes. Public research repo: no PII, internal secrets, real customer addresses/coordinates, internal source/schema dumps or real FC trails.
- Prefer Java 21/Maven and provider-neutral contracts: WGS84, seconds/meters, local midnight seconds. Do not silently replace missing arcs with zero or change a provider. Respect hard constraints independently of objective weights.
- Keep synthetic and real results clearly labeled. Never claim an optimal or operational result without evidence.
- Run `mvn -B verify`, `node scripts/generate-fixtures.mjs` and synthetic HTTP benchmark if API is running. Document unavailable checks. Keep large road graph/PBF files and results out of Git. Do not commit .env or customer data.
