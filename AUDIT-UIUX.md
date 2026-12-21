# ICF UI/UX audit — no-scroll improvement (2026-12-21)

## Findings
1. Automation card had 15 rows in one scrolling column — the main scroll cause.
2. Oversized scale: dp() multiplies by 1.45 and text() by 1.5, rows 64-72dp tall.
3. Status occupied three stacked blocks (status, chips, OEM/permissions).
4. Low-frequency items (Test, Log, disclaimer paragraph, owner footer) took prime space.
5. Two independently scrolling columns hid features below the fold.

## Fix
- Landscape: no-scroll 3-column dashboard — Star+Test | Automation switches | Energy+Settings,
  slim header, one-line status strip, bottom action bar (About/Disclaimer/Export/Reset).
- Portrait: segmented tabs Star | Automation | More, each page fits without scrolling.
- Compact rows: smaller padding/min-height/type, still large car-friendly touch targets.
- Log capped height with Share/Clear; disclaimer paragraph removed (row kept).
