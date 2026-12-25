# Opening hours

> For: partner-dash (artisans and guides). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Each workshop, each experience and the private tour has its own week of opening hours, and its days off.
Visitors can only book inside them. Without opening hours nothing can be booked. An artisan or guide
gives one session at a time: a booked time disappears from all their offers.

**Screens that need it:** opening hours page of a workshop, an experience, the private tour.

## The flow

1. The page opens → the `GET` of that offer → its week; `weekly` is empty when none is set yet.
2. The person edits the week and the days off, then saves the whole of it → the `PUT` of that offer.
3. What visitors see changes at once; bookings already made stay.

## Rules

- Times are Morocco time, on a quarter hour (`09:00`, `17:45`).
- A window ends after it starts, the same day, and holds at least one session: the workshop's or
  experience's length, or the private tour's `minHours`.
- Two windows of the same day do not overlap.
- Sessions follow one another from the start of each window.
- An empty `weekly` closes bookings.
- The hours can be set on a draft too: nobody can book it before it is on the marketplace.

## The opening hours

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `offeringType` | string | no | What it is the week of: a workshop, an experience, or the private tour (`GUIDE`) |
| `offeringId` | string | no | The product, experience or guide id |
| `timezone` | string | no | Always `Africa/Casablanca`: the windows are in this time |
| `weekly[]` | array of objects | no | The windows, sorted by day then start; empty when none is set |
| `weekly[].dayOfWeek` | integer | no | `0` is Sunday, `6` Saturday |
| `weekly[].start` | string | no | Opening, `HH:mm` |
| `weekly[].end` | string | no | Closing, `HH:mm` |
| `blockedDates` | string array | no | Days off, as `yyyy-MM-dd` |
| `updatedAt` | string (UTC time) | yes | When it was last saved; `null` when it never was |

