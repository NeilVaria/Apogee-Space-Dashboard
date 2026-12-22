# ADR-008 — Downsampled APOD media cache & offline webcast QR generation

- **Status:** Proposed (22 Dec 2026) · Owner: Neil (author: Gemini; reviewer: Codex)
- **Context:** App V1.1 adds webcast QR codes (`B11`) and App V1.3 adds Astronomy Picture of the Day (`G01`). Target hardware has 1 GB RAM (observed 909 MB MemTotal on `ford`), where full-resolution NASA APOD images (often 4K–8K) can immediately trigger `OutOfMemoryError`, and third-party APOD images carry copyright restrictions or `media_type = "video"`.
- **Decision (proposed):**
  1. **APOD image handling (`G01`):**
     - Prefer standard `url` (never blindly download `hdurl`) and enforce a response byte cap (`<=4 MiB` download stream cap).
     - Decode strictly with `BitmapFactory.Options.inJustDecodeBounds` + power-of-two `inSampleSize` targeting the display panel bounds (`<=800×480`, `RGB_565` where alpha unneeded), off the main thread.
     - Cap APOD disk cache to `<=8 MiB` (keep at most last 3–5 downsampled entries with LRU eviction) and hold at most one active decoded bitmap in memory, recycled/cleared when leaving Explore.
     - For `media_type != "image"` (e.g., YouTube/Vimeo `video`), render a text/link card with title, date, explanation, and explicit `"Video entry — playback not embedded"` state (no WebView, no autoplay).
     - Always display `date`, `title`, `explanation` (bounded/scrollable), and explicit `copyright` attribution (or `"Public domain / NASA"` only when `copyright` field is absent). If copyright terms restrict redistribution/caching, allow metadata-only fallback without caching restricted media.
     - API key policy: never embed a shared private NASA key in a distributed APK; use `DEMO_KEY` strictly capped to `<=1 request/day` with date-keyed local cache (or optional local-only build config for private single-device builds, excluded from Git).
  2. **Offline webcast QR generation (`B11`):**
     - Generate QR bitmaps locally on-device from the exact verified official HTTPS URL (`B09`) using a minimal pure-Java QR encoder (e.g., ZXing `core` QR writer subset or compact MIT-licensed QR generator `<50 KiB`, zero camera/scanner permissions).
     - Validate URL is `https://` and on the official source field before encoding; strip/reject non-HTTPS schemes; never append user or device identifiers.
     - Render high-contrast quiet-zone QR (`>=180×180 dp` or scalable modal) alongside readable URL text and honest unavailable state when no official link exists.
- **Alternatives considered & rejected:**
  - *Glide/Coil/Picasso full image pipeline:* Deferred/rejected unless proven necessary; simple bounded `HttpURLConnection` + `BitmapFactory` downsampling avoids extra library footprint on API 25.
  - *External QR-code web API (`chart.googleapis.com` / `qrserver.com`):* Rejected — leaks URLs/usage to third parties, fails offline, and adds external dependency.
- **Consequences:** Minimal APK impact, deterministic RAM ceiling, offline QR reliability, and strict legal/copyright honesty for APOD.
- **Validation gate:** OOM/oversized-image stress test, video/copyright fallback test, and real phone-camera QR decode verification on target screen (`T27`, `T40`).
