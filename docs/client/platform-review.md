# Reviewing MarocSphere

> For: the landing site (clients) and partner-dash (artisans, guides). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.7).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client, an artisan or a guide gives their opinion of MarocSphere itself: stars and a comment. Each
person has one review. Staff read it first; once approved it can appear on the public site. Changing it
sends it back to the staff.

**Screens that need it:** the "Your opinion of MarocSphere" form in the person's area.

## The flow

1. The person opens the form → [`GET /api/account/platform-review`](#get-apiaccountplatform-review) → an empty form (`data` is `null`) or their review with its `status`.
2. They save → [`POST /api/account/platform-review`](#post-apiaccountplatform-review) → "Thank you, it will be read first" (`PENDING`).
3. They delete it → [`DELETE /api/account/platform-review`](#delete-apiaccountplatform-review) → the empty form.

## My review

`PENDING` until staff decide; the example was refused.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | no | The comment |
| `status` | string | no | `PENDING` (waiting for staff), `APPROVED` (on the site) or `REJECTED` |
| `rejectionReason` | string | yes | Why it was refused, when staff said |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe1c",
  "rating": 4,
  "comment": "Réservation facile, bel accueil.",
  "status": "REJECTED",
  "rejectionReason": "Pas assez détaillé.",
  "createdAt": "2026-12-25T10:24:38.826Z",
  "updatedAt": "2026-12-25T10:24:38.958Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/account/platform-review`](#get-apiaccountplatform-review) | My review of MarocSphere, or `null` when I have none. |
| [`POST /api/account/platform-review`](#post-apiaccountplatform-review) | Writes my review, or replaces it: `201` the first time, `200` after. |
| [`DELETE /api/account/platform-review`](#delete-apiaccountplatform-review) | Deletes my review. |

### `GET /api/account/platform-review`

My review of MarocSphere, or `null` when I have none.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/platform-review HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | yes | The result: [my review](#my-review) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe1c",
    "rating": 4,
    "comment": "Réservation facile, bel accueil.",
    "status": "PENDING",
    "rejectionReason": null,
    "createdAt": "2026-12-25T10:24:38.826Z",
    "updatedAt": "2026-12-25T10:24:38.826Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `POST /api/account/platform-review`

Writes my review, or replaces it: `201` the first time, `200` after.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 10 tries an hour per account, all reviews together ([basics.md](basics.md#limits)) |
| Side effects | The review goes (back) to `PENDING` and leaves the site until staff approve it |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `rating` | integer | yes | 1 to 5 | — | Stars |
| `comment` | string | yes | not blank, ≤ 2 000 characters | — | The comment |

**Example request**

```http
POST /api/account/platform-review HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "rating": 4, "comment": "Réservation facile, bel accueil." }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [my review](#my-review) |
| `message` | string | no | `"Thank you: your review will be shown once it is approved"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446630a1b2a0d4b9fe1c",
    "rating": 4,
    "comment": "Réservation facile, bel accueil.",
    "status": "PENDING",
    "rejectionReason": null,
    "createdAt": "2026-12-25T10:24:38.826Z",
    "updatedAt": "2026-12-25T10:24:38.826Z"
  },
  "message": "Thank you: your review will be shown once it is approved"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Staff do not review the platform | "You cannot do this" |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 429 | `RATE_LIMITED` | Too many reviews | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)); keep the text |

**Paging and sorting:** not a list.

### `DELETE /api/account/platform-review`

Deletes my review.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It leaves the site. A client is not asked for another one for 14 days |

**Example request**

```http
DELETE /api/account/platform-review HTTP/1.1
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
| 404 | `NOT_FOUND` | I have no review | Show the empty form |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the form with 5 stars and a comment (≤ 2000 characters).
- **States:** loading, empty, error (with a retry), success; none yet, waiting, approved, refused (show `rejectionReason` when there is one).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `PLATFORM_REVIEW.ERROR.<CODE>` and `PLATFORM_REVIEW.<KEY>`.
- **Rules to respect:** say before saving that a change is read again by the staff.

## What changed for existing screens

Deleting my review now also keeps the site from asking a client for another one for 14 days. Corrected here: deleting a review that does not exist answers `404 NOT_FOUND`.
