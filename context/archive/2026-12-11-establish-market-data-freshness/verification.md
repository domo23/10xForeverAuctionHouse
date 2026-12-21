# Repeatable Multi-Cycle Verification

Use this procedure for Phase 4 manual verification without treating application fetch time as upstream publication time.

1. Configure non-secret Blizzard credentials and the named Umbral user agent in the runtime environment.
2. Record the discovered region, ruleset, and auction-house identities.
3. For each house, record one conditional probe's request validators, response status, response size, `Date`, `Last-Modified`, `ETag`, and application `fetchedAt`.
4. Repeat the probe at the same cadence for at least three cycles, including one no-change response and the next changed response when available.
5. Confirm no-change cycles create no snapshot, while a changed response creates exactly one persisted snapshot.
6. Repeat after the next upstream publication cycle when possible and compare source timestamps separately from fetch timestamps.
7. Record missing validators or source timestamps as observable `UNKNOWN` evidence; never infer freshness from `fetchedAt`.

| Cycle | House | Status | Snapshot created | Source `Last-Modified` | Application `fetchedAt` | Freshness | Notes |
|---|---|---:|---:|---|---|---|---|
|  |  |  |  |  |  |  |  |