```json
{
  "offeringType": "WORKSHOP",
  "offeringId": "6b2e446030a1b2a0d4b9fddc",
  "timezone": "Africa/Casablanca",
  "weekly": [
    { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
    { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
  ],
  "blockedDates": ["2027-01-14"],
  "updatedAt": "2026-12-25T10:24:33.543Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/products/{id}/availability`](#get-apiartisanproductsidavailability) | The opening hours of one of my workshops. |
| [`PUT /api/artisan/products/{id}/availability`](#put-apiartisanproductsidavailability) | Replaces the opening hours of one of my workshops. |
| [`GET /api/guide/experiences/{id}/availability`](#get-apiguideexperiencesidavailability) | The opening hours of one of my experiences. |
| [`PUT /api/guide/experiences/{id}/availability`](#put-apiguideexperiencesidavailability) | Replaces the opening hours of one of my experiences. |
| [`GET /api/guide/private-tour/availability`](#get-apiguideprivate-touravailability) | The opening hours of my private tour. |
| [`PUT /api/guide/private-tour/availability`](#put-apiguideprivate-touravailability) | Replaces the opening hours of my private tour. |

### `GET /api/artisan/products/{id}/availability`

The opening hours of one of my workshops.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
GET /api/artisan/products/6b2e446030a1b2a0d4b9fddc/availability HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "WORKSHOP",
    "offeringId": "6b2e446030a1b2a0d4b9fddc",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
      { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
    ],
    "blockedDates": ["2027-01-14"],
    "updatedAt": "2026-12-25T10:24:33.543Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |

**Paging and sorting:** not a list.

### `PUT /api/artisan/products/{id}/availability`

Replaces the opening hours of one of my workshops.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Changes what visitors can book; bookings already made stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `weekly` | array of objects | yes | ≤ 35 entries | — | The opening windows of a week. An empty list closes bookings; bookings already made stay |
| `weekly[].dayOfWeek` | integer | yes | 0 to 6 | — | `0` is Sunday, `6` Saturday (as JavaScript's `getDay()`) |
| `weekly[].start` | string | yes | `HH:mm`, on a quarter hour | — | Opening, Morocco time |
| `weekly[].end` | string | yes | `HH:mm`, on a quarter hour; after `start`; at least one session long | — | Closing, the same day |
| `blockedDates` | string array (`yyyy-MM-dd`) | no | ≤ 366 entries | none | Days off, as `yyyy-MM-dd`; past dates are dropped |

The windows are checked together: `details.fields` can hold several of them, by their place in the list
(`weekly[1]` overlaps another window, `weekly[3].end` is before the start or too close to it).

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc/availability HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "weekly": [
    { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
    { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
  ],
  "blockedDates": ["2027-01-14"]
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "WORKSHOP",
    "offeringId": "6b2e446030a1b2a0d4b9fddc",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
      { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
    ],
    "blockedDates": ["2027-01-14"],
    "updatedAt": "2026-12-25T10:24:33.543Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A window is wrong: ends before it starts, is shorter than one session, overlaps another one, or is not on a quarter hour | Show each message beside its window |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `CONFLICT` | Saved at the same moment from another tab | Reload it, then let the person try again |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "742bd00d-99da-471a-a425-644b2d11dc33",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": {
      "fields": {
        "weekly[2].end": "The window is shorter than one session (180 min)",
        "weekly[1]": "Overlaps another window of the same day"
      }
    }
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/guide/experiences/{id}/availability`

The opening hours of one of my experiences.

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
GET /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/availability HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "EXPERIENCE",
    "offeringId": "6b2e446130a1b2a0d4b9fde1",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
      { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
    ],
    "blockedDates": ["2027-01-14"],
    "updatedAt": "2026-12-25T10:24:34.235Z"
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

### `PUT /api/guide/experiences/{id}/availability`

Replaces the opening hours of one of my experiences.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Changes what visitors can book; bookings already made stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `weekly` | array of objects | yes | ≤ 35 entries | — | The opening windows of a week. An empty list closes bookings; bookings already made stay |
| `weekly[].dayOfWeek` | integer | yes | 0 to 6 | — | `0` is Sunday, `6` Saturday (as JavaScript's `getDay()`) |
| `weekly[].start` | string | yes | `HH:mm`, on a quarter hour | — | Opening, Morocco time |
| `weekly[].end` | string | yes | `HH:mm`, on a quarter hour; after `start`; at least one session long | — | Closing, the same day |
| `blockedDates` | string array (`yyyy-MM-dd`) | no | ≤ 366 entries | none | Days off, as `yyyy-MM-dd`; past dates are dropped |

The windows are checked together: `details.fields` can hold several of them, by their place in the list
(`weekly[1]` overlaps another window, `weekly[3].end` is before the start or too close to it).

**Example request**

```http
PUT /api/guide/experiences/6b2e446130a1b2a0d4b9fde1/availability HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "weekly": [
    { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
    { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
  ],
  "blockedDates": ["2027-01-14"]
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "EXPERIENCE",
    "offeringId": "6b2e446130a1b2a0d4b9fde1",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "09:00", "end": "13:00" },
      { "dayOfWeek": 6, "start": "09:00", "end": "12:00" }
    ],
    "blockedDates": ["2027-01-14"],
    "updatedAt": "2026-12-25T10:24:34.235Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A window is wrong: ends before it starts, is shorter than one session, overlaps another one, or is not on a quarter hour | Show each message beside its window |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience of mine | "This experience no longer exists", back to the list |
| 409 | `CONFLICT` | Saved at the same moment from another tab | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `GET /api/guide/private-tour/availability`

The opening hours of my private tour.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/guide/private-tour/availability HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "GUIDE",
    "offeringId": "5eed00040000000000000001",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 2, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 3, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 4, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 5, "start": "08:00", "end": "18:00" }
    ],
    "blockedDates": [],
    "updatedAt": "2026-12-25T10:24:34.308Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** not a list.

### `PUT /api/guide/private-tour/availability`

Replaces the opening hours of my private tour.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Changes what visitors can book; bookings already made stay |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `weekly` | array of objects | yes | ≤ 35 entries | — | The opening windows of a week. An empty list closes bookings; bookings already made stay |
| `weekly[].dayOfWeek` | integer | yes | 0 to 6 | — | `0` is Sunday, `6` Saturday (as JavaScript's `getDay()`) |
| `weekly[].start` | string | yes | `HH:mm`, on a quarter hour | — | Opening, Morocco time |
| `weekly[].end` | string | yes | `HH:mm`, on a quarter hour; after `start`; at least one session long | — | Closing, the same day |
| `blockedDates` | string array (`yyyy-MM-dd`) | no | ≤ 366 entries | none | Days off, as `yyyy-MM-dd`; past dates are dropped |

The windows are checked together: `details.fields` can hold several of them, by their place in the list
(`weekly[1]` overlaps another window, `weekly[3].end` is before the start or too close to it).

**Example request**

```http
PUT /api/guide/private-tour/availability HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "weekly": [
    { "dayOfWeek": 1, "start": "08:00", "end": "18:00" },
    { "dayOfWeek": 2, "start": "08:00", "end": "18:00" },
    { "dayOfWeek": 3, "start": "08:00", "end": "18:00" },
    { "dayOfWeek": 4, "start": "08:00", "end": "18:00" },
    { "dayOfWeek": 5, "start": "08:00", "end": "18:00" }
  ],
  "blockedDates": []
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the opening hours](#the-opening-hours) |

```json
{
  "success": true,
  "data": {
    "offeringType": "GUIDE",
    "offeringId": "5eed00040000000000000001",
    "timezone": "Africa/Casablanca",
    "weekly": [
      { "dayOfWeek": 1, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 2, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 3, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 4, "start": "08:00", "end": "18:00" },
      { "dayOfWeek": 5, "start": "08:00", "end": "18:00" }
    ],
    "blockedDates": [],
    "updatedAt": "2026-12-25T10:24:34.308Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A window is wrong: ends before it starts, is shorter than one session, overlaps another one, or is not on a quarter hour | Show each message beside its window |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |
| 409 | `CONFLICT` | Saved at the same moment from another tab | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** one week editor, used by the three offers, and a calendar for the days off.
- **States:** loading, empty, error (with a retry), success; no opening hours yet ("nobody can book").
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `AVAILABILITY.ERROR.<CODE>` and `AVAILABILITY.<KEY>`.
- **Rules to respect:** `dayOfWeek` starts at `0` for Sunday, whatever the first day shown; check overlaps before saving.

## What changed for existing screens

Nothing: this document describes the API as it already is.
