# Reviews of MarocSphere on the site

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

The public pages show what clients, artisans and guides say about MarocSphere itself. Only reviews staff
approved are there. Writing one is in [platform-review.md](platform-review.md).

**Screens that need it:** home page, "about" page.

## The flow

1. The page is built → [`GET /api/public/platform-reviews`](#get-apipublicplatform-reviews) → the latest reviews; an empty list hides the section.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/platform-reviews`](#get-apipublicplatform-reviews) | The approved reviews, newest first. |

### `GET /api/public/platform-reviews`

The approved reviews, newest first.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/platform-reviews?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].rating` | integer | no | 1 to 5 |
| `data[].comment` | string | no | The comment |
| `data[].authorName` | string | yes | First name and initial |
| `data[].role` | string | no | What the author is: `CLIENT`, `ARTISAN` or `GUIDE` |
| `data[].createdAt` | string (UTC time) | no | When it was created |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed000c0000000000000001",
      "rating": 5,
      "comment": "Réservation simple et guide passionnant : je recommande !",
      "authorName": "Sophie M.",
      "role": "CLIENT",
      "createdAt": "2026-12-25T10:24:28.053Z"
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
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

## What the frontend must build

- **Screens:** the section on the public pages.
- **States:** loading, empty, error (with a retry), success.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `PLATFORM_REVIEW.ERROR.<CODE>` and `PLATFORM_REVIEW.<KEY>`.
- **Rules to respect:** show the name and the role; never edit or translate a review without saying so.

## What changed for existing screens

Nothing: this document describes the API as it already is.
