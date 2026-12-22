# Living project status

Updated: 22 Dec 2026 — B00 inventory in progress; SPEC-1.2 scope update complete (docs/contracts/fixtures only).
- Android code: not started; host fixture tooling extended for v1.2. No production source/build/ROM change.
- Product owner: Neil. B00 writer: Codex (Gemini read-only review pending). SPEC-1.2 writer: Gemini (Codex read-only review pending).
- Next: Neil to inspect hardware, reconcile Settings label and approve OS strategy (B00), and review/approve SPEC-1.2 diff + proposed ADRs. B01 can proceed with provisional bounds. B02 needs API 25 image/AVD (only API 30 found).
- Hardware: authorized ADB confirmed KFFOWI / ford / full_ford, MT8127 ARMv7, 909144 kB MemTotal, 600×1024 at 160 dpi. Fire OS property 5.3.6.4 (626549020), Android 5.1.1 API 22. Reported 5.7 and SV98LN casing unconfirmed.
- External: LL2 docs v2.3.0 (15 anonymous calls/hr) plus v1.2 candidate sources (CelesTrak GP, NASA APOD, SNAPI v4) researched via docs; response payloads, terms for deployment and device TLS not verified.
- Decisions: ADR-001 through 008 proposed (ADR-004..008 added in SPEC-1.2); no pinned toolchain.
- Tests: T01–T42 Android/application NOT RUN; C00 partial/BLOCKED, C01–C10 NOT RUN.
- Risks: API 22 below proposed minSdk 25. Recommend keeping stock untouched. Unofficial LineageOS 14.1 recovery and rollback unverified. Battery safety, TLS, usable bounds and app memory untested.
- Fallback: existing Samsung A11 or emulator for development; only verified physical device gifted.
- Evidence: [B00-20261222](../evidence/B00-20261222.md) (local, ignored). SPEC-1.2 host validation: Python 3.12.3 with jsonschema passed 6/6 V1.0 + 6/6 V1.2 synthetic scenarios and 15/15 unit tests (`py -3.12 -B scripts/check_fixtures.py` and `py -3.12 -B -m unittest discover -s scripts -p 'test_*.py' -v`).

## Next handoff (fill after each ticket)
Active B00 (A01–A03, A08, C00), baseline 0833a038408ec67297b469e26696d4383fd5a1a1, clean main. Neil authorized host inventory, read-only tablet ADB, fixture validation and findings. Only docs/STATUS.md and evidence/B00-20261222.md (local) in scope for B00.
Completed SPEC-1.2 (v1.2 scope update — 30/30 roadmap traceability, ADR-004..008, FEATURE_CONTRACTS, v1.2 fixtures), writer Gemini, read-only reviewer Codex, baseline 0833a038408ec67297b469e26696d4383fd5a1a1. Next development ticket after B00/OS decision: B01 (design approval) -> B02 (native scaffold) -> B02A (early vertical slice). Commit/push awaits Neil's explicit approval.
