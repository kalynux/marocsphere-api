# Experiences on the marketplace

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

An experience is something a guide offers to a small group: a walk, a cooking class, a hike. Each person
pays a fixed price for a session of a fixed length. Visitors see the published experiences of the guides
who are listed, except one that MarocSphere hid: it is gone for everyone, at once.

**Screens that need it:** experience list, experience page, guide page.

## The flow

1. The visitor opens the list → [`GET /api/public/experiences`](#get-apipublicexperiences) → cards.
2. They open one → [`GET /api/public/experiences/{id}`](#get-apipublicexperiencesid) → its page. A `404` is a real "not found" page.
3. They choose a date and book ([bookings.md](bookings.md)).
4. A guide's page lists their experiences → [`GET /api/public/guides/{id}/experiences`](#get-apipublicguidesidexperiences).

## An experience card

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `category` | string | no | Category. One of `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `city` | string | no | City |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `pricePerPerson` | integer | no | Price per person in centimes |
| `currency` | string | no | Always `MAD` |
| `durationMinutes` | integer | no | Length of one session |
| `maxParticipants` | integer | no | Seats per session |
| `languages` | string array | no | Languages it is given in |
| `guide` | object | no | Who gives it |
| `guide.id` | string | no | The guide's id |
| `guide.firstName` | string | yes | First name; `null` once the account is closed |
| `guide.lastName` | string | yes | Last name; `null` once the account is closed |
| `guide.city` | string | yes | City |
| `guide.ratingAverage` | number | no | The guide's average rating |
| `guide.ratingCount` | integer | no | The guide's number of reviews |
| `ratingAverage` | number | no | Always `0`: experiences have no rating of their own, show the guide's |
| `ratingCount` | integer | no | Always `0` |
| `publishedAt` | string (UTC time) | no | When it went on the marketplace |

```json
{
  "id": "6b2e446130a1b2a0d4b9fde1",
  "title": "Les ateliers cachés de la médina",
  "category": "CULTURAL",
  "city": "Marrakech",
  "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
  "pricePerPerson": 30000,
  "currency": "MAD",
  "durationMinutes": 180,
  "maxParticipants": 8,
  "languages": ["fr", "en"],
  "guide": {
    "id": "5eed00040000000000000001",
    "firstName": "Hassan",
    "lastName": "Idrissi",
    "city": "Marrakech",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "ratingAverage": 0,
  "ratingCount": 0,
  "publishedAt": "2026-12-25T10:24:34.191Z"
}
```

## An experience page

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `description` | string | yes | Description |
| `category` | string | no | Category. One of `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `city` | string | no | City |
| `meetingPoint` | string | no | Where the group meets |
| `durationMinutes` | integer | no | Length of one session |
| `languages` | string array | no | Languages it is given in |
| `included` | string array | no | What the price includes |
| `notIncluded` | string array | no | What it does not include |
| `program` | string | yes | The steps, one per line: show each line as a step |
| `maxParticipants` | integer | no | Seats per session |
| `pricePerPerson` | integer | no | Price per person in centimes |
| `currency` | string | no | Always `MAD` |
| `minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `images[]` | array of objects | no | The images, in display order |
| `images[].id` | string | no | The image's id |
| `images[].url` | string | no | Its permanent address: use it as it is, never build one |
| `images[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `guide` | object | no | Who gives it |
| `guide.id` | string | no | The guide's id |
| `guide.firstName` | string | yes | First name; `null` once the account is closed |
| `guide.lastName` | string | yes | Last name; `null` once the account is closed |
| `guide.city` | string | yes | City |
| `guide.ratingAverage` | number | no | The guide's average rating |
| `guide.ratingCount` | integer | no | The guide's number of reviews |
| `ratingAverage` | number | no | Always `0`: experiences have no rating of their own, show the guide's |
| `ratingCount` | integer | no | Always `0` |
| `bookingsCount` | integer | no | Sessions that took place |
| `publishedAt` | string (UTC time) | no | When it went on the marketplace |

```json
{
  "id": "6b2e446130a1b2a0d4b9fde1",
  "title": "Les ateliers cachés de la médina",
  "description": "Tanneries, teinturiers et ateliers de la médina.",
  "category": "CULTURAL",
  "city": "Marrakech",
  "meetingPoint": "Devant le café de France, place Jemaa el-Fna",
  "durationMinutes": 180,
  "languages": ["fr", "en"],
  "included": ["Thé à la menthe"],
  "notIncluded": ["Achats dans les souks"],
  "program": "Place Jemaa el-Fna\nSouk des teinturiers\nThé sur une terrasse",
  "maxParticipants": 8,
  "pricePerPerson": 30000,
  "currency": "MAD",
  "minNoticeHours": 24,
  "images": [
    {
      "id": "6b2e446130a1b2a0d4b9fde4",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
      "cover": true
    }
  ],
  "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
  "guide": {
    "id": "5eed00040000000000000001",
    "firstName": "Hassan",
    "lastName": "Idrissi",
    "city": "Marrakech",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "ratingAverage": 0,
  "ratingCount": 0,
  "bookingsCount": 0,
  "publishedAt": "2026-12-25T10:24:34.191Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/experiences`](#get-apipublicexperiences) | The published experiences, as cards. |
| [`GET /api/public/experiences/{id}`](#get-apipublicexperiencesid) | One published experience. |
| [`GET /api/public/guides/{id}/experiences`](#get-apipublicguidesidexperiences) | One guide's published experiences, as cards. |

### `GET /api/public/experiences`

The published experiences, as cards.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | — | Words in the title or description, any of them |
| `category` | string (one of) | no | none | `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` | One category |
| `city` | string | no | none | the whole name, without case or accents | One city: `fes` finds "Fès" |
| `language` | string | no | none | a tag like `es` | Given in this language |
| `minPrice` | integer | no | none | centimes | Lowest price, included |
| `maxPrice` | integer | no | none | centimes | Highest price, included |
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc`, `rating` | Order. With `q` and no `sort`, the best matches come first |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/experiences?city=marrakech&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an experience card](#an-experience-card) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fde1",
      "title": "Les ateliers cachés de la médina",
      "category": "CULTURAL",
      "city": "Marrakech",
      "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
      "pricePerPerson": 30000,
      "currency": "MAD",
      "durationMinutes": 180,
      "maxParticipants": 8,
      "languages": ["fr", "en"],
      "guide": {
        "id": "5eed00040000000000000001",
        "firstName": "Hassan",
        "lastName": "Idrissi",
        "city": "Marrakech",
        "ratingAverage": 0,
        "ratingCount": 0
      },
      "ratingAverage": 0,
      "ratingCount": 0,
      "publishedAt": "2026-12-25T10:24:34.191Z"
    }
  ],
  "meta": { "total": 3, "page": 1, "limit": 1, "pages": 3 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged. `rating` has no effect yet: experiences have no rating, so it lists the most recent first.

### `GET /api/public/experiences/{id}`

One published experience.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Example request**

```http
GET /api/public/experiences/6b2e446130a1b2a0d4b9fde1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience page](#an-experience-page) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde1",
    "title": "Les ateliers cachés de la médina",
    "description": "Tanneries, teinturiers et ateliers de la médina.",
    "category": "CULTURAL",
    "city": "Marrakech",
    "meetingPoint": "Devant le café de France, place Jemaa el-Fna",
    "durationMinutes": 180,
    "languages": ["fr", "en"],
    "included": ["Thé à la menthe"],
    "notIncluded": ["Achats dans les souks"],
    "program": "Place Jemaa el-Fna\nSouk des teinturiers\nThé sur une terrasse",
    "maxParticipants": 8,
    "pricePerPerson": 30000,
    "currency": "MAD",
    "minNoticeHours": 24,
    "images": [
      {
        "id": "6b2e446130a1b2a0d4b9fde4",
        "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
        "cover": true
      }
    ],
    "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
    "guide": {
      "id": "5eed00040000000000000001",
      "firstName": "Hassan",
      "lastName": "Idrissi",
      "city": "Marrakech",
      "ratingAverage": 0,
      "ratingCount": 0
    },
    "ratingAverage": 0,
    "ratingCount": 0,
    "bookingsCount": 0,
    "publishedAt": "2026-12-25T10:24:34.191Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | Unknown, not published, deleted, hidden by MarocSphere, or its guide is not listed | A real "not found" page (HTTP 404 from the server page) |

**Paging and sorting:** not a list.

### `GET /api/public/guides/{id}/experiences`

One guide's published experiences, as cards.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc`, `rating` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/guides/5eed00040000000000000001/experiences?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an experience card](#an-experience-card) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fde1",
      "title": "Les ateliers cachés de la médina",
      "category": "CULTURAL",
      "city": "Marrakech",
      "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b7ff49c9-9641-4a3a-8dbb-1d79da0c7e9d.png",
      "pricePerPerson": 30000,
      "currency": "MAD",
      "durationMinutes": 180,
      "maxParticipants": 8,
      "languages": ["fr", "en"],
      "guide": {
        "id": "5eed00040000000000000001",
        "firstName": "Hassan",
        "lastName": "Idrissi",
        "city": "Marrakech",
        "ratingAverage": 0,
        "ratingCount": 0
      },
      "ratingAverage": 0,
      "ratingCount": 0,
      "publishedAt": "2026-12-25T10:24:34.191Z"
    }
  ],
  "meta": { "total": 3, "page": 1, "limit": 1, "pages": 3 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; `sort` as in the experience list.

## What the frontend must build

- **Screens:** the list with its filters, the experience page, the list on the guide's page.
- **States:** loading, empty, error (with a retry), success; no result (offer to clear the filters).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per category and per language. Suggested names: `EXPERIENCE.ERROR.<CODE>` and `EXPERIENCE.<KEY>`.
- **Rules to respect:** show the guide's rating, not the experience's; show `program` as a list, one step per line.

## What changed for existing screens

Since P1.9 (2026-12-26), MarocSphere can hide an experience: its page answers the same `404` as an experience that is
not published, and the lists leave it out. Nothing to change in the app.
