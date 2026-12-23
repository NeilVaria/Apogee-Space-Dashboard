# AI-assisted delivery — canonical coordination rules

Neil owns the product, permissions, scope, decisions and release. Models are replaceable collaborators, not authorities. The project uses a shared local Git checkout (or separate worktrees when explicitly assigned). No LLM in the running app; subscriptions do not imply API credits or unlimited usage.

## Ownership defaults (one writer per ticket)
| Workstream | Writer | Independent reviewer |
|---|---|---|
| B00 hardware/host tooling | Codex (Neil authorizes each device change) | Gemini read-only research |
| B01 design/product | Neil + ChatGPT (one nominated editor) | Gemini critique |
| B02, B02A scaffold/device vertical slice | Gemini in Android Studio | Codex |
| B03/B04 domain, API, fixtures, cache | Codex | Gemini |
| B05–B07 native Java/XML UI, lifecycle, settings | Gemini in Android Studio | Codex |
| B08 physical tests and profiling | Neil + Gemini (device operator designated) | Codex audits evidence |
| B09 release | Neil; nominated agent prepares artifact | other agent audits |
| B10–B20C expansion bundles | Gemini in Android Studio | Codex (read-only) |

These are defaults, not automatic permissions. Neil may reassign a ticket; record transfer and freeze old writer first. A single named writer owns all authorized files, including STATUS and evidence summary. Reviewers suggest patches only, no edits. Never run both write agents against the same checkout or device concurrently.

## Source-of-truth register
| Concern | Canonical source | Approval |
|---|---|---|
| User intent / scope / behavior | PRODUCT_REQUIREMENTS.md; ASSUMPTIONS.md for verification state | Neil |
| Design tokens / layouts | DESIGN_SYSTEM.md; SCREENS.md for screen details | Neil |
| Architecture / boundaries | ARCHITECTURE.md + accepted ADRs (see DECISIONS) | Neil after reviewer |
| Normalized data shape | contracts/snapshot.schema.json | Neil + ADR for breaking semantics |
| API, timing, selection, retry/cache semantics | API_CONTRACTS.md | Neil + ADR if boundary changed |
| Test cases and evidence | TEST_PLAN.md; ACCEPTANCE.md for release gates | Neil for gate exceptions |
| Performance | PERFORMANCE.md | Neil |
| Device action permissions / privacy | DEVICE_SETUP.md / SECURITY.md | Neil per action |
| Delivery order | BACKLOG.md; ROADMAP.md calendar only | Neil |
| Active assignment / handoff | STATUS.md, evidence run record | named writer |
| Collaboration | this document; GIT_WORKFLOW.md for Git | Neil |

AGENTS/GEMINI and prompts point here. No duplicated policies. Cross-references may summarize but cannot override canonical rules. When docs disagree, stop, cite exact passages, propose one canonical edit, get approval before implementation; no silent “fix” or overwriting accepted ADRs.

## Scope lock (all implementation/debug tickets)
1. Record in STATUS: ID, writer/reviewer, baseline commit (or uncommitted initial snapshot), allowed path list/globs, excluded paths, tests, device authorization and expected end condition. Review existing dirty diff; never overwrite pre-existing user work. Neil approves scope; no implicit expansion.
2. One small slice. Run fixture smoke check, applicable Gradle checks, actual ADB only when authorized. New paths/dependency upgrades, unrelated docs, production schema or ADR changes require renewed scope approval. If unexpected generated files change, inspect then keep only authorized changes. No destructive cleanup.
3. Before handoff use `git status --short`, `git diff --stat`, `git diff`, `git diff --cached` and diff against baseline; include untracked files and renames. Compare all paths with allowed list. Stop on unexplained changes; don't auto-reset.
4. Reviewer gets narrow diff, spec IDs and evidence, not editor ownership. Record blocker fixes in same ticket only if in scope. On approval the writer updates STATUS and handoff. Neil approves commit/push workflow; no automatic pushes.

## Expansion bundles

For [EXP-01 through EXP-09](BACKLOG.md#expansion-delivery), apply the scope lock above once per bundle. Keep constituent tickets as independently testable checkpoints. This reduces planned scope locks, handoffs and initial reviews from 27 to 9 each, saving 18 of each if no splits are needed.

1. Confirm HEAD, existing changes, Gemini as writer and Codex as reviewer. List the bundle ID and canonical tickets.
2. Obtain Neil's approval for one scope lock covering all paths, prerequisites, tests, device permissions and exclusions. Record it in STATUS. Separate ADR, exact APK and device-change approvals still apply.
3. Work in dependency order. Keep each change small enough to test independently.
4. At each checkpoint run targeted tests and record the ticket ID, results and remaining work in the same evidence record. Continue within scope without another plan or routine review.
5. Run one consolidated regression suite covering every ticket, host fixtures and unit tests, Android assembly, JVM tests, lint and applicable variant checks. Preserve all [acceptance gates](ACCEPTANCE.md).
6. Perform authorized physical checks on the approved APK. Record the artifact hash, device, test IDs and outcomes for each revision. Mark unperformed checks BLOCKED or NOT RUN.
7. Prepare one baseline diff and one [handoff](../evidence/HANDOFF_TEMPLATE.md) with per-ticket evidence, rejected hypotheses, gaps and next owner. Summarize in STATUS.
8. Codex independently reviews the whole bundle against the scope lock, canonical criteria and evidence.
9. Resolve findings, rerun affected checks and obtain reviewer sign-off and Neil's final approval. Mark complete only when every ticket passes or Neil explicitly approves a documented exception for a specific criterion. Non-waivable release gates still apply.
10. Follow [GIT_WORKFLOW](GIT_WORKFLOW.md). Commit and push only as explicitly authorized by Neil.

If work grows too large, context runs short or a prerequisite fails, pause at a tested boundary. Record completed and blocked tickets and agree any split or changed scope with Neil. Keep the same bundle and ticket IDs. Resume from the checkpoint with a fresh context as needed. A partial handoff leaves the bundle open.

## Handoffs and context economy
Use [handoff template](../evidence/HANDOFF_TEMPLATE.md) with run ID, actual commands, result, expected/observed behavior, rejected hypotheses with reasons, and sanitized evidence references. Evidence files local by default; STATUS retains concise summary and paths. Store durable approved decision reasoning in ADRs, not chats. After two unsuccessful fixes, stop, capture minimal reproduction and request independent review. Do not send raw private logs, serials, API keys or signing credentials. Give each model AGENTS/GEMINI + STATUS + ticket + relevant spec excerpts/diff; use fresh chats per slice, smaller contexts for routine tasks, deeper reasoning for architectural/debug work. Reuse executable tests instead of repeated speculation. 
