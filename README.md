# APOGEE — project bootstrap

**Version:** 1.2 specification baseline (distinct from App V1.0–V1.3 releases) · 22 December 2026 · private, personal desk appliance

APOGEE makes upcoming space launches understandable at a glance, then lets a space enthusiast explore a mission with a tap. This ZIP is an Android project starter with host-only fixture validation (no production Android code), not an APK or a ROM installation kit.

## Start here

1. Extract this folder on the development PC. Open it in Android Studio on Windows. Read [AGENTS.md](AGENTS.md) and [GEMINI.md](GEMINI.md).
2. Read [product requirements](docs/PRODUCT_REQUIREMENTS.md), [assumptions and gates](docs/ASSUMPTIONS.md), and [device setup](docs/DEVICE_SETUP.md).
3. Verify the existing tablet non-destructively. Record evidence in [STATUS](docs/STATUS.md); never flash based on the model name alone.
4. Run the host fixture gate from the repository root (see [scripts](scripts/README.md)). Approve architecture and first UX wireframe; start B00, then B01/B02 and early B02A device slice.
5. Establish Git locally, then create a private remote if desired. See [GIT_WORKFLOW](docs/GIT_WORKFLOW.md).
6. Use [AI_WORKFLOW](docs/AI_WORKFLOW.md) and the [prompt library](prompts/README.md) with small task-specific contexts. The build is not initialized until B02.
7. Use [release checklist](docs/RELEASE.md) to decide whether it is safe to gift.

## Map
See [changelog](CHANGELOG.md) for v1.1 and [Android Studio guide](docs/ANDROID_STUDIO.md) for Gemini integration.
| Document | Purpose |
|---|---|
| [PRODUCT_REQUIREMENTS](docs/PRODUCT_REQUIREMENTS.md) | Scope, personas, functional requirements (`R01–R15`) |
| [EXPANDED_REQUIREMENTS](docs/EXPANDED_REQUIREMENTS.md) | 30 approved post-MVP features (`A01–H04`) & V1.1–V1.3 traceability |
| [ASSUMPTIONS](docs/ASSUMPTIONS.md) | Confirmed intent vs unverified hardware, proposals & deferrals |
| [ARCHITECTURE](docs/ARCHITECTURE.md) | Native Android approach, lifecycle, boundaries |
| [DESIGN_SYSTEM](docs/DESIGN_SYSTEM.md) | Visual tokens, layout, interactions, responsive behavior |
| [SCREENS](docs/SCREENS.md) | Screen specifications and state variants |
| [API_CONTRACTS](docs/API_CONTRACTS.md) | V1.0 external boundary, internal data, polling, failure behavior |
| [FEATURE_CONTRACTS](docs/FEATURE_CONTRACTS.md) | V1.1–V1.3 candidate APIs, central budget, provenance & schema |
| [TEST_PLAN](docs/TEST_PLAN.md) | Unit, integration, physical device and manual tests |
| [PERFORMANCE](docs/PERFORMANCE.md) | Measurable performance budgets |
| [DEVICE_SETUP](docs/DEVICE_SETUP.md) | Non-destructive inventory and safe deployment |
| [BACKLOG](docs/BACKLOG.md) | Prioritized vertical slices with acceptance checks |
| [ACCEPTANCE](docs/ACCEPTANCE.md) | Traceable release gates |
| [ROADMAP](docs/ROADMAP.md) | Christmas timebox and fallback plans |
| [AI_WORKFLOW](docs/AI_WORKFLOW.md) | ChatGPT, Codex and Gemini collaboration |
| [GIT_WORKFLOW](docs/GIT_WORKFLOW.md) | Commits, reviews, branching, releases |
| [RELEASE](docs/RELEASE.md) | Gift readiness, rollback, maintenance |
| [SECURITY](docs/SECURITY.md) | Privacy, old-OS threat model |
| [STATUS](docs/STATUS.md) | Living handoff |
| [DECISIONS](docs/DECISIONS.md) | Decision log and ADR conventions |
| [REFERENCES](docs/REFERENCES.md) | Verified documentation and verification limits |
| [prompts](prompts/README.md) | Copy-ready task and review templates |

## Repository structure
```text
APOGEE/
  AGENTS.md, GEMINI.md, README.md
  docs/                  product, architecture, tests, delivery
    adrs/                architectural decision records
  prompts/               handoff, build, review, debug prompts
  app/                   future Android Gradle project module
  prototype/             future design-only experiments
  design-references/     future screenshots and licensed assets
  scripts/               host fixture validation and future tooling
  contracts/             normalized snapshot data schema
  test-fixtures/         synthetic API-independent scenario inputs
  evidence/              local test evidence (not committed by default)
  .github/               PR template and host fixture CI; Android CI deferred
```

No Gradle wrapper, production Android source code, production manifest, flashing tool, external images, or API secrets are included. The folder is ready to initialize as a Git repository, not to build.
