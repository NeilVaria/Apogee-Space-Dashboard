# Visual design system

Original concept: premium mission console, not a replica of NASA or SpaceX interfaces. Dark, calm, information-first and readable from a desk. Minimize visual noise: real labels only, no fake telemetry, ornamental numbers, busy stars or gratuitous gradients. Landscape 1024×600 is physical pixels, not dp; measure density and available viewport before final sizing.

## Tokens (proposed)
| Token | Hex / value | Use |
|---|---|---|
| background | #080D15 | main background |
| surface | #131E2B | panels |
| elevated | #1B2837 | selected/touch states |
| primary text | #E9EDF4 | titles/countdown |
| secondary text | #8390A2 | metadata (check contrast, lighten if needed) |
| accent | #E6B37D | focus/countdown markers |
| positive | #80B69E | supported positive status |
| warning | #F2C56D | uncertain/hold/stale |
| negative | #F29A9A | cancelled/error |
| divider | #344354 | boundaries |
| spacing | 4, 8, 12, 16, 24 dp | reusable grid |
| radius | 8 dp panel, 4 dp control | subtle, not excessive |

Typography: system sans serif; countdown system monospace or tabular numerals. Countdown 42–56sp adaptive, heading 24–28sp, mission title 20–24sp, row 16–18sp, secondary minimum 13–14sp. Use natural text scaling and wrap/scroll instead of clipping. Default targets >=48dp (or equivalent enlarged touch area); test TalkBack or accessibility tree when available, meaningful content descriptions and focus order. Color never alone represents status; contrast target WCAG AA (4.5:1 normal text, 3:1 large); verify actual rendered colors, including disabled/dim states. Avoid thin gray fonts.

## Landscape layout
Reference canvas (px only for design): margin 24; header ~60; content ~450; footer ~32. Main area 57% featured / 43% list with gutter ~16. Header: APOGEE, local clock, settings icon. Featured: status text, large countdown or date, mission name, provider/site, scheduled time, subtle tappable details affordance. List: Upcoming header, 4–6 visible rows, each mission/provider and date. Footer: last successful update, offline/stale condition, refresh control. No photograph required. On smaller dp widths or text scale, show fewer rows/scroll instead of squeezing; detail single-column fallback.

## Interaction
Tap card/row once; back returns to previous scroll position. Refresh shows loading without clearing cached content; render rate-limit wait message. Dedicated settings reachable without gesture discovery. Status changes do not flash. Countdown only updates its own text. At zero show awaiting update; hold/cancel/unknown use informative text. Manual launch focus expands data but respects user navigation. App never hides a stale indicator. Night mode adjusts window brightness, not permanent system brightness; manual restore always available.

## Expanded v1.2 design patterns (App V1.1–V1.3)
[APOGEE_UI_Prototype_v1.2.html](../prototype/APOGEE_UI_Prototype_v1.2.html) is a **design layout reference only** — not production source code, verified data, or proof of dp sizing, accessibility, or 1 GB RAM performance.
- **Top navigation bar (V1.1+):** Five destinations (`Home`, `Launches`, `SpaceX`, `Explore`, `Track`) with `>=48 dp` touch height, active underline (`accent`), and persistent local clock + Settings icon. V1.0 MVP keeps its minimal header until expansion tabs are enabled via feature flags.
- **Widgets & rotation (`A01`, `A02`):** Modular dashboard cards honor the 4/8/12/16/24 dp grid; the global data-freshness / offline indicator is locked outside user-hideable widgets. Auto-rotation exposes an explicit Pause/Resume state indicator.
- **Filter chips & sub-tabs (`B01`, `B16`, `C02–D09`, `E01`):** Active filters display an unmistakable badge and one-tap Clear control; empty filter results show a safe reset state.
- **Webcast QR codes (`B11`):** Render black modules on a crisp white quiet zone (`>=4` modules margin) inside a high-contrast panel so phone cameras scan reliably even under dim desk lighting.
- **Size comparisons (`E04`) & 2D ISS map (`F02`):** Use proportional labeled schematic bars/markers (`m`) rather than fabricated detailed silhouettes. The 2D ISS map uses a calm, low-noise equirectangular landmass with high-contrast ground track, explicit calculation timestamp, and `"Calculated — not live telemetry"` caption.
- **APOD media (`G01`):** Constrain preview image height/bounds with explicit credit/copyright line below; render a clean text/link fallback card for `video` or copyright-restricted entries.
