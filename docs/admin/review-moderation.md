# Moderating reviews

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.7).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients review artisans and guides: such a review is public at once, and staff can hide it, with a reason the
author reads. Clients, artisans and guides also review MarocSphere itself: such a review is public only once
staff approved it.

**Screens that need it:** review list, one review, reviews of MarocSphere.

## The flow

1. Reviews of artisans and guides → [`GET /api/admin/reviews`](#get-apiadminreviews); one opens → [`GET /api/admin/reviews/{id}`](#get-apiadminreviewsid).
2. An abusive one → [`POST /api/admin/reviews/{id}/hide`](#post-apiadminreviewsidhide) → the rating is worked out again without it. A mistake → [`POST /api/admin/reviews/{id}/unhide`](#post-apiadminreviewsidunhide).
3. Reviews of MarocSphere → [`GET /api/admin/platform-reviews`](#get-apiadminplatform-reviews) with `status=PENDING` → [`POST /api/admin/platform-reviews/{id}/approve`](#post-apiadminplatform-reviewsidapprove) or [`POST /api/admin/platform-reviews/{id}/reject`](#post-apiadminplatform-reviewsidreject).

## A review of an artisan or a guide

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `target` | object | no | Who is reviewed |
| `target.type` | string | no | `ARTISAN` or `GUIDE` |
| `target.id` | string | no | Their profile id |
| `target.name` | string | yes | Name; `null` once their account is closed |
| `author` | object | no | Who wrote it |
| `author.clientId` | string | no | The client's profile id |
| `author.userId` | string | no | Their account id |
| `author.name` | string | yes | Name; `null` once the account is closed |
| `author.email` | string | yes | Email address |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | yes | The comment |
| `hiddenAt` | string (UTC time) | yes | When it was hidden; `null` when it is visible |
| `hiddenReason` | string | yes | Why it was hidden |
| `hiddenBy` | string | yes | The staff account that hid it |
| `createdAt` | string (UTC time) | no | When it was first written |
| `updatedAt` | string (UTC time) | no | When it was last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe18",
  "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
  "author": {
    "clientId": "5eed00020000000000000001",
    "userId": "5eed00010000000000000004",
    "name": "Sophie Martin",
    "email": "client1@example.com"
  },
  "rating": 5,
  "comment": "Hassan connaît chaque ruelle.",
  "hiddenAt": null,
  "hiddenReason": null,
  "hiddenBy": null,
  "createdAt": "2026-12-25T10:24:38.481Z",
  "updatedAt": "2026-12-25T10:24:38.481Z"
}
```

## A review of MarocSphere

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `userId` | string | no | The author's account id |
| `authorName` | string | yes | The author's full name |
| `email` | string | yes | The author's email address |
| `role` | string | no | `CLIENT`, `ARTISAN` or `GUIDE` |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | no | The comment |
| `status` | string | no | `PENDING`, `APPROVED` or `REJECTED` |
| `moderatedAt` | string (UTC time) | yes | When staff decided |
| `moderatedBy` | string | yes | The staff account that decided |
| `rejectionReason` | string | yes | Why it was refused |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe1c",
  "userId": "6b2e445f30a1b2a0d4b9fdd3",
  "authorName": "Amina Tazi",
  "email": "amina.tazi@example.com",
  "role": "CLIENT",
  "rating": 4,
  "comment": "Réservation facile, bel accueil.",
  "status": "APPROVED",
  "moderatedAt": "2026-12-25T10:24:38.916Z",
  "moderatedBy": "5eed00010000000000000001",
  "rejectionReason": null,
  "createdAt": "2026-12-25T10:24:38.826Z",
  "updatedAt": "2026-12-25T10:24:38.917Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/reviews`](#get-apiadminreviews) | The reviews of artisans and guides. |
| [`GET /api/admin/reviews/{id}`](#get-apiadminreviewsid) | One review. |
| [`POST /api/admin/reviews/{id}/hide`](#post-apiadminreviewsidhide) | Hides a review. |
| [`POST /api/admin/reviews/{id}/unhide`](#post-apiadminreviewsidunhide) | Shows it again. |
| [`GET /api/admin/platform-reviews`](#get-apiadminplatform-reviews) | The reviews of MarocSphere, newest first. |
| [`POST /api/admin/platform-reviews/{id}/approve`](#post-apiadminplatform-reviewsidapprove) | Puts it on the site. |
| [`POST /api/admin/platform-reviews/{id}/reject`](#post-apiadminplatform-reviewsidreject) | Refuses it, or takes it off the site. |
| [`DELETE /api/admin/platform-reviews/{id}`](#delete-apiadminplatform-reviewsid) | Deletes it for good. |

### `GET /api/admin/reviews`

The reviews of artisans and guides.

| | |
|---|---|
| Who may call it | Staff with the permission `REVIEWS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `targetType` | string (one of) | no | none | `ARTISAN`, `GUIDE` | About artisans or guides |
| `targetId` | string | no | none | a valid id (24 hexadecimal characters) | About one of them |
| `clientId` | string | no | none | a valid id (24 hexadecimal characters) | By one client |
| `hidden` | boolean | no | both | `true`, `false` | Hidden or visible ones |
| `rating` | integer | no | none | 1 to 5 | With this number of stars |
| `sort` | string | no | `newest` | `newest`, `rating_desc`, `rating_asc` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/reviews?targetType=GUIDE HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a review of an artisan or a guide](#a-review-of-an-artisan-or-a-guide) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe18",
      "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
      "author": {
        "clientId": "5eed00020000000000000001",
        "userId": "5eed00010000000000000004",
        "name": "Sophie Martin",
        "email": "client1@example.com"
      },
      "rating": 5,
      "comment": "Hassan connaît chaque ruelle.",
      "hiddenAt": null,
      "hiddenReason": null,
      "hiddenBy": null,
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
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged; see `sort`.

### `GET /api/admin/reviews/{id}`

One review.

| | |
|---|---|
| Who may call it | Staff with the permission `REVIEWS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Example request**

```http
GET /api/admin/reviews/6b2e446630a1b2a0d4b9fe18 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a review of an artisan or a guide](#a-review-of-an-artisan-or-a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe18",
    "rating": 5,
    "comment": "Hassan connaît chaque ruelle.",
    "hiddenAt": null,
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review: its author may have deleted it | Reload the list |

**Paging and sorting:** not a list.

### `POST /api/admin/reviews/{id}/hide`

Hides a review. Hiding again changes the reason.

| | |
|---|---|
| Who may call it | Staff with the permission `REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The public pages no longer show it; the rating changes; its author sees the reason |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | ≤ 500 characters | — | Why: the author reads it |

**Example request**

```http
POST /api/admin/reviews/6b2e446630a1b2a0d4b9fe18/hide HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Hors sujet." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a review of an artisan or a guide](#a-review-of-an-artisan-or-a-guide) |
| `message` | string | no | `"Review hidden"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe18",
    "rating": 5,
    "hiddenAt": "2026-12-25T10:24:38.709Z",
    "hiddenReason": "Hors sujet.",
    "hiddenBy": "5eed00010000000000000001",
    "…": "the other fields, as above"
  },
  "message": "Review hidden"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `reason` is missing or too long | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review | Reload the list |

**Paging and sorting:** not a list.

### `POST /api/admin/reviews/{id}/unhide`

Shows it again.

| | |
|---|---|
| Who may call it | Staff with the permission `REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It is public again; the rating changes |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Body:** none.

**Example request**

```http
POST /api/admin/reviews/6b2e446630a1b2a0d4b9fe18/unhide HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a review of an artisan or a guide](#a-review-of-an-artisan-or-a-guide) |
| `message` | string | no | `"Review shown again"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe18",
    "rating": 5,
    "hiddenAt": null,
    "hiddenReason": null,
    "hiddenBy": null,
    "…": "the other fields, as above"
  },
  "message": "Review shown again"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review | Reload the list |

**Paging and sorting:** not a list.

### `GET /api/admin/platform-reviews`

The reviews of MarocSphere, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `PLATFORM_REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `PENDING`, `APPROVED`, `REJECTED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/platform-reviews?status=PENDING&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a review of MarocSphere](#a-review-of-marocsphere) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe1c",
      "userId": "6b2e445f30a1b2a0d4b9fdd3",
      "authorName": "Amina Tazi",
      "email": "amina.tazi@example.com",
      "role": "CLIENT",
      "rating": 4,
      "comment": "Réservation facile, bel accueil.",
      "status": "PENDING",
      "moderatedAt": null,
      "moderatedBy": null,
      "rejectionReason": null,
      "createdAt": "2026-12-25T10:24:38.826Z",
      "updatedAt": "2026-12-25T10:24:38.826Z"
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
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `POST /api/admin/platform-reviews/{id}/approve`

Puts it on the site.

| | |
|---|---|
| Who may call it | Staff with the permission `PLATFORM_REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see it |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Body:** none.

**Example request**

```http
POST /api/admin/platform-reviews/6b2e446630a1b2a0d4b9fe1c/approve HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a review of MarocSphere](#a-review-of-marocsphere) |
| `message` | string | no | `"Review approved"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe1c",
    "status": "APPROVED",
    "moderatedAt": "2026-12-25T10:24:38.916Z",
    "moderatedBy": "5eed00010000000000000001",
    "…": "the other fields, as above"
  },
  "message": "Review approved"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review: its author may have deleted it | Reload the list |

**Paging and sorting:** not a list.

### `POST /api/admin/platform-reviews/{id}/reject`

Refuses it, or takes it off the site.

| | |
|---|---|
| Who may call it | Staff with the permission `PLATFORM_REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its author sees it was refused, and the reason when there is one |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why: the author reads it |

**Example request**

```http
POST /api/admin/platform-reviews/6b2e446630a1b2a0d4b9fe1c/reject HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Pas assez détaillé." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a review of MarocSphere](#a-review-of-marocsphere) |
| `message` | string | no | `"Review rejected"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe1c",
    "status": "REJECTED",
    "rejectionReason": "Pas assez détaillé.",
    "moderatedAt": "2026-12-25T10:24:38.958Z",
    "moderatedBy": "5eed00010000000000000001",
    "…": "the other fields, as above"
  },
  "message": "Review rejected"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review | Reload the list |

**Paging and sorting:** not a list.

### `DELETE /api/admin/platform-reviews/{id}`

Deletes it for good.

| | |
|---|---|
| Who may call it | Staff with the permission `PLATFORM_REVIEWS_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its author may write another one; a client is not asked for it for 14 days |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The review |

**Example request**

```http
DELETE /api/admin/platform-reviews/6b2e446630a1b2a0d4b9fe1c HTTP/1.1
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
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such review | Reload the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the two lists, the "hide" and "refuse" dialogs with a reason.
- **States:** loading, empty, error (with a retry), success; nothing to approve, hidden review.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per status. Suggested names: `REVIEW.ERROR.<CODE>` and `REVIEW.<KEY>`.
- **Rules to respect:** write the reason for its author: they read it; a bad mark alone is not a reason to hide.

## What changed for existing screens

Nothing to change. A client whose review of MarocSphere is deleted is not asked for another one for 14 days.
