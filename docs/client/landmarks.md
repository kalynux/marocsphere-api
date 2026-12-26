# Landmarks and the map

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Places to visit in Morocco: mosques, palaces, gardens, medinas. Anyone can browse them in a list or on a
map, and a client can put them in an itinerary ([itineraries.md](itineraries.md)).

**Screens that need it:** landmark map and list, landmark page or panel.

## The flow

1. The page opens → [`GET /api/public/landmarks/zones`](#get-apipubliclandmarkszones) fills the zone filter, [`GET /api/public/landmarks/map`](#get-apipubliclandmarksmap) draws the markers.
2. The list beside the map → [`GET /api/public/landmarks`](#get-apipubliclandmarks), with the same filters.
3. The visitor presses "near me" → the browser gives their position → the same calls with `near` and `radiusKm`.
4. They open a landmark → [`GET /api/public/landmarks/{id}`](#get-apipubliclandmarksid).

## Categories

`category` is a code to translate: `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`,
`GARDEN`, `MUSEUM`, `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`,
`BEACH`, `OTHER`.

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
  "id": "5eed00080000000000000003",
  "name": "Palais de la Bahia",
  "description": "Palais aux jardins et plafonds de cèdre peints.",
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
  "createdAt": "2026-12-25T10:24:28.053Z",
  "updatedAt": "2026-12-25T10:24:28.053Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/landmarks`](#get-apipubliclandmarks) | The landmarks, a page at a time. |
| [`GET /api/public/landmarks/map`](#get-apipubliclandmarksmap) | Every match as a map marker, with only what the map needs. |
| [`GET /api/public/landmarks/zones`](#get-apipubliclandmarkszones) | The zones, for the filter. |
| [`GET /api/public/landmarks/{id}`](#get-apipubliclandmarksid) | One landmark. |

### `GET /api/public/landmarks`

The landmarks, a page at a time.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | — | Words in the name or description, without case or accents |
| `category` | string (one of) | no | none | see [Categories](#categories) | One category |
| `zone` | string | no | none | — | One zone, without case or accents: `fes` finds "Fès" |
| `unesco` | boolean | no | none | `true`, `false` | On the UNESCO list or not |
| `near` | string | no | none | `latitude,longitude`, for example `31.6258,-7.9891` | Only landmarks around this point |
| `radiusKm` | number | no | `10` | more than 0, at most 500; only with `near` | How far around `near`, in km |
| `sort` | string | no | `name` | `name`, `newest` | Order. With `q` and no `sort`, the best matches come first |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/landmarks?zone=marrakech&limit=1 HTTP/1.1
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
      "id": "5eed00080000000000000004",
      "name": "Jardin Majorelle",
      "description": "Jardin botanique et villa bleue Majorelle.",
      "category": "GARDEN",
      "zone": "Marrakech",
      "latitude": 31.6417,
      "longitude": -8.0033,
      "entryFee": 17000,
      "currency": "MAD",
      "priceCategory": "MEDIUM",
      "unesco": false,
      "historicalPeriod": "XXe siècle",
      "architecturalNotes": null,
      "intangibleHeritage": null,
      "createdAt": "2026-12-25T10:24:28.053Z",
      "updatedAt": "2026-12-25T10:24:28.053Z"
    }
  ],
  "meta": { "total": 4, "page": 1, "limit": 1, "pages": 4 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `near`, `radiusKm`, `sort` or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; by name.

### `GET /api/public/landmarks/map`

Every match as a map marker, with only what the map needs.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | — | Words in the name or description, without case or accents |
| `category` | string (one of) | no | none | see [Categories](#categories) | One category |
| `zone` | string | no | none | — | One zone, without case or accents: `fes` finds "Fès" |
| `unesco` | boolean | no | none | `true`, `false` | On the UNESCO list or not |
| `near` | string | no | none | `latitude,longitude`, for example `31.6258,-7.9891` | Only landmarks around this point |
| `radiusKm` | number | no | `10` | more than 0, at most 500; only with `near` | How far around `near`, in km |

**Example request**

```http
GET /api/public/landmarks/map?near=31.6258,-7.9891&radiusKm=2&category=PALACE HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].name` | string | no | Name |
| `data[].category` | string | no | Category: a code to translate. One of `MOSQUE`, `MADRASA`, `PALACE`, `KASBAH`, `MEDINA`, `SOUK`, `SQUARE`, `GARDEN`, `MUSEUM`, `MONUMENT`, `FORTIFICATION`, `ARCHAEOLOGICAL_SITE`, `RELIGIOUS_SITE`, `NATURAL_SITE`, `BEACH`, `OTHER` |
| `data[].zone` | string | no | City or region |
| `data[].latitude` | number | no | Latitude |
| `data[].longitude` | number | no | Longitude |
| `data[].priceCategory` | string | no | From the fee: `FREE`, `LOW` (up to 100 MAD), `MEDIUM` (up to 300 MAD) or `HIGH` |
| `data[].unesco` | boolean | no | On the UNESCO list |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00080000000000000003",
      "name": "Palais de la Bahia",
      "category": "PALACE",
      "zone": "Marrakech",
      "latitude": 31.6216,
      "longitude": -7.9831,
      "priceCategory": "LOW",
      "unesco": true
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `near` or `radiusKm` is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** not paged: at most 2 000 markers, by name.

### `GET /api/public/landmarks/zones`

The zones, for the filter.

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

### `GET /api/public/landmarks/{id}`

One landmark.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The landmark |

**Example request**

```http
GET /api/public/landmarks/5eed00080000000000000003 HTTP/1.1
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
    "id": "5eed00080000000000000003",
    "name": "Palais de la Bahia",
    "description": "Palais aux jardins et plafonds de cèdre peints.",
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
    "createdAt": "2026-12-25T10:24:28.053Z",
    "updatedAt": "2026-12-25T10:24:28.053Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | No such landmark | A real "not found" page |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the map, the list with its filters, the landmark.
- **States:** loading, empty, error (with a retry), success; no result, position refused by the browser.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per category and per price category. Suggested names: `LANDMARK.ERROR.<CODE>` and `LANDMARK.<KEY>`.
- **Rules to respect:** ask for the position only when the person presses "near me".

## What changed for existing screens

Nothing: this document describes the API as it already is.
