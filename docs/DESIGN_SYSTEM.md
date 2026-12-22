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
