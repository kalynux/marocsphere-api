# Managing landmarks

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Landmarks are the places to visit that the site shows on its map and that clients put in their itineraries.
Staff add, change and delete them one by one, or import a CSV file. Two landmarks cannot have the same name
in the same zone, whatever the case and accents.

**Screens that need it:** landmark list, landmark form, import page.

## The flow

1. The list → [`GET /api/admin/landmarks`](#get-apiadminlandmarks); [`GET /api/public/landmarks/zones`](#get-apipubliclandmarkszones) fills the zone filter.
2. A form saves → [`POST /api/admin/landmarks`](#post-apiadminlandmarks) or [`PUT /api/admin/landmarks/{id}`](#put-apiadminlandmarksid) with the whole landmark.
3. A file → [`POST /api/admin/landmarks/import-csv`](#post-apiadminlandmarksimport-csv) → how many were created, updated, unchanged; or the wrong lines, and nothing imported.
4. They delete one → [`DELETE /api/admin/landmarks/{id}`](#delete-apiadminlandmarksid) → itineraries keep the stop, marked unavailable.

## Categories

`MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`, `MONUMENT`,
`FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`, `OTHER`.

## The CSV file

```csv
name,category,zone,latitude,longitude,entry_price_mad,description,unesco,historical_period,architectural_notes,intangible_heritage
Palais de la Bahia,palace,Marrakech,31.6216,-7.9831,100,"Palais, jardins et zellige",true,Alaouite,,
```

- `name`, `category`, `zone`, `latitude` and `longitude` are required; the other columns may be left out or
  empty. Unknown columns, and `price_category`, are ignored. Any order.
- `entry_price_mad` is in **dirhams** (`100`, `120.50`), not centimes.
- `category` is a code in any case, with spaces or hyphens allowed. `unesco` is `true`/`false`, `yes`/`no`,
  `oui`/`non` or `1`/`0`.
- UTF-8, separated by commas; a file saved by a French spreadsheet works too (`;` and decimal commas).
- At most 5 000 landmarks and 10 MB.
- A line with the name and zone of an existing landmark updates it: a column that is not in the file keeps
  its value, an empty cell clears it.
- **All or nothing**: one wrong line and nothing is imported.

## A landmark

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `description` | string | yes | Description |
| `category` | string | no | Category: a code to translate. One of `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`, `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`, `OTHER` |
| `zone` | string | no | City or region |
| `latitude` | number | no | Latitude |
| `longitude` | number | no | Longitude |
| `entryFee` | integer | no | Entry fee in centimes; `0` is free |
| `currency` | string | no | Always `MAD` |
| `priceCategory` | string | no | From the fee: `FREE`, `LOW` (up to 100 MAD), `MEDIUM` (up to 300 MAD) or `HIGH` |
| `unesco` | boolean | no | On the UNESCO list |
| `historicalPeriod` | string | yes | Historical period |
| `architecturalNotes` | string | yes | About the architecture |
| `intangibleHeritage` | string | yes | About the living heritage |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e449630a1b2a0d4b9fe89",
  "name": "Tombeaux saadiens (test)",
  "description": "Nécropole royale du XVIe siècle.",
  "category": "MONUMENT",
  "zone": "Marrakech",
  "latitude": 31.6171,
  "longitude": -7.9885,
  "entryFee": 12000,
  "currency": "MAD",
  "priceCategory": "MEDIUM",
  "unesco": true,
  "historicalPeriod": "Saadien (XVIe s.)",
  "architecturalNotes": null,
  "intangibleHeritage": null,
  "createdAt": "2026-12-25T10:25:26.816Z",
  "updatedAt": "2026-12-25T10:25:26.910Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/landmarks`](#get-apiadminlandmarks) | The landmarks. |
| [`GET /api/admin/landmarks/{id}`](#get-apiadminlandmarksid) | One landmark. |
| [`POST /api/admin/landmarks`](#post-apiadminlandmarks) | Creates a landmark. |
| [`PUT /api/admin/landmarks/{id}`](#put-apiadminlandmarksid) | Saves the whole landmark: a field left out is cleared. |
| [`DELETE /api/admin/landmarks/{id}`](#delete-apiadminlandmarksid) | Deletes a landmark. |
| [`POST /api/admin/landmarks/import-csv`](#post-apiadminlandmarksimport-csv) | Imports a CSV file. |
| [`GET /api/public/landmarks/zones`](#get-apipubliclandmarkszones) | The zones, for the filter and the form. |

### `GET /api/admin/landmarks`

The landmarks.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | — | Words in the name or description, without case or accents |
| `category` | string (one of) | no | none | see [categories](#categories) | One category |
| `zone` | string | no | none | — | One zone, without case or accents |
| `unesco` | boolean | no | none | `true`, `false` | On the UNESCO list or not |
| `sort` | string | no | `name` | `name`, `newest` | Order. With `q` and no `sort`, the best matches come first |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/landmarks?zone=marrakech&sort=newest&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a landmark](#a-landmark) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449630a1b2a0d4b9fe89",
      "name": "Tombeaux saadiens (test)",
      "description": "Nécropole royale du XVIe siècle.",
      "category": "MONUMENT",
      "zone": "Marrakech",
      "latitude": 31.6171,
      "longitude": -7.9885,
      "entryFee": 12000,
      "currency": "MAD",
      "priceCategory": "MEDIUM",
      "unesco": true,
      "historicalPeriod": "Saadien (XVIe s.)",
      "architecturalNotes": null,
      "intangibleHeritage": null,
      "createdAt": "2026-12-25T10:25:26.816Z",
      "updatedAt": "2026-12-25T10:25:26.910Z"
    }
  ],
  "meta": { "total": 5, "page": 1, "limit": 1, "pages": 5 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged; by name.

### `GET /api/admin/landmarks/{id}`

One landmark.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The landmark |

**Example request**

```http
GET /api/admin/landmarks/6b2e449630a1b2a0d4b9fe89 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a landmark](#a-landmark) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe89",
    "name": "Tombeaux saadiens (test)",
    "category": "MONUMENT",
    "zone": "Marrakech",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such landmark | Back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/landmarks`

Creates a landmark.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see it at once |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 150 characters | — | Name |
| `description` | string | no | ≤ 4 000 characters | none | Description |
| `category` | string | yes | `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`, `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`, `OTHER` | — | Category: a code to translate |
| `zone` | string | yes | not blank, ≤ 80 characters | — | City or region |
| `latitude` | number | yes | -90 to 90 | — | Latitude |
| `longitude` | number | yes | -180 to 180 | — | Longitude |
| `entryFee` | integer | no | 0 to 10 000 000 | `0` | Entry fee in centimes; `0` is free |
| `unesco` | boolean | no | — | `false` | On the UNESCO list |
| `historicalPeriod` | string | no | ≤ 120 characters | none | Historical period |
| `architecturalNotes` | string | no | ≤ 2 000 characters | none | About the architecture |
| `intangibleHeritage` | string | no | ≤ 2 000 characters | none | About the living heritage |

**Example request**

```http
POST /api/admin/landmarks HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "name": "Tombeaux saadiens (test)",
  "category": "MONUMENT",
  "zone": "Marrakech",
  "latitude": 31.6171,
  "longitude": -7.9885,
  "entryFee": 10000,
  "unesco": true,
  "description": "Nécropole royale du XVIe siècle.",
  "historicalPeriod": "Saadien (XVIe s.)",
  "architecturalNotes": null,
  "intangibleHeritage": null
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a landmark](#a-landmark) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe89",
    "name": "Tombeaux saadiens (test)",
    "category": "MONUMENT",
    "zone": "Marrakech",
    "priceCategory": "LOW",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 409 | `LANDMARK_EXISTS` | One has this name in this zone | Under the name |

Example, `409 LANDMARK_EXISTS`:

```json
{
  "success": false,
  "requestId": "b2cb7c9b-de08-446d-9850-73fc15b4b357",
  "error": {
    "code": "LANDMARK_EXISTS",
    "message": "A landmark with this name already exists in this zone",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `PUT /api/admin/landmarks/{id}`

Saves the whole landmark: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see the change at once |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The landmark |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 150 characters | — | Name |
| `description` | string | no | ≤ 4 000 characters | none | Description |
| `category` | string | yes | `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`, `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`, `OTHER` | — | Category: a code to translate |
| `zone` | string | yes | not blank, ≤ 80 characters | — | City or region |
| `latitude` | number | yes | -90 to 90 | — | Latitude |
| `longitude` | number | yes | -180 to 180 | — | Longitude |
| `entryFee` | integer | no | 0 to 10 000 000 | `0` | Entry fee in centimes; `0` is free |
| `unesco` | boolean | no | — | `false` | On the UNESCO list |
| `historicalPeriod` | string | no | ≤ 120 characters | none | Historical period |
| `architecturalNotes` | string | no | ≤ 2 000 characters | none | About the architecture |
| `intangibleHeritage` | string | no | ≤ 2 000 characters | none | About the living heritage |

**Example request**

```http
PUT /api/admin/landmarks/6b2e449630a1b2a0d4b9fe89 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "name": "Tombeaux saadiens (test)",
  "category": "MONUMENT",
  "zone": "Marrakech",
  "latitude": 31.6171,
  "longitude": -7.9885,
  "entryFee": 12000,
  "unesco": true,
  "description": "Nécropole royale du XVIe siècle.",
  "historicalPeriod": "Saadien (XVIe s.)",
  "architecturalNotes": null,
  "intangibleHeritage": null
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a landmark](#a-landmark) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe89",
    "name": "Tombeaux saadiens (test)",
    "category": "MONUMENT",
    "zone": "Marrakech",
    "priceCategory": "MEDIUM",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such landmark | Back to the list |
| 409 | `LANDMARK_EXISTS` | Another one has this name in this zone | Under the name |
| 409 | `CONFLICT` | Someone else saved it at the same moment: only one save is kept | Reload it, then let them save again |

**Paging and sorting:** not a list.

### `DELETE /api/admin/landmarks/{id}`

Deletes a landmark. It cannot be undone.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Itineraries keep the stop, marked unavailable |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The landmark |

**Example request**

```http
DELETE /api/admin/landmarks/6b2e449630a1b2a0d4b9fe89 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Landmark deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Landmark deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such landmark | Reload the list |

**Paging and sorting:** not a list.

### `POST /api/admin/landmarks/import-csv`

Imports a CSV file.

| | |
|---|---|
| Who may call it | Staff with the permission `LANDMARKS_IMPORT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Creates and updates landmarks, all of them or none |

**Body** (`multipart/form-data`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `file` | file | yes | CSV, ≤ 10 MB, ≤ 5 000 landmarks | — | The file, as in [the CSV file](#the-csv-file) |

Do not set the `Content-Type` header yourself: the browser adds the boundary.

**Example request**

```http
POST /api/admin/landmarks/import-csv HTTP/1.1
Host: api.marocsphere.com
Content-Type: multipart/form-data; boundary=…

(the file, in the field `file`)
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.rows` | integer | no | Lines read |
| `data.created` | integer | no | New landmarks |
| `data.updated` | integer | no | Landmarks changed |
| `data.unchanged` | integer | no | Lines identical to what was there |
| `message` | string | no | `"1 created, 0 updated, 0 unchanged"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": { "rows": 1, "created": 1, "updated": 0, "unchanged": 0 },
  "message": "1 created, 0 updated, 0 unchanged"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | No `file`: `details.fields.file` | "Choose a file" |
| 400 | `LANDMARK_IMPORT_INVALID` | Lines are wrong: nothing was imported. `details.errorCount` is how many; `details.lines` gives a message per line number (at most 100), the header being line 1 | List the lines and their messages |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 413 | `UPLOAD_TOO_LARGE` | The file is over 10 MB | Say the limit; best checked before sending |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not `multipart/form-data` | A generic error: it is a bug in the app |

Example, `400 LANDMARK_IMPORT_INVALID`:

```json
{
  "success": false,
  "requestId": "e80be683-c675-4529-ab66-204fed82b8d4",
  "error": {
    "code": "LANDMARK_IMPORT_INVALID",
    "message": "2 lines are wrong: nothing was imported",
    "statusCode": 400,
    "details": {
      "lines": {
        "2": "category: \"castle\" is not one of [MOSQUE, MADRASA, PALACE, KASBAH, MEDINA, SOUK, SQUARE, GARDEN, MUSEUM, MONUMENT, FORTIFICATION, ARCHAEOLOGICAL_SITE, RELIGIOUS_SITE, NATURAL_SITE, BEACH, OTHER]",
        "3": "latitude is -90 to 90"
      },
      "errorCount": 2
    }
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/public/landmarks/zones`

The zones, for the filter and the form.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Example request**

```http
GET /api/public/landmarks/zones HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].zone` | string | no | The zone, as first written |
| `data[].count` | integer | no | Landmarks in it |

```json
{
  "success": true,
  "data": [
    { "zone": "Casablanca", "count": 1 },
    { "zone": "Chefchaouen", "count": 1 },
    { "zone": "Fès", "count": 1 }
  ]
}
```

**Errors:** `429 RATE_LIMITED` past the limit, and the ones every endpoint can answer ([basics.md](basics.md)).

**Paging and sorting:** a short list by name, not paged (the example is cut).

## What the frontend must build

- **Screens:** the list with its filters, the form with a map to place the point, the import page.
- **States:** loading, empty, error (with a retry), success; file refused with its wrong lines, import done with its three counts.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`LANDMARK_EXISTS`, `LANDMARK_IMPORT_INVALID`), and the texts of the
  screens, including one text per category and price category. Suggested names: `LANDMARK.ERROR.<CODE>` and `LANDMARK.<KEY>`.
- **Rules to respect:** type the fee in dirhams and send centimes; suggest existing zones, so one city is not written two ways.

## What changed for existing screens

2026-12-26 (P1.15): `PUT /api/admin/landmarks/{id}` answers `409 CONFLICT` when someone else saves the same
landmark at the same moment (it was a `500`): show it like the other conflicts of [basics.md](basics.md).
