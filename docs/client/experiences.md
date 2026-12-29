# Experiences on the marketplace

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

An experience is something a guide offers to a small group: a walk, a cooking class, a hike. Each person
pays a fixed price for a session of a fixed length. Visitors see the published experiences of the guides
who are listed, except one that MarocSphere hid: it is gone for everyone, at once.

**Screens that need it:** experience list, experience page, guide page.

## The flow

1. The visitor opens the list → [`GET /api/public/experiences`](#get-apipublicexperiences) → cards, and [`GET /api/public/experiences/filters`](#get-apipublicexperiencesfilters) → what they can filter by. The filters are in the page's address.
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
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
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
| `publishedAt` | string (UTC time) | no | When it went on the marketplace |

```json
{
  "id": "6b2e446130a1b2a0d4b9fde1",
  "title": "Les ateliers cachés de la médina",
  "category": "CULTURAL",
  "city": "Marrakech",
  "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
  "coverSizes": {
    "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
    "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
    "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
  },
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
| `images[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `images[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `images[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `guide` | object | no | Who gives it |
| `guide.id` | string | no | The guide's id |
| `guide.firstName` | string | yes | First name; `null` once the account is closed |
| `guide.lastName` | string | yes | Last name; `null` once the account is closed |
| `guide.city` | string | yes | City |
| `guide.ratingAverage` | number | no | The guide's average rating |
| `guide.ratingCount` | integer | no | The guide's number of reviews |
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
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      }
    }
  ],
  "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
  "coverSizes": {
    "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
    "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
    "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
  },
  "guide": {
    "id": "5eed00040000000000000001",
    "firstName": "Hassan",
    "lastName": "Idrissi",
    "city": "Marrakech",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "bookingsCount": 0,
  "publishedAt": "2026-12-25T10:24:34.191Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/experiences`](#get-apipublicexperiences) | The published experiences, as cards. |
| [`GET /api/public/experiences/filters`](#get-apipublicexperiencesfilters) | The cities, languages and categories to filter by. |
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
| `city` | string | no | none | the whole name; case, accents, spaces and punctuation do not count | One city: `fes` finds "Fès" |
| `language` | string | no | none | a tag like `es` | Given in this language |
| `minPrice` | integer | no | none | centimes | Lowest price, included |
| `maxPrice` | integer | no | none | centimes | Highest price, included |
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc` | Order. With `q` and no `sort`, the best matches come first |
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
      "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "coverSizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      },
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

**Paging and sorting:** paged; `meta.total` is the number of results to show.

### `GET /api/public/experiences/filters`

The cities, languages and categories to filter by.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

No parameters. Each list holds only what visitors can find now, so no choice leads to an empty list on its own.
Two filters together may still find nothing.

**Example request**

```http
GET /api/public/experiences/filters HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.cities[].value` | string | no | A city: send it as `city` |
| `data.cities[].count` | integer | no | How many results it gives, with no other filter |
| `data.languages[].value` | string | no | A language tag: send it as `language` |
| `data.languages[].count` | integer | no | How many results it gives, with no other filter |
| `data.categories[].value` | string | no | A category: send it as `category` |
| `data.categories[].count` | integer | no | How many results it gives, with no other filter |

```json
{
  "success": true,
  "data": {
    "cities": [
      { "value": "Fès", "count": 1 },
      { "value": "Marrakech", "count": 2 }
    ],
    "languages": [
      { "value": "ar", "count": 1 },
      { "value": "en", "count": 2 },
      { "value": "es", "count": 1 },
      { "value": "fr", "count": 3 }
    ],
    "categories": [
      { "value": "CULINARY", "count": 1 },
      { "value": "CULTURAL", "count": 1 },
      { "value": "HISTORICAL", "count": 1 }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Hide the filter lists, keep the page, and try again later |

**Paging and sorting:** not paged. Cities are in alphabetical order; sort languages and categories by their translated name. People typed these texts: the same one written with other capitals, accents, spaces or punctuation is one choice, shown as most of them write it.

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
        "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
        "cover": true,
        "sizes": {
          "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
          "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
          "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
        }
      }
    ],
    "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
    "coverSizes": {
      "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
      "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
      "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
    },
    "guide": {
      "id": "5eed00040000000000000001",
      "firstName": "Hassan",
      "lastName": "Idrissi",
      "city": "Marrakech",
      "ratingAverage": 0,
      "ratingCount": 0
    },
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
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc` | Order |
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
      "coverUrl": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "coverSizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      },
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
- **Filters:** category, city, language, price range, sort; all in the page's address, with a "clear filters" button and the number of results. An address may hold a city that has no experience any more: keep it shown as chosen, with no result.
- **Rules to respect:** show the guide's rating, not the experience's; show `program` as a list, one step per line.

## What changed for existing screens

Since P2.8 (2026-12-28):

- `ratingAverage` and `ratingCount` are gone from the experience card and the experience page (they were always `0`):
  show `guide.ratingAverage` and `guide.ratingCount` instead, beside the guide's name.
- `sort=rating` answers `400 VALIDATION_ERROR`.
- `GET /api/public/experiences/filters` is new.

Since P1.9 (2026-12-26), MarocSphere can hide an experience: its page answers the same `404` as an experience that is
not published, and the lists leave it out. Nothing to change in the app.
