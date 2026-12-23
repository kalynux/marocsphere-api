# Landmarks

Step 3.8. Source: `modules/landmarks/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

Places to visit in Morocco (mosques, palaces, gardens, medinas) for the client map and the
itinerary builder ([itineraries](../itineraries/README.md)). **Anyone can read them, signed in or
not** (D-25). Admins keep the list, one by one or by CSV import.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/public/landmarks?q=&category=&zone=&unesco=&near=&radiusKm=&sort=&page=&limit=` | anyone | A page of landmarks |
| `GET /api/public/landmarks/map?q=&category=&zone=&unesco=&near=&radiusKm=` | anyone | Every match as a marker, unpaged |
| `GET /api/public/landmarks/zones` | anyone | The zones, for the filter |
| `GET /api/public/landmarks/{id}` | anyone | One |
| `GET /api/admin/landmarks?q=&category=&zone=&unesco=&sort=&page=&limit=` | `LANDMARKS_VIEW` | The list |
| `GET /api/admin/landmarks/{id}` | `LANDMARKS_VIEW` | One |
| `POST /api/admin/landmarks` | `LANDMARKS_EDIT` | Create |
| `PUT /api/admin/landmarks/{id}` | `LANDMARKS_EDIT` | Replace every field |
| `DELETE /api/admin/landmarks/{id}` | `LANDMARKS_EDIT` | Delete |
| `POST /api/admin/landmarks/import-csv` | `LANDMARKS_IMPORT` | Import a CSV file (multipart field `file`) |

---

## A landmark

```json
{
  "id": "5eed00080000000000000003",
  "name": "Palais de la Bahia",
  "description": "Palais du XIXe siècle, jardins et zellige.",
  "category": "PALACE",
  "zone": "Marrakech",
  "latitude": 31.6216,
  "longitude": -7.9831,
  "entryFee": 10000,
  "currency": "MAD",
  "priceCategory": "LOW",
  "unesco": true,
  "historicalPeriod": "Alaouite (XIXe s.)",
  "architecturalNotes": null,
  "intangibleHeritage": null,
  "createdAt": "2026-12-22T09:00:00Z",
  "updatedAt": "2026-12-22T09:00:00Z"
}
```

- **`category`** is a fixed code (D-60). **Translate it** in the frontend:
  `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`,
  `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`,
  `OTHER`.
- `zone` is the city or region, as the admin typed it ("Marrakech", "Vallée du Drâa").
- `entryFee` is in **centimes** of `currency` (always `MAD`): `10000` is 100 MAD. `0` is free.
- `priceCategory` comes from the fee, never from the admin (D-61): `FREE` (0), `LOW` (up to
  100 MAD), `MEDIUM` (up to 300 MAD), `HIGH` (above).

## Lists and filters

| Parameter | Effect |
|---|---|
| `q` | Words in the name or the description, ignoring case and accents |
| `category` | One code from the list above; an unknown one is `400` |
| `zone` | Ignores case and accents: `fes` finds "Fès" |
| `unesco` | `true` or `false` |
| `near` | `latitude,longitude` (e.g. `31.6258,-7.9891`): only landmarks within `radiusKm` of it |
| `radiusKm` | With `near` only; default 10, at most 500 |
| `sort` | `name` (default) or `newest`. With `q` and no `sort`, the best matches come first |

**The map.** `GET /api/public/landmarks/map` takes the same filters but no paging, and answers up
to 2000 markers sorted by name. Each has only what the map needs:

```json
{ "id": "…", "name": "Palais de la Bahia", "category": "PALACE", "zone": "Marrakech",
  "latitude": 31.6216, "longitude": -7.9831, "priceCategory": "LOW", "unesco": true }
```

Load the full landmark with `GET /api/public/landmarks/{id}` when one is opened.

**Zones.** `GET /api/public/landmarks/zones` gives `[{ "zone": "Fès", "count": 1 }, …]`, sorted
by name. Use it to fill the zone filter.

---

## Writing (admin)

```json
POST /api/admin/landmarks
{
  "name": "Palais de la Bahia", "category": "PALACE", "zone": "Marrakech",
  "latitude": 31.6216, "longitude": -7.9831,
  "entryFee": 10000, "unesco": true,
  "description": "…", "historicalPeriod": "…", "architecturalNotes": "…", "intangibleHeritage": "…"
}
```

| Field | Rule |
|---|---|
| `name` | required, ≤ 150 |
| `category` | required, a code from the list |
| `zone` | required, ≤ 80 |
| `latitude`, `longitude` | required, −90…90 and −180…180 |
| `entryFee` | centimes, 0 to 10 000 000; default 0 |
| `unesco` | default `false` |
| `description` | ≤ 4000; `historicalPeriod` ≤ 120; `architecturalNotes`, `intangibleHeritage` ≤ 2000 |

`PUT` takes the same body and replaces every field: send the whole landmark. **Two landmarks cannot
have the same name in the same zone**, ignoring case and accents ("Jemaa el-Fna" / "jemaa el fna"):
`409 LANDMARK_EXISTS`.

`DELETE` removes it. Itineraries that list it keep the stop, under its last name, marked
unavailable.

---

## CSV import

`POST /api/admin/landmarks/import-csv`, `multipart/form-data` with the file in the field `file`
(at most 10 MB, 5000 landmarks). The legacy columns are kept, so the files used so far still work:

```csv
name,category,zone,latitude,longitude,entry_price_mad,description,unesco,historical_period,architectural_notes,intangible_heritage
Palais de la Bahia,palace,Marrakech,31.6216,-7.9831,100,"Palais, jardins et zellige",true,Alaouite,,
```

- **Required columns**: `name`, `category`, `zone`, `latitude`, `longitude`. The others may be left
  out or empty. `price_category` is accepted and ignored (it comes from the fee). Unknown columns
  are ignored. Columns can be in any order.
- `entry_price_mad` is in **MAD** (`100`, `120.50`), not centimes.
- `category`: a code, in any case, with spaces or hyphens instead of underscores
  (`archaeological site` → `ARCHAEOLOGICAL_SITE`).
- `unesco`: `true`/`false`, `yes`/`no`, `oui`/`non`, `1`/`0`; empty means `false`.
- Standard CSV: a value in double quotes may hold commas and line breaks, and `""` for a quote.
  UTF-8. A file saved by a French-locale spreadsheet also works: `;` between columns and a decimal
  comma (`31,6216`).

**A row with the same name and zone as an existing landmark updates it** (D-60). An optional
column the file leaves out keeps the landmark's value; an empty cell in a column that is there
clears it (or sets `0` / `false`). A row that is identical changes nothing. The answer counts each case:

```json
{ "success": true, "data": { "rows": 120, "created": 18, "updated": 4, "unchanged": 98 },
  "message": "18 created, 4 updated, 98 unchanged" }
```

**All or nothing.** If any line is wrong, nothing is imported. The answer lists the wrong lines,
numbered as in a text editor (the header is line 1), up to 100:

```json
{
  "success": false,
  "error": {
    "code": "LANDMARK_IMPORT_INVALID",
    "message": "2 lines are wrong: nothing was imported",
    "statusCode": 400,
    "details": {
      "errorCount": 2,
      "lines": {
        "4": "category: \"castle\" is not one of [MOSQUE, MADRASA, …]",
        "9": "Same name and zone as line 2"
      }
    }
  }
}
```

A missing column or an empty file is reported on line `1`. No file at all is a
`400 VALIDATION_ERROR` on `file`.
