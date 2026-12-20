# F02 / T-15 — Recently viewed

2026-12-20. Production build passed with `npm --prefix frontend run build` after retrying outside the sandbox. Playwright drove headless Edge against the built assets with synthetic API responses and reduced motion.

| Check | Observation |
| --- | --- |
| Open products with Enter from the hero, collection and catalog | The first view revealed the section. Five distinct views kept the latest four. |
| Reopen a product from the catalog and the recent list | Each moved to first place once and opened Quick View. |
| Reload with a smaller catalog page | Individual detail responses restored missing products in order. A subsequent 404 left only the available product. |
| Change from guest to a customer and back | The customer started empty. The guest list was preserved separately. |
| Clear guest history and reload | The section disappeared and the guest storage key was absent. |
| Light and dark at 375 and 1280 pixels | Controls fit without horizontal overflow. Inspected desktop light and mobile dark captures. |

The live local catalog returned six products. Opening four previews displayed the [four products in reverse viewing order](../screenshots/guide/recently-viewed.jpg). Admin exclusion and the in-memory fallback for blocked storage were reviewed in code only.
