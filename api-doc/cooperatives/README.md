# Cooperatives — search, admin

Step 3.2. Source: `modules/cooperatives/`. Shared rules: [../README.md](../README.md).

A cooperative is a name (and a city) that artisans belong to. Artisans create one by typing a
name at sign-up or in their profile (D-37); an admin tidies them up: renames, merges duplicates,
removes empty ones.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/public/cooperatives/search?q=` | anyone | Find one by name, for the sign-up and profile forms |
| `GET /api/admin/cooperatives?q=&page=&limit=` | `COOPERATIVES_VIEW` | The list, by name, with artisan counts |
| `POST /api/admin/cooperatives` | `COOPERATIVES_EDIT` | Create |
| `PUT /api/admin/cooperatives/{id}` | `COOPERATIVES_EDIT` | Rename, change the city |
| `DELETE /api/admin/cooperatives/{id}` | `COOPERATIVES_EDIT` | Delete one with no artisans |
| `POST /api/admin/cooperatives/{id}/merge` | `COOPERATIVES_EDIT` | Move its artisans into another, then delete it |

---

## Names

Two names are **the same cooperative** when they differ only by case, accents, spaces or
punctuation: `Coopérative Al-Fakhar`, `cooperative al fakhar` and `COOPERATIVE ALFAKHAR` are
one. The name is kept as first written (runs of spaces made one).

## `GET /api/public/cooperatives/search?q=`

At most 20, names starting with `q` first:

```json
[ { "id": "…", "name": "Coopérative Al Amal", "city": "Fès" } ]
```

`q` is compared the same way (`amal`, `AMAL`, `a-m-a-l` are alike) and must hold at least 2
letters or digits: otherwise `400 VALIDATION_ERROR` on `q`. Put the chosen `id` in the
artisan's `cooperativeId`; when nothing fits, send the typed text as `cooperativeName`.

---

## Admin

```json
{ "name": "Coopérative Al Amal", "city": "Fès" }
```

`name` required (≤ 120), `city` optional (≤ 80). Each entry of the list and the answers:

```json
{ "id": "…", "name": "Coopérative Al Amal", "city": "Fès", "createdByUserId": "…", "artisanCount": 4, "createdAt": "…" }
```

`createdByUserId` is the artisan who typed the name first (`null` when an admin created it).

**Merge**: `POST /api/admin/cooperatives/{id}/merge` with `{ "intoId": "…" }` moves every
artisan of `{id}` to `intoId` and deletes `{id}`, in one transaction. The answer is the
cooperative kept, with its new count.

| Status | When |
|---|---|
| `201` / `200` | Created / changed / merged; `DELETE` answers `message: "Cooperative deleted"` |
| `400 VALIDATION_ERROR` | `name` missing or without letters; `intoId` unknown or equal to `{id}` |
| `404 NOT_FOUND` | No cooperative `{id}` |
| `409 COOPERATIVE_NAME_TAKEN` | Another cooperative has this name: `details.existingId` is its id (merge instead) |
| `409 COOPERATIVE_IN_USE` | `DELETE` of one that still has artisans: `details.artisanCount` |
