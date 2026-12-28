# My reviews

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.7).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client reviews an artisan or a guide after a completed session with them, or, for an artisan, after a
delivered order. One review per artisan or guide: writing again replaces it. Products and experiences
are not reviewed.

**Screens that need it:** "my reviews" with the people left to review, the review form on a completed booking and on a
delivered order.

## The flow

1. "My reviews" → [`GET /api/client/reviews/to-write`](#get-apiclientreviewsto-write) suggests who to review, [`GET /api/client/reviews`](#get-apiclientreviews) lists what was written.
2. The client gives stars and a comment → [`POST /api/client/reviews`](#post-apiclientreviews) → it is public at once.
3. They delete it → [`DELETE /api/client/reviews/{id}`](#delete-apiclientreviewsid) → the artisan or guide is suggested again.
4. A completed booking or a delivered order opens → [`GET /api/client/reviews?targetType=…&targetId=…`](#get-apiclientreviews) → an empty list: "Review this artisan" (or guide); one review: the form already filled in, "Change my review".

## My review

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `target` | object | no | Who is reviewed |
| `target.type` | string | no | `ARTISAN` or `GUIDE` |
| `target.id` | string | no | Their profile id |
| `target.name` | string | yes | Name; `null` once their account is closed |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | yes | The comment |
| `hidden` | boolean | no | `true` when staff took it down: only its author still sees it |
| `hiddenReason` | string | yes | Why staff hid it |
| `createdAt` | string (UTC time) | no | When it was first written |
| `updatedAt` | string (UTC time) | no | When it was last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe18",
  "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
  "rating": 5,
  "comment": "Hassan connaît chaque ruelle.",
  "hidden": false,
  "hiddenReason": null,
  "createdAt": "2026-12-25T10:24:38.481Z",
  "updatedAt": "2026-12-25T10:24:38.481Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/reviews/to-write`](#get-apiclientreviewsto-write) | Who I can review and have not yet, the most recent first. |
| [`GET /api/client/reviews`](#get-apiclientreviews) | My reviews, newest first, or my review of one artisan or guide. |
| [`POST /api/client/reviews`](#post-apiclientreviews) | Writes my review, or replaces it: `201` the first time, `200` after. |
| [`DELETE /api/client/reviews/{id}`](#delete-apiclientreviewsid) | Deletes my review. |

### `GET /api/client/reviews/to-write`

Who I can review and have not yet, the most recent first. An artisan or a guide whose account is closed is not in it.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/client/reviews/to-write HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].target` | object | no | Who can be reviewed |
| `data[].target.type` | string | no | `ARTISAN` or `GUIDE` |
| `data[].target.id` | string | no | Their profile id |
| `data[].target.name` | string | no | Name |
| `data[].lastBookingEndAt` | string (UTC time) | no | When the last session ended, or the last order was delivered |

```json
{
  "success": true,
  "data": [
    {
      "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
      "lastBookingEndAt": "2026-12-24T11:24:37.998Z"
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** a short list, not paged.

### `GET /api/client/reviews`

My reviews, newest first. With `targetType` and `targetId`, my review of that artisan or guide: one entry, or an empty list.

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
| `targetType` | string | with `targetId` | all | `ARTISAN`, `GUIDE` | Only my review of this artisan or guide |
| `targetId` | string (24 hex characters) | with `targetType` | all | their profile id | Which one: `artisan.id` of an order, `provider.id` of a booking |

**Example request**

```http
GET /api/client/reviews HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [my review](#my-review) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe18",
      "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
      "rating": 5,
      "comment": "Hassan connaît chaque ruelle.",
      "hidden": false,
      "hiddenReason": null,
      "createdAt": "2026-12-25T10:24:38.481Z",
      "updatedAt": "2026-12-25T10:24:38.481Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 20, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, `limit` is not 1 to 100, `targetType` or `targetId` comes without the other, or `targetId` is not an id | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `POST /api/client/reviews`

Writes my review, or replaces it: `201` the first time, `200` after.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 10 tries an hour per account, all reviews together ([basics.md](basics.md#limits)) |
| Side effects | Changes the artisan's or guide's rating; the first time, they are told |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `targetType` | string | yes | `ARTISAN`, `GUIDE` | — | Who is reviewed |
| `targetId` | string | yes | not blank | — | Their profile id, as on their page |
| `rating` | integer | yes | 1 to 5 | — | Stars |
| `comment` | string | no | ≤ 2 000 characters | none | The comment; blank counts as none |

**Example request**

```http
POST /api/client/reviews HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "targetType": "GUIDE",
  "targetId": "5eed00040000000000000001",
  "rating": 5,
  "comment": "Hassan connaît chaque ruelle."
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [my review](#my-review) |
| `message` | string | no | `"Review published"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe18",
    "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
    "rating": 5,
    "comment": "Hassan connaît chaque ruelle.",
    "hidden": false,
    "hiddenReason": null,
    "createdAt": "2026-12-25T10:24:38.481Z",
    "updatedAt": "2026-12-25T10:24:38.481Z"
  },
  "message": "Review published"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such artisan or guide | A not-found state, with a way back |
| 409 | `REVIEW_NOT_ALLOWED` | No completed session with them, and no delivered order from the artisan | "You can review them after a session or a delivery" |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 429 | `RATE_LIMITED` | Too many reviews | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)); keep the text |

Example, `409 REVIEW_NOT_ALLOWED`:

```json
{
  "success": false,
  "requestId": "0cc253d4-6819-481f-b8ea-a888b1677ff7",
  "error": {
    "code": "REVIEW_NOT_ALLOWED",
    "message": "You can review this artisan after a completed booking with them or a delivered order",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `DELETE /api/client/reviews/{id}`

Deletes my review.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Changes the rating |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Example request**

```http
DELETE /api/client/reviews/6b2e446630a1b2a0d4b9fe18 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Review deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Review deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review of mine | Reload the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** in the profile, the people left to review (each opens the form) above the reviews written; on a delivered
  order, "Review this artisan"; on a completed booking, the same for its artisan or guide; the form with 5 stars and a
  comment (≤ 2000 characters).
- **States:** loading, empty, error (with a retry), success; nothing to review yet, review hidden by staff (show `hiddenReason`; editing does not bring it back).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`REVIEW_NOT_ALLOWED`), and the texts of the
  screens. Suggested names: `REVIEW.ERROR.<CODE>` and `REVIEW.<KEY>`.
- **Rules to respect:** show the form already filled in when a review exists; no review button when the artisan or guide
  closed their account (`artisan.firstName` of the order, or `provider.name` of the booking, is `null`).

## What changed for existing screens

- `GET /api/client/reviews` takes `targetType` and `targetId`. The booking page can use them instead of loading 100
  reviews to find one; today's call still works.
- The people left to review no longer hold closed accounts, so `target.name` is always there.
- To build: the list in the profile and the button on a delivered order.
