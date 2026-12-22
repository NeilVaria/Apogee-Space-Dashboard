# Changelog
## 1.2 — 22 December 2026 (SPEC-1.2)
- Approved 30-feature post-MVP roadmap (`A01–H04`) documented in [EXPANDED_REQUIREMENTS](docs/EXPANDED_REQUIREMENTS.md) across incremental releases **App V1.1** (12 features), **App V1.2** (10 features), and **App V1.3** (8 features), keeping App V1.0 Christmas MVP (`R01–R15`, `B00–B09`, `B02A`) independent and unchanged.
- Decomposed backlog (`B13A–B20C`), roadmap, acceptance gates (`C08–C10`), and test plan (`T19–T42`) with full 30/30 traceability.
- Proposed five new ADRs (`ADR-004` persistence/SQLite, `ADR-005` central multi-source budget & feature flags, `ADR-006` API 25 local reminders without GMS, `ADR-007` lightweight Java SGP4 & 2D offline ISS map, `ADR-008` downsampled APOD media cache & offline QR).
- Researched candidate APIs (LL2 v2.3.0 expanded routes, CelesTrak GP, NASA APOD, SNAPI v4, offline history) and documented terms, quotas, licences, and TLS verification gates in [FEATURE_CONTRACTS](docs/FEATURE_CONTRACTS.md) and [REFERENCES](docs/REFERENCES.md).
- Updated `DESIGN_SYSTEM`, `SCREENS` (5-tab layout referencing `prototype/APOGEE_UI_Prototype_v1.2.html` as design-only), `PERFORMANCE` (proposed expansion budgets), `SECURITY`, `RELEASE`, and `ASSUMPTIONS` (explicit unresolved assumptions & deferrals table).
- Added [expanded-features.schema.json](contracts/expanded-features.schema.json), synthetic v1.2 expansion fixtures under `test-fixtures/v1.2/`, and host validation coverage while preserving all 6 V1.0 fixtures and checks intact.

## 1.1 — 22 December 2026
- Retrieved and inspected the original 50-file bootstrap; product IDs/priorities, native Java/XML and device assumptions preserved. No production Android app or firmware changes.
- Canonical ownership/spec index, thin agent entry points, one-writer scope lock, review and ADR approval rules.
- Added normalized JSON schema, host fixture expectation/semantic gate, negative tests, fixture-only CI; still not external LL2 or Android validation.
- Clarified missing selection edge cases as proposed policy (hold/passed-NET can remain featured only as non-ticking fallback; no fabricated launch outcome).
- B02A early debug vertical slice before adapter/cache implementation; original full release gates remain.
- Gemini in Android Studio guide, optional natural-language test specs and explicit ADB/IDE permissions.
- Evidence handoff template includes failed hypotheses, actual results and diff, with local privacy defaults.
