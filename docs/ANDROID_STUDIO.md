# Gemini in Android Studio — development integration

Host IDE only; Gemini is not an app dependency. Official [Agent Mode](https://developer.android.com/studio/gemini/agent-mode) and [build/run](https://developer.android.com/studio/run/) docs describe build/deploy, screenshots, Logcat and ADB interaction on a connected device. Checked 22 Dec 2026. Exact installed Studio version, plan entitlement, availability, old-device compatibility, and privacy settings must be checked locally. Do not assume API credits, cloud access or that GEMINI.md is automatically read.

## Setup after B00/B02 assignment
1. Use Windows Android Studio and SDK/platform tools for IDE/emulator/device access; use WSL/Codex for repo work only if paths, line endings, SDK/Gradle and ADB ownership are consistent. Prefer one checkout accessible from both; do not run competing builds/ADB servers. Verify Git baseline before handoff.
2. Configure a currently supported Studio/JDK/AGP/Gradle pair from official compatibility docs; pin in B02. Choose Java + XML Views, proposed minSdk 25, no GMS. Do not select a Compose template merely because AI previews favor it.
3. Sign into Gemini if desired. Review context-sharing settings and agent permissions; no secrets or personal logs. Keep approval prompts for edits/deploy/terminal actions; do not grant broad unattended control. Check Google AI Pro entitlement and limits in the IDE; do not buy API quota without approval.
4. Open project root; explicitly reference AGENTS.md, GEMINI.md, STATUS, ticket and canonical files. Confirm named writer and scope lock. Review agent's proposed plan and changes drawer/diff, not just chat summary.
5. Select verified device or API25 emulator; confirm serial privately before deployment and obtain Neil's approval. Run actual build, inspect Running Devices, screenshot and filter Logcat; record exact commands/results and environment. On incompatible device action fall back to authorized ADB or manual verification. Avoid screen mirroring during perf runs.

## Optional natural language UI journeys
Google's [Studio update article](https://developer.android.com/blog/posts/llm-flexibility-agent-mode-improvements-and-new-agentic-experiences-in-android-studio-otter-3-feature-drop) documents Journeys with visual interactions and Google Cloud authentication for command-line runs. Availability, billing and API25 support not verified here; optional only, never gate core MVP on this. Do not provision a cloud project, upload device logs or incur costs without Neil's approval. Use specs in [journey prompts](../prompts/10-android-studio-journeys.md) as manual steps if Journeys is unavailable. Deterministic JVM tests/instrumentation and physical evidence remain authoritative.

## IDE handoff
Gemini builds/changes native layouts within approved ticket scope. Codex reviews diff and fixture tests read-only; reverse roles on B03/B04. If either changes contract or architecture, follow DECISIONS. No IDE auto-fix or dependency upgrade outside scope. No claims of compatibility based on preview alone.
