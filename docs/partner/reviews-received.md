# Reviews I receive

> For: partner-dash (artisans and guides). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients review an artisan or a guide after a session or a delivery. The artisan or guide reads the visible
reviews here; their average is on their profile (`ratingAverage`, `ratingCount`). They cannot answer or
delete a review: a wrong one is reported to support ([support-chat.md](support-chat.md)).

**Screens that need it:** reviews page.

## The flow

1. The page opens → [`GET /api/artisan/reviews`](#get-apiartisanreviews-and-get-apiguidereviews), or the guide's address → the reviews.

## A review

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `rating` | integer | no | 1 to 5 |
| `comment` | string | yes | The comment |
| `authorName` | string | yes | First name and initial ("Sophie M."); `null` once the author closed their account |
| `createdAt` | string (UTC time) | no | When it was first written |
| `updatedAt` | string (UTC time) | no | When it was last changed |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe18",
  "rating": 5,
  "comment": "Hassan connaît chaque ruelle.",
  "authorName": "Sophie M.",
  "createdAt": "2026-12-25T10:24:38.481Z",
  "updatedAt": "2026-12-25T10:24:38.481Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/reviews` and `GET /api/guide/reviews`](#get-apiartisanreviews-and-get-apiguidereviews) | The visible reviews about me. |

### `GET /api/artisan/reviews` and `GET /api/guide/reviews`

The visible reviews about me.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `sort` | string | no | `newest` | `newest`, `rating_desc`, `rating_asc` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/guide/reviews HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a review](#a-review) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe18",
      "rating": 5,
      "comment": "Hassan connaît chaque ruelle.",
      "authorName": "Sophie M.",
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
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** paged; see `sort`.

## What the frontend must build

- **Screens:** the list with the average on top.
- **States:** loading, empty, error (with a retry), success; no review yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `REVIEW.ERROR.<CODE>` and `REVIEW.<KEY>`.
- **Rules to respect:** an author without a name shows as "A former client".

## What changed for existing screens

Nothing: this document describes the API as it already is.
