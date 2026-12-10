# Data corrections log

No game values (IDs, initiative, influence, stability, population, VP, bias, event effects) were changed.

| File | Change | Reason |
|---|---|---|
| `app/src/main/assets/catalog/cards.json` | Copy of `cards.json` without the `front`/`back` scan paths | CARD_CODE_ONLY_REQUIREMENTS: no references to scans in runtime models/assets. Original kept verbatim in `design-sources/cards.json` and the hand-off folder. |
| `app/src/main/assets/catalog/card_artwork.json` | Copy without the `svg` path field | same |
| `app/src/main/assets/catalog/card_localizations.json` | Verbatim re-serialisation (same content) | runtime text source (V6) |

Checks performed (P0):
- SHA-256 of the 57 SVG scenes, `cards.json`, `card_artwork.json`, `card_localizations.json`, `card_preview.html`
  match `CARD_SOURCE_SHA256.txt` (61/61 OK). The 61 scans and `archive.html` were not downloaded into the build
  environment and were not verified (they are not used).
- 57 unique IDs: 12 agents (6 per side, initiative 1–6), 24 groups (6 per category, influence 1–6), 15 nations,
  6 events; every objective's bias contains each of M/P/$/E exactly once; every ID has artwork metadata and
  EN/RU/UK texts (`CatalogTest`).
- Per-card comparison with the scans was **not** performed (see RULES_MATRIX open items).
