# My experiences

> For: partner-dash (guides). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

An experience is something a guide offers to a small group: a walk, a cooking class, a hike, at a fixed
price per person. It starts as a draft. Visitors see it once it is published **and** the guide is on the
marketplace ([guide-profile.md](guide-profile.md)): `onMarketplace` says so.

**Screens that need it:** experience list, experience form, image manager.

## The flow

1. The list → [`GET /api/guide/experiences`](#get-apiguideexperiences), with a filter on `status`.
2. A new experience → [`POST /api/guide/experiences`](#post-apiguideexperiences): a title and a category are enough for a draft.
3. They add images → [`POST /api/guide/experiences/{id}/images`](#post-apiguideexperiencesidimages).
4. `publishProblems` is empty → [`POST /api/guide/experiences/{id}/publish`](#post-apiguideexperiencesidpublish). Otherwise show the problems beside the button.
5. They set the opening hours, without which nobody can book: [availability.md](availability.md).
6. They edit → [`PUT /api/guide/experiences/{id}`](#put-apiguideexperiencesid) with the **whole** experience; take it out → [`POST /api/guide/experiences/{id}/unpublish`](#post-apiguideexperiencesidunpublish).

## Rules

- Publishing needs `city`, `meetingPoint`, `durationMinutes`, `maxParticipants` and `pricePerPerson`. An
  image is not required.
- A published experience must stay publishable: take it out before clearing one of those fields.
- Prices are in centimes of MAD.
- **Hidden by MarocSphere:** staff can hide an experience, whatever its `status`; `hiddenAt` is then set and
  `hiddenReason` says why. Visitors no longer see it. The guide can still edit it, take it out or delete it, but
  not publish it, and editing does not bring it back: only MarocSphere can show it again. It then has the `status`
  the guide left. Bookings already made or being paid go on. To discuss it: [support-chat.md](support-chat.md).

## An experience

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `description` | string | yes | Description |
| `category` | string | no | Category. One of `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `city` | string | yes | City |
| `meetingPoint` | string | yes | Where the group meets |
| `durationMinutes` | integer | yes | Length of one session |
| `languages` | string array | no | Languages it is given in |
| `included` | string array | no | What the price includes |
| `notIncluded` | string array | no | What it does not include |
| `program` | string | yes | The steps, one per line: show each line as a step |
| `maxParticipants` | integer | yes | Seats per session |
| `pricePerPerson` | integer | yes | Price per person in centimes |
| `currency` | string | no | Always `MAD` |
| `minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` or `UNPUBLISHED` (taken out) |
| `publishedAt` | string (UTC time) | yes | When it last went on the marketplace |
| `onMarketplace` | boolean | no | Whether visitors see it now: published, not hidden by MarocSphere, and the guide listed |
| `publishProblems` | string array | no | What is missing to publish it, in English sentences; empty when nothing is. It does not say that MarocSphere hides it: see `hiddenAt` |
| `hiddenAt` | string (UTC time) | yes | Since when MarocSphere hides it; `null` when it does not |
| `hiddenReason` | string | yes | Why, as staff wrote it: show it as it is, there is no translation |
| `images[]` | array of objects | no | The images, in display order |
| `images[].id` | string | no | The image's id |
| `images[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `images[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `images[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `bookingsCount` | integer | no | Sessions that took place |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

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
  "status": "PUBLISHED",
  "publishedAt": "2026-12-25T10:24:34.039Z",
  "onMarketplace": true,
  "publishProblems": [],
  "hiddenAt": null,
  "hiddenReason": null,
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
  "bookingsCount": 0,
  "createdAt": "2026-12-25T10:24:33.622Z",
  "updatedAt": "2026-12-25T10:24:34.039Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/guide/experiences`](#get-apiguideexperiences) | My experiences, newest first, drafts included. |
| [`POST /api/guide/experiences`](#post-apiguideexperiences) | Creates a draft. |
| [`GET /api/guide/experiences/{id}`](#get-apiguideexperiencesid) | One of my experiences. |
| [`PUT /api/guide/experiences/{id}`](#put-apiguideexperiencesid) | Saves the whole experience: a field left out is cleared. |
| [`DELETE /api/guide/experiences/{id}`](#delete-apiguideexperiencesid) | Deletes an experience. |
| [`POST /api/guide/experiences/{id}/publish`](#post-apiguideexperiencesidpublish) | Publishes it. |
| [`POST /api/guide/experiences/{id}/unpublish`](#post-apiguideexperiencesidunpublish) | Takes it out of the marketplace. |
| [`GET /api/guide/experiences/{id}/images`](#get-apiguideexperiencesidimages) | The images of one experience, in display order. |
| [`POST /api/guide/experiences/{id}/images`](#post-apiguideexperiencesidimages) | Uploads an image. |
| [`PUT /api/guide/experiences/{id}/images/order`](#put-apiguideexperiencesidimagesorder) | Puts the images in a new order. |
| [`PUT /api/guide/experiences/{id}/images/{imageId}`](#put-apiguideexperiencesidimagesimageid) | Replaces an image's file; it keeps its id, its place and its cover flag. |
| [`PUT /api/guide/experiences/{id}/images/{imageId}/cover`](#put-apiguideexperiencesidimagesimageidcover) | Makes an image the cover, the one shown on cards. |
| [`DELETE /api/guide/experiences/{id}/images/{imageId}`](#delete-apiguideexperiencesidimagesimageid) | Removes an image. |

### `GET /api/guide/experiences`

My experiences, newest first, drafts included.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `DRAFT`, `PUBLISHED`, `UNPUBLISHED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/guide/experiences?status=PUBLISHED&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an experience](#an-experience) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed000a0000000000000001",
      "title": "Les secrets de la médina",
      "category": "CULTURAL",
      "status": "PUBLISHED",
      "onMarketplace": true,
      "coverUrl": null,
      "coverSizes": null,
      "publishProblems": [],
      "…": "the other fields, as above"
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `POST /api/guide/experiences`

Creates a draft.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None: visitors do not see it |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | yes | not blank, ≤ 120 characters | — | Title |
| `description` | string | no | ≤ 5 000 characters | none | Description |
| `category` | string | yes | `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` | — | Category |
| `city` | string | to publish | ≤ 80 characters | none | City |
| `meetingPoint` | string | to publish | ≤ 300 characters | none | Where the group meets, in the guide's words. Visitors see it: a public place, not a home address |
| `durationMinutes` | integer | to publish | 15 to 720 | none | Length of one session |
| `languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages it is given in |
| `included` | string array | no | ≤ 20 entries; each ≤ 200 characters | none | What the price includes |
| `notIncluded` | string array | no | ≤ 20 entries; each ≤ 200 characters | none | What it does not include |
| `program` | string | no | ≤ 5 000 characters | none | The steps, one per line |
| `maxParticipants` | integer | to publish | 1 to 50 | none | Seats per session |
| `pricePerPerson` | integer | to publish | 100 to 10 000 000 | none | Price per person in centimes |
| `minNoticeHours` | integer | no | 0 to 168 | `24` | How long before a session it can still be booked, in hours |

**Example request**

```http
POST /api/guide/experiences HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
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
  "minNoticeHours": 24
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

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
    "status": "DRAFT",
    "publishedAt": null,
    "onMarketplace": false,
    "publishProblems": [],
    "hiddenAt": null,
    "hiddenReason": null,
    "images": [],
    "coverUrl": null,
    "coverSizes": null,
    "bookingsCount": 0,
    "createdAt": "2026-12-25T10:24:33.622Z",
    "updatedAt": "2026-12-25T10:24:33.622Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** not a list.

### `GET /api/guide/experiences/{id}`

One of my experiences.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Example request**

```http
GET /api/guide/experiences/6b2e446130a1b2a0d4b9fde1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde1",
    "title": "Les ateliers cachés de la médina",
    "status": "PUBLISHED",
    "onMarketplace": true,
    "publishProblems": [],
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |

**Paging and sorting:** not a list.

### `PUT /api/guide/experiences/{id}`

Saves the whole experience: a field left out is cleared. Images are not touched.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see the change at once; bookings already made keep their price |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | yes | not blank, ≤ 120 characters | — | Title |
| `description` | string | no | ≤ 5 000 characters | none | Description |
| `category` | string | yes | `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` | — | Category |
| `city` | string | to publish | ≤ 80 characters | none | City |
| `meetingPoint` | string | to publish | ≤ 300 characters | none | Where the group meets, in the guide's words. Visitors see it: a public place, not a home address |
| `durationMinutes` | integer | to publish | 15 to 720 | none | Length of one session |
| `languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages it is given in |
| `included` | string array | no | ≤ 20 entries; each ≤ 200 characters | none | What the price includes |
| `notIncluded` | string array | no | ≤ 20 entries; each ≤ 200 characters | none | What it does not include |
| `program` | string | no | ≤ 5 000 characters | none | The steps, one per line |
| `maxParticipants` | integer | to publish | 1 to 50 | none | Seats per session |
| `pricePerPerson` | integer | to publish | 100 to 10 000 000 | none | Price per person in centimes |
| `minNoticeHours` | integer | no | 0 to 168 | `24` | How long before a session it can still be booked, in hours |

**Example request**

```http
PUT /api/guide/experiences/6b2e446130a1b2a0d4b9fde1 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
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
  "minNoticeHours": 24
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde1",
    "title": "Les ateliers cachés de la médina",
    "status": "DRAFT",
    "onMarketplace": false,
    "publishProblems": [],
    "updatedAt": "2026-12-25T10:24:33.996Z",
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
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `EXPERIENCE_NOT_PUBLISHABLE` | It is published and this change would clear something publishing needs | "Take it out of the marketplace first" |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `DELETE /api/guide/experiences/{id}`

Deletes an experience. It cannot be undone.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It leaves the marketplace; its image files are deleted; bookings already made stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Example request**

```http
DELETE /api/guide/experiences/6b2e446130a1b2a0d4b9fde2 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Experience deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Experience deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `POST /api/guide/experiences/{id}/publish`

Publishes it. Publishing twice changes nothing.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see it at once, if the guide is on the marketplace |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body:** none.

**Example request**

```http
POST /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/publish HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde1",
    "title": "Les ateliers cachés de la médina",
    "status": "PUBLISHED",
    "publishedAt": "2026-12-25T10:24:34.039Z",
    "onMarketplace": true,
    "publishProblems": [],
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 403 | `EMAIL_NOT_VERIFIED` | The person has not confirmed their email address yet: nothing was done | "Confirm your address first", with "Send again" ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `EXPERIENCE_HIDDEN` | MarocSphere hides it, even if its `status` is already `PUBLISHED` | Show `hiddenReason` and a link to the support chat |
| 409 | `EXPERIENCE_NOT_PUBLISHABLE` | Something is missing: `details.problems` lists it, as `publishProblems` does | List what is missing |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 EXPERIENCE_HIDDEN`:

```json
{
  "success": false,
  "requestId": "627f08d2-f2c3-45df-9d94-fd0ee7c205bc",
  "error": {
    "code": "EXPERIENCE_HIDDEN",
    "message": "MarocSphere hid this experience: it cannot be published until it is shown again",
    "statusCode": 409
  }
}
```

Example, `409 EXPERIENCE_NOT_PUBLISHABLE`:

```json
{
  "success": false,
  "requestId": "30fbed05-238f-4797-93de-0882544ca5b9",
  "error": {
    "code": "EXPERIENCE_NOT_PUBLISHABLE",
    "message": "The experience is missing what a published experience needs",
    "statusCode": 409,
    "details": {
      "problems": [
        "Say in which city the experience takes place", "Say where the group meets",
        "Set the duration", "Set the maximum number of participants", "Set the price per person"
      ]
    }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/guide/experiences/{id}/unpublish`

Takes it out of the marketplace. It can be published again.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors no longer see it; bookings already made stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body:** none.

**Example request**

```http
POST /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/unpublish HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde1",
    "title": "Les ateliers cachés de la médina",
    "status": "UNPUBLISHED",
    "publishedAt": "2026-12-25T10:24:34.039Z",
    "onMarketplace": false,
    "publishProblems": [],
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `GET /api/guide/experiences/{id}/images`

The images of one experience, in display order.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Example request**

```http
GET /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fde3",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/8b7e656c-329a-4347-94bb-5b9aa34ad3f7.webp", "width": 480, "height": 480 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b001a2cd-f9c9-47bd-acd2-f40cf6da13ec.webp", "width": 960, "height": 960 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp", "width": 1600, "height": 1600 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fde4",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |

**Paging and sorting:** a short list, not paged.

### `POST /api/guide/experiences/{id}/images`

Uploads an image. It goes to the end of the list.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 60 photo uploads in 10 minutes per account ([basics.md](basics.md#limits)) |
| Side effects | The first image becomes the cover |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `cover` | boolean | no | `false` | `true`, `false` | Make the new image the cover |

**Body** (`multipart/form-data`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `file` | file | yes | JPEG, PNG or WebP, ≤ 10 MB, ≤ 50 million pixels (25 for a progressive JPEG); the type is read from the content | — | The photo, as the phone took it: the API turns it the right way up and makes the three sizes ([photos.md](photos.md)) |

Do not set the `Content-Type` header yourself: the browser adds the boundary.

```js
const form = new FormData();
form.append('file', input.files[0]);
```

**Example request**

```http
POST /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images HTTP/1.1
Host: api.marocsphere.com
Content-Type: multipart/form-data; boundary=…

(the file, in the field `file`)
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The new image |
| `data.id` | string | no | The image's id |
| `data.url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data.cover` | boolean | no | Whether it is the cover, shown on cards |
| `data.sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde3",
    "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp",
    "cover": true,
    "sizes": {
      "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/8b7e656c-329a-4347-94bb-5b9aa34ad3f7.webp", "width": 480, "height": 480 },
      "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b001a2cd-f9c9-47bd-acd2-f40cf6da13ec.webp", "width": 960, "height": 960 },
      "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp", "width": 1600, "height": 1600 }
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | No `file`, or an empty one: `details.fields.file` | "Choose an image" |
| 400 | `UPLOAD_NOT_AN_IMAGE` | The file is not a JPEG, PNG or WebP image (read from its content) | Say which types are accepted |
| 400 | `UPLOAD_IMAGE_UNREADABLE` | An image, but damaged, cut, animated (WebP) or in colours for print (CMYK) | "This photo cannot be read. Save it again as a JPEG, or choose another one" |
| 400 | `UPLOAD_IMAGE_TOO_MANY_PIXELS` | More than 50 million pixels (25 million for a progressive JPEG). `details`: `width`, `height`, `maxMegapixels` | "This photo is too large (… × …). Make it smaller, or choose another one" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `CONFLICT` | The experience was changed at the same moment elsewhere | Reload it, then let the person try again |
| 409 | `EXPERIENCE_IMAGE_LIMIT_REACHED` | The experience already has 10 images | Say the limit; hide the upload button at 10 |
| 413 | `UPLOAD_TOO_LARGE` | The file is over 10 MB | Say the limit; best checked before sending |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not `multipart/form-data` | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many uploads | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |
| 503 | `UPLOAD_BUSY` | Too many photos arrived at once and this one did not get its turn within 45 seconds: nothing changed | "Many photos are being sent. Try again in a minute" |
| 503 | `STORAGE_UNAVAILABLE` | The file store did not answer: nothing changed | "Try again" |

**Paging and sorting:** not a list.

### `PUT /api/guide/experiences/{id}/images/order`

Puts the images in a new order.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `imageIds` | string array | yes | — | — | Every image id of the item, each exactly once, in the new order |

**Example request**

```http
PUT /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images/order HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "imageIds": ["6b2e446130a1b2a0d4b9fde4", "6b2e446130a1b2a0d4b9fde3"] }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | array of objects | no | The images in their new order |
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fde4",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fde3",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/8b7e656c-329a-4347-94bb-5b9aa34ad3f7.webp", "width": 480, "height": 480 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/b001a2cd-f9c9-47bd-acd2-f40cf6da13ec.webp", "width": 960, "height": 960 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/28dc9360-fe8a-4050-a4c7-8bf3b36cd697.webp", "width": 1600, "height": 1600 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | The list is not every image id exactly once: `details.fields.imageIds` | Reload the images |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `CONFLICT` | The experience was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** a short list, not paged.

### `PUT /api/guide/experiences/{id}/images/{imageId}`

Replaces an image's file; it keeps its id, its place and its cover flag.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 60 photo uploads in 10 minutes per account ([basics.md](basics.md#limits)) |
| Side effects | The old file is deleted; the `url` changes |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |
| `imageId` | string (24 hex characters) | The image |

**Body** (`multipart/form-data`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `file` | file | yes | JPEG, PNG or WebP, ≤ 10 MB, ≤ 50 million pixels (25 for a progressive JPEG); the type is read from the content | — | The photo, as the phone took it: the API turns it the right way up and makes the three sizes ([photos.md](photos.md)) |

**Example request**

```http
PUT /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images/6b2e446130a1b2a0d4b9fde3 HTTP/1.1
Host: api.marocsphere.com
Content-Type: multipart/form-data; boundary=…

(the file, in the field `file`)
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The image, with its new `url` |
| `data.id` | string | no | The image's id |
| `data.url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data.cover` | boolean | no | Whether it is the cover, shown on cards |
| `data.sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fde3",
    "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/4f05ce20-3569-4004-b66a-c59d908f21e5.webp",
    "cover": true,
    "sizes": {
      "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/45b649a4-e629-412c-8a25-604a08c27d5c.webp", "width": 480, "height": 480 },
      "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/73c8d54f-94b6-43c0-9544-5ae15276486e.webp", "width": 960, "height": 960 },
      "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/4f05ce20-3569-4004-b66a-c59d908f21e5.webp", "width": 1600, "height": 1600 }
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | No `file`, or an empty one: `details.fields.file` | "Choose an image" |
| 400 | `UPLOAD_NOT_AN_IMAGE` | The file is not a JPEG, PNG or WebP image (read from its content) | Say which types are accepted |
| 400 | `UPLOAD_IMAGE_UNREADABLE` | An image, but damaged, cut, animated (WebP) or in colours for print (CMYK) | "This photo cannot be read. Save it again as a JPEG, or choose another one" |
| 400 | `UPLOAD_IMAGE_TOO_MANY_PIXELS` | More than 50 million pixels (25 million for a progressive JPEG). `details`: `width`, `height`, `maxMegapixels` | "This photo is too large (… × …). Make it smaller, or choose another one" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The experience was changed at the same moment elsewhere | Reload it, then let the person try again |
| 413 | `UPLOAD_TOO_LARGE` | The file is over 10 MB | Say the limit; best checked before sending |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not `multipart/form-data` | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many uploads | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |
| 503 | `UPLOAD_BUSY` | Too many photos arrived at once and this one did not get its turn within 45 seconds: nothing changed | "Many photos are being sent. Try again in a minute" |
| 503 | `STORAGE_UNAVAILABLE` | The file store did not answer: nothing changed | "Try again" |

**Paging and sorting:** not a list.

### `PUT /api/guide/experiences/{id}/images/{imageId}/cover`

Makes an image the cover, the one shown on cards.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The previous cover loses the flag |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |
| `imageId` | string (24 hex characters) | The image |

**Body:** none.

**Example request**

```http
PUT /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images/6b2e446130a1b2a0d4b9fde4/cover HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | array of objects | no | All the images |
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fde4",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/1ca102d8-44ae-4778-b512-8b62cdb39c25.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/70cb0895-84f5-48f8-8c9b-dde35840e728.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/a750cb69-24a9-4737-b6a1-c169cdb73005.webp", "width": 1600, "height": 1200 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fde3",
      "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/4f05ce20-3569-4004-b66a-c59d908f21e5.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/45b649a4-e629-412c-8a25-604a08c27d5c.webp", "width": 480, "height": 480 },
        "page": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/73c8d54f-94b6-43c0-9544-5ae15276486e.webp", "width": 960, "height": 960 },
        "full": { "url": "https://images.marocsphere.com/experiences/6b2e446130a1b2a0d4b9fde1/4f05ce20-3569-4004-b66a-c59d908f21e5.webp", "width": 1600, "height": 1600 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The experience was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** a short list, not paged.

### `DELETE /api/guide/experiences/{id}/images/{imageId}`

Removes an image.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its file is deleted; when it was the cover, the first image left becomes the cover |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |
| `imageId` | string (24 hex characters) | The image |

**Example request**

```http
DELETE /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/images/6b2e446130a1b2a0d4b9fde3 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Image deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Image deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The experience was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list, the form, the image manager (upload, order, cover, replace, remove).
- **States:** loading, empty, error (with a retry), success; a photo being sent (a few seconds each: show it, and send several one after the other); no experience yet, draft with what is missing, published but the guide is not on the marketplace, hidden by MarocSphere, 10 images reached.
- **Hidden by MarocSphere** (`hiddenAt` is set): on the list, a mark on the line; on its page, "Hidden by MarocSphere since …" with
  `hiddenReason`, and the publish button disabled. The two notifications: [notifications.md](notifications.md).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`EXPERIENCE_IMAGE_LIMIT_REACHED`, `EXPERIENCE_NOT_PUBLISHABLE`, `EXPERIENCE_HIDDEN`, `UPLOAD_NOT_AN_IMAGE`, `UPLOAD_IMAGE_UNREADABLE`, `UPLOAD_IMAGE_TOO_MANY_PIXELS`, `UPLOAD_BUSY`), and the texts of the
  screens, including one text per category and status; `publishProblems` is in English: show your own text. Suggested names: `EXPERIENCE.ERROR.<CODE>` and `EXPERIENCE.<KEY>`.
- **Rules to respect:** type prices in dirhams and send centimes; send the whole experience on save; ask before deleting.

## What changed for existing screens

Since P5.2 (2026-12-29), each photo has three `sizes`, and the cover `coverSizes`: show `card` in the list and the image manager
([photos.md](photos.md)). An upload lasts a few seconds more, and three new errors exist: `UPLOAD_BUSY`, `UPLOAD_IMAGE_UNREADABLE`,
`UPLOAD_IMAGE_TOO_MANY_PIXELS`. The photo as it was sent is no longer published. Today's code keeps working.

Since P2.8 (2026-12-28), `ratingAverage` and `ratingCount` are gone: they were always `0`, experiences have no rating of their own.

Two new fields, `hiddenAt` and `hiddenReason`, and one new error when publishing, `EXPERIENCE_HIDDEN` (P1.9). Today's
code keeps working; until the screens show them, a hidden experience looks published with `onMarketplace` at `false`, and no reason.
