# Reference register

Documentation checked via public search 22 Dec 2026; this is source verification, not a live device/API request or ROM validation. Recheck before implementation.

- [Launch Library 2 documentation](https://ll.thespacedevs.com/docs): v2.3.0 supported on accessed docs; 15 anonymous requests/hour; development endpoint stale/limited and documented unthrottled. API fields/modes still need schema mapping verification.
- [Launch Library 2 provider overview](https://thespacedevs.com/llapi): launch scope and anonymous quota.
- [Upcoming endpoint reference/example](https://ll.thespacedevs.com/2.3.0/launches/upcoming/?format=api&limit=2&ordering=net): documented list endpoint and ordering. Do not treat example results as current real data.
- [Android lock task](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode): managed allowlisting is distinct from screen pinning; API-level restrictions. Not proof of compatibility with forked Fire OS.
- [Android memory tools](https://developer.android.com/topic/performance/memory/guide/tools-overview): dumpsys meminfo and am start examples; actual old OS output may differ.

## Pending verification during tickets
- Exact ford identity and official/community ROM provenance, device-specific recovery and bootloader prerequisites (B00; no generic ROM source endorsed).
- Current AGP/Gradle/JDK compatibility and Android SDK constraints (B02); official Android developer docs, not guessed version pins.
- LL2 OpenAPI status/precision, endpoint payload shape, terms, TLS on target (B03).
- Microsoft WSL/usbipd instructions specific to user's host, ADB and scrcpy version compatibility (B00).
- License review for any images, fonts, logos and optional APIs. No external media included.

## v1.1 Android Studio documentation (checked 22 Dec 2026)
- [Agent Mode](https://developer.android.com/studio/gemini/agent-mode) and [Build and run](https://developer.android.com/studio/run/): IDE agent deployment, screenshots, Logcat and ADB interaction. Actual IDE/OS/account and device support unverified.
- [Studio release article](https://developer.android.com/blog/posts/llm-flexibility-agent-mode-improvements-and-new-agentic-experiences-in-android-studio-otter-3-feature-drop): Journeys, screenshot-based assertions, cloud authentication for CLI. Optional; verify availability, cost and privacy before use.
