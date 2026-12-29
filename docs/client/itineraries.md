# Itineraries

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (D-207).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client plans a trip: days in order, each with a list of stops. A stop is a landmark, an experience, an
artisan, a guide or a free note. The whole itinerary is saved at once. A trip the assistant drafts
([assistant.md](assistant.md)) is saved the same way. At most 100 itineraries.

**Screens that need it:** "my trips", the trip editor, the public page of a shared trip.

## The flow

1. "My trips" → [`GET /api/client/itineraries`](#get-apiclientitineraries).
2. A new trip → [`POST /api/client/itineraries`](#post-apiclientitineraries) with a title; the days may come later.
3. The editor opens → [`GET /api/client/itineraries/{id}`](#get-apiclientitinerariesid). Adding, moving or removing a day or a stop changes the lists in the page → [`PUT /api/client/itineraries/{id}`](#put-apiclientitinerariesid) sends everything back.
4. They delete it → [`DELETE /api/client/itineraries/{id}`](#delete-apiclientitinerariesid).
5. They share it → [`POST /api/client/itineraries/{id}/share`](#post-apiclientitinerariesidshare) gives a `shareToken`; the site's page `/trips/{shareToken}` reads [`GET /api/public/itineraries/{token}`](#get-apipublicitinerariestoken).
6. They take the link back → [`DELETE /api/client/itineraries/{id}/share`](#delete-apiclientitinerariesidshare).

## A shared trip

Whoever has the link sees the title, the cities and the places, as the trip is now. They never see the client's name,
the dates, the times, the notes or the `NOTE` stops. Say it before the link is made: the title is public.

## Stops

A stop points at a landmark, or at an experience, an artisan or a guide on the marketplace. A stop that was already
saved is kept even when its target is gone.

## An itinerary

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `startDate` | string (`yyyy-MM-dd`) | yes | Date of the first day |
| `endDate` | string (`yyyy-MM-dd`) | yes | Date of the last day; `null` without a `startDate` |
| `notes` | string | yes | Notes on the whole trip |
| `generatedByAi` | boolean | no | Whether the assistant drafted it |
| `days[]` | array of objects | no | The days, in order |
| `days[].number` | integer | no | From 1 |
| `days[].date` | string (`yyyy-MM-dd`) | yes | Its date; `null` without a `startDate` |
| `days[].city` | string | yes | City of the day |
| `days[].note` | string | yes | Note on the day |
| `days[].stops[]` | array of objects | no | The stops, in order |
| `days[].stops[].kind` | string | no | What the stop is; `NOTE` is a free text |
| `days[].stops[].refId` | string | yes | The id of its target; `null` for a `NOTE` |
| `days[].stops[].title` | string | no | The target's current name (its last known name once it is gone), or the note's text |
| `days[].stops[].time` | string | yes | `HH:mm` |
| `days[].stops[].note` | string | yes | A note on the stop |
| `days[].stops[].available` | boolean | no | `false` when the target is gone: show it greyed, without a link |
| `days[].stops[].latitude` | number | yes | For an available landmark |
| `days[].stops[].longitude` | number | yes | For an available landmark |
| `shareToken` | string | yes | The public link's secret; `null` while the trip is private. Also in the list |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe52",
  "title": "Un jour à Marrakech",
  "startDate": "2027-03-01",
  "endDate": "2027-03-01",
  "notes": "Premier voyage au Maroc.",
  "shareToken": null,
  "generatedByAi": false,
  "days": [
    {
      "number": 1,
      "date": "2027-03-01",
      "city": "Marrakech",
      "note": "Arrivée le matin",
      "stops": [
        {
          "kind": "LANDMARK",
          "refId": "5eed00080000000000000001",
          "title": "Place Jemaa el-Fna",
          "time": "10:00",
          "note": null,
          "available": true,
          "latitude": 31.6258,
          "longitude": -7.9891
        },
        {
          "kind": "EXPERIENCE",
          "refId": "5eed000a0000000000000001",
          "title": "Les secrets de la médina",
          "time": "14:00",
          "note": "Réservé",
          "available": true,
          "latitude": null,
          "longitude": null
        },
        {
          "kind": "NOTE",
          "refId": null,
          "title": "Dîner sur une terrasse",
          "time": "20:00",
          "note": null,
          "available": true,
          "latitude": null,
          "longitude": null
        }
      ]
    }
  ],
  "createdAt": "2026-12-25T10:24:43.909Z",
  "updatedAt": "2026-12-25T10:24:43.991Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/itineraries`](#get-apiclientitineraries) | My itineraries, in short, the most recently changed first. |
| [`POST /api/client/itineraries`](#post-apiclientitineraries) | Creates an itinerary. |
| [`GET /api/client/itineraries/{id}`](#get-apiclientitinerariesid) | One of my itineraries. |
| [`PUT /api/client/itineraries/{id}`](#put-apiclientitinerariesid) | Saves the whole itinerary as it is now. |
| [`DELETE /api/client/itineraries/{id}`](#delete-apiclientitinerariesid) | Deletes an itinerary. |
| [`POST /api/client/itineraries/{id}/share`](#post-apiclientitinerariesidshare) | Makes the public link, or answers the one there is. |
| [`DELETE /api/client/itineraries/{id}/share`](#delete-apiclientitinerariesidshare) | The link stops working. |
| [`GET /api/public/itineraries/{token}`](#get-apipublicitinerariestoken) | A shared trip, for whoever has the link. |

### `GET /api/client/itineraries`

My itineraries, in short, the most recently changed first.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/client/itineraries HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].title` | string | no | Title |
| `data[].startDate` | string (`yyyy-MM-dd`) | yes | Date of the first day |
| `data[].endDate` | string (`yyyy-MM-dd`) | yes | Date of the last day |
| `data[].dayCount` | integer | no | Number of days |
| `data[].stopCount` | integer | no | Number of stops |
| `data[].cities` | string array | no | The cities, in order, each once |
| `data[].generatedByAi` | boolean | no | Whether the assistant drafted it |
| `data[].createdAt` | string (UTC time) | no | When it was created |
| `data[].updatedAt` | string (UTC time) | no | When it last changed |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446b30a1b2a0d4b9fe52",
      "title": "Un jour à Marrakech",
      "startDate": "2027-03-01",
      "endDate": "2027-03-01",
      "dayCount": 1,
      "stopCount": 3,
      "cities": ["Marrakech"],
      "generatedByAi": false,
      "createdAt": "2026-12-25T10:24:43.909Z",
      "updatedAt": "2026-12-25T10:24:43.991Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 20, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged; most recently changed first.

### `POST /api/client/itineraries`

Creates an itinerary.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | yes | not blank, ≤ 120 characters | — | Title |
| `startDate` | string (`yyyy-MM-dd`) | no | `yyyy-MM-dd` | none | Date of the first day |
| `notes` | string | no | ≤ 2 000 characters | none | Notes on the whole trip |
| `days` | array of objects | no | ≤ 30 entries | none | The days, in order; may be empty |
| `days[].city` | string | no | ≤ 80 characters | none | City of the day |
| `days[].note` | string | no | ≤ 1 000 characters | none | Note on the day |
| `days[].stops` | array of objects | no | ≤ 20 entries | none | The stops, in order |
| `days[].stops[].kind` | string | yes | `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `NOTE` | — | What the stop is; `NOTE` is a free text |
| `days[].stops[].refId` | string | yes, except for a `NOTE` | must exist, unless the stop was already saved; none for a `NOTE` | none | The landmark's, experience's, artisan's or guide's id |
| `days[].stops[].title` | string | yes for a `NOTE` | ≤ 150 characters | none | The text of a `NOTE`; ignored for the others, which take their target's name |
| `days[].stops[].time` | string | no | `HH:mm` | none | Time of the stop |
| `days[].stops[].note` | string | no | ≤ 1 000 characters | none | A note on the stop |

**Example request**

```http
POST /api/client/itineraries HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "title": "Trois jours à Marrakech",
  "startDate": "2027-03-01",
  "notes": "Premier voyage au Maroc.",
  "days": [
    {
      "city": "Marrakech",
      "note": "Arrivée le matin",
      "stops": [
        { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "time": "10:00" },
        {
          "kind": "EXPERIENCE",
          "refId": "5eed000a0000000000000001",
          "time": "14:00",
          "note": "Réservé"
        },
        { "kind": "NOTE", "title": "Dîner sur une terrasse", "time": "20:00" }
      ]
    }
  ]
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an itinerary](#an-itinerary) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe52",
    "title": "Trois jours à Marrakech",
    "startDate": "2027-03-01",
    "endDate": "2027-03-01",
    "notes": "Premier voyage au Maroc.",
    "generatedByAi": false,
    "days": [
      {
        "number": 1,
        "date": "2027-03-01",
        "city": "Marrakech",
        "note": "Arrivée le matin",
        "stops": [
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000001",
            "title": "Place Jemaa el-Fna",
            "time": "10:00",
            "note": null,
            "available": true,
            "latitude": 31.6258,
            "longitude": -7.9891
          },
          {
            "kind": "EXPERIENCE",
            "refId": "5eed000a0000000000000001",
            "title": "Les secrets de la médina",
            "time": "14:00",
            "note": "Réservé",
            "available": true,
            "latitude": null,
            "longitude": null
          },
          {
            "kind": "NOTE",
            "refId": null,
            "title": "Dîner sur une terrasse",
            "time": "20:00",
            "note": null,
            "available": true,
            "latitude": null,
            "longitude": null
          }
        ]
      }
    ],
    "createdAt": "2026-12-25T10:24:43.909Z",
    "updatedAt": "2026-12-25T10:24:43.909Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong; a stop is named by its path (`days[0].stops[1].refId`) | Mark the stop |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 409 | `ITINERARY_LIMIT_REACHED` | Already 100 itineraries | Ask to delete some |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "88ca8a92-6bc9-4b33-b80b-801fdc45cf83",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "days[0].stops[0].refId": "Nothing on the marketplace has this id" } }
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/client/itineraries/{id}`

One of my itineraries.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The itinerary |

**Example request**

```http
GET /api/client/itineraries/6b2e446b30a1b2a0d4b9fe52 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an itinerary](#an-itinerary) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe52",
    "title": "Un jour à Marrakech",
    "startDate": "2027-03-01",
    "endDate": "2027-03-01",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such itinerary of mine | Back to my trips |

**Paging and sorting:** not a list.

### `PUT /api/client/itineraries/{id}`

Saves the whole itinerary as it is now.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None; `generatedByAi` never changes |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The itinerary |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | yes | not blank, ≤ 120 characters | — | Title |
| `startDate` | string (`yyyy-MM-dd`) | no | `yyyy-MM-dd` | none | Date of the first day |
| `notes` | string | no | ≤ 2 000 characters | none | Notes on the whole trip |
| `days` | array of objects | no | ≤ 30 entries | none | The days, in order; may be empty |
| `days[].city` | string | no | ≤ 80 characters | none | City of the day |
| `days[].note` | string | no | ≤ 1 000 characters | none | Note on the day |
| `days[].stops` | array of objects | no | ≤ 20 entries | none | The stops, in order |
| `days[].stops[].kind` | string | yes | `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `NOTE` | — | What the stop is; `NOTE` is a free text |
| `days[].stops[].refId` | string | yes, except for a `NOTE` | must exist, unless the stop was already saved; none for a `NOTE` | none | The landmark's, experience's, artisan's or guide's id |
| `days[].stops[].title` | string | yes for a `NOTE` | ≤ 150 characters | none | The text of a `NOTE`; ignored for the others, which take their target's name |
| `days[].stops[].time` | string | no | `HH:mm` | none | Time of the stop |
| `days[].stops[].note` | string | no | ≤ 1 000 characters | none | A note on the stop |

**Example request**

```http
PUT /api/client/itineraries/6b2e446b30a1b2a0d4b9fe52 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "title": "Un jour à Marrakech",
  "startDate": "2027-03-01",
  "notes": "Premier voyage au Maroc.",
  "days": [
    {
      "city": "Marrakech",
      "note": "Arrivée le matin",
      "stops": [
        { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "time": "10:00" },
        {
          "kind": "EXPERIENCE",
          "refId": "5eed000a0000000000000001",
          "time": "14:00",
          "note": "Réservé"
        },
        { "kind": "NOTE", "title": "Dîner sur une terrasse", "time": "20:00" }
      ]
    }
  ]
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an itinerary](#an-itinerary) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe52",
    "title": "Un jour à Marrakech",
    "startDate": "2027-03-01",
    "endDate": "2027-03-01",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong; a stop is named by its path (`days[0].stops[1].refId`) | Mark the stop |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such itinerary of mine | Back to my trips |
| 409 | `CONFLICT` | It was saved from two places at the same moment: only one is kept | Reload it, then let them save again |

**Paging and sorting:** not a list.

### `DELETE /api/client/itineraries/{id}`

Deletes an itinerary.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The itinerary |

**Example request**

```http
DELETE /api/client/itineraries/6b2e446b30a1b2a0d4b9fe52 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Itinerary deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Itinerary deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such itinerary of mine | Back to my trips |

**Paging and sorting:** not a list.

### `POST /api/client/itineraries/{id}/share`

Makes the public link, or answers the one there is. No body.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Whoever has the link can open the trip |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The itinerary |

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `shareToken` | string (22 characters) | no | The end of the page's address: `/trips/{shareToken}` |

```json
{ "success": true, "data": { "shareToken": "q3J0mYb1T5eZ8v0hWc2RkA" } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such itinerary of mine | Back to my trips |
| 409 | `CONFLICT` | The itinerary was saved elsewhere at the same moment | Offer to try again |

### `DELETE /api/client/itineraries/{id}/share`

The link stops working at once. Sharing again makes another one. Nothing happens to a trip that is not shared.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The old link answers `404` |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The itinerary |

**Success: `200 OK`**

```json
{ "success": true, "data": null, "message": "The link no longer works" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such itinerary of mine | Back to my trips |
| 409 | `CONFLICT` | The itinerary was saved elsewhere at the same moment | Offer to try again |

### `GET /api/public/itineraries/{token}`

A shared trip, for whoever has the link.

| | |
|---|---|
| Who may call it | Everyone |
| Authentication | None |
| Rate limit | The public lists' ([basics.md](basics.md)) |
| Side effects | None |

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `title` | string | no | Title |
| `days[].number` | integer | no | From 1 |
| `days[].city` | string | yes | City of the day |
| `days[].stops[].kind` | string | no | `LANDMARK`, `EXPERIENCE`, `ARTISAN` or `GUIDE` |
| `days[].stops[].refId` | string | no | The id of its target |
| `days[].stops[].title` | string | no | The target's current name; a target that is gone is not in the list |
| `days[].stops[].latitude` | number | yes | A landmark's, or the point an artisan or a guide agreed to show |
| `days[].stops[].longitude` | number | yes | The same |

```json
{
  "success": true,
  "data": {
    "title": "Un jour à Marrakech",
    "days": [
      {
        "number": 1,
        "city": "Marrakech",
        "stops": [
          { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "title": "Place Jemaa el-Fna", "latitude": 31.6258, "longitude": -7.9891 }
        ]
      }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | No trip is shared by this link, or no longer | Say so, and offer to plan a trip |
| 429 | `RATE_LIMITED` | Too many requests | Wait `details.retryAfterSeconds` |

## What the frontend must build

- **Screens:** the list, the editor, the day on a map (`latitude` / `longitude` of the landmarks).
- **States:** loading, empty, error (with a retry), success; no trip yet, unsaved changes, a stop that is gone (`available` is `false`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ITINERARY_LIMIT_REACHED`), and the texts of the
  screens. Suggested names: `ITINERARY.ERROR.<CODE>` and `ITINERARY.<KEY>`.
- **Rules to respect:** at most 30 days and 20 stops a day: say so before the server refuses.

## What changed for existing screens

2026-12-29 (D-207): a trip can be shared by a link; new field `shareToken`.

2026-12-26 (P1.15): `PUT /api/client/itineraries/{id}` answers `409 CONFLICT` when the itinerary is saved from two
places at the same moment (it was a `500`): offer to reload it.
