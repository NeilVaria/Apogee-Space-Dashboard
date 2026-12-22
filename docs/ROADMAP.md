# Christmas release plan

Baseline created 22 December 2026; Christmas is Friday 25 December. Active engineering time unknown. Plan aggressively limits features; delivery is not guaranteed. ROM flashing is not included in timing. Build native app and decide OS separately.

| Window (UK) | Target | Stop / fallback |
|---|---|---|
| 22 Dec morning/afternoon | B00 inventory, B01 design, B02 scaffold, B02A fixture-fed device slice; begin B03 | If ford OS uncertain, keep it untouched; use emulator/A11 for app work |
| 22 Dec evening–23 Dec | B03–B06 core fixture and live data path; offline detail | Stop aesthetic work if core data fails |
| 24 Dec early | B07 appliance essentials, B08 physical test/soak, B09 signed release | If ford fails, test A11 release; if P0 missing, seek revised scope explicitly |
| 24 Dec evening | Freeze, physical installation, gift instructions, rollback | No high-risk ROM or toolchain changes late; no new P1 |
| 25 Dec | Gift only a verified build/device | Fallback honest prototype or existing launch website on suitable modern device; no unverified APK/ROM claim |

## Minimum giftable reduced scope (only after user approval)
Dashboard, precise-versus-uncertain schedule labels, cache/restart offline, tap details, explicit refresh state, safe fullscreen exit, physically verified runtime and APK. Focus/automatic night/boot/filter can be deferred; manual launch and dim can be documented. If no live feed works securely, clearly label demo/fixture; do not present it as gift-ready live tracker. A11 fallback retains same design with measured density. Avoid presentation of speculative ISS/booster features as committed.

## January+ 
Focus on overnight reliability and scheduled night mode, safe optional launcher, provider filter/favorites, change history; then rocket encyclopedia, history/stats, ISS orbital predictions with accurate sources and time/location permission review, news/APOD/licensed imagery. Each feature must earn its device/network budget and have an ADR if architecture changes.
