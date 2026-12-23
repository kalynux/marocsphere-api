# Statistics

Step 3.10 (inventory #2, D-65). Source: `modules/stats/`. Shared rules: [../README.md](../README.md).

One call gives the admin and data dashboards their figures and charts, counted in the database
on each call (the legacy dashboards downloaded every account to count them). Revenue comes with
real payments (Step 3.12).

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/stats` | `STATS_VIEW` (ADMIN and above, ADMIN_DATA) | Everything below |

```json
{
  "generatedAt": "2026-12-23T09:00:00Z",
  "accounts": [
    { "role": "CLIENT", "total": 1520, "enabled": 1500, "suspended": 20, "newLast30Days": 130 },
    { "role": "ARTISAN", "total": 85, "enabled": 80, "suspended": 5, "newLast30Days": 6 }
  ],
  "marketplace": { "artisansListed": 80, "guidesCertified": 31, "guidesListed": 27,
                   "productsPublished": 412, "experiencesPublished": 58,
                   "landmarks": 240, "cooperatives": 19 },
  "bookings": { "total": 930, "byStatus": { "PENDING_PAYMENT": 4, "AWAITING_CONFIRMATION": 12,
                "CONFIRMED": 40, "COMPLETED": 800, "NO_SHOW": 9, "REJECTED": 15, "EXPIRED": 20,
                "CANCELLED": 30 } },
  "breakdowns": {
    "guideLanguages": [{ "key": "fr", "count": 29 }, { "key": "en", "count": 25 }],
    "artisanCrafts": [{ "key": "Poterie", "count": 22 }],
    "clientNationalities": [{ "key": "FR", "count": 600 }],
    "productCategories": [{ "key": "POTTERY_CERAMICS", "count": 120 }],
    "experienceCategories": [{ "key": "CULINARY", "count": 14 }]
  }
}
```

- `accounts`: one row per role, every role but `DEVELOPER`, zeros included. Closed accounts are
  left out of every count; `total` = `enabled` + `suspended`. `newLast30Days`: created in the
  last 30 days and not closed.
- `marketplace`: `artisansListed` and `guidesListed` are what visitors can find now (account
  enabled; a guide also certified and available). Products and experiences count `PUBLISHED`
  only.
- `bookings.byStatus` has every status, `0` included, so a chart can be drawn without gaps.
- `breakdowns`: at most 10 bars each, largest first (ties by `key`); empty values are left out.
  The keys are codes (languages, countries, categories): the dashboard translates them, as
  elsewhere. Guides and artisans count only listed-or-enabled accounts; clients exclude closed
  ones; products and experiences count published ones.
