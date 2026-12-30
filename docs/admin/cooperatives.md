# Cooperatives

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A cooperative is a name and a city that artisans belong to. Artisans create one by typing its name; staff
tidy them up: rename, merge duplicates, delete empty ones. Two names that differ only by case, accents,
spaces or punctuation are the same.

**Screens that need it:** cooperative list, cooperative form, merge.

## The flow

1. The list → [`GET /api/admin/cooperatives`](#get-apiadmincooperatives).
2. A name is wrong → [`PUT /api/admin/cooperatives/{id}`](#put-apiadmincooperativesid). The new name exists (`COOPERATIVE_NAME_TAKEN`) → offer to merge into `details.existingId`.
3. A duplicate → [`POST /api/admin/cooperatives/{id}/merge`](#post-apiadmincooperativesidmerge) → its artisans move, and it disappears.
4. An empty one → [`DELETE /api/admin/cooperatives/{id}`](#delete-apiadmincooperativesid).
5. The artisan form finds one by name → [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch).

## A cooperative

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name, as first written |
| `city` | string | yes | City |
| `createdByUserId` | string | yes | The account that typed the name first; `null` when staff created it |
| `artisanCount` | integer | no | How many artisans belong to it |
| `createdAt` | string (UTC time) | no | When it was created |

```json
{
  "id": "6b2e449630a1b2a0d4b9fe82",
  "name": "Coopérative Tissage du Grand Sud",
  "city": "Taznakht",
  "createdByUserId": null,
  "artisanCount": 0,
  "createdAt": "2026-12-25T10:25:26.510Z"
}
```

## Its page on the site (D-211)

Staff write what the page says, in the three languages, then publish it. A name typed at sign-up never makes a page.

1. Open one → `GET /api/admin/cooperatives/{id}` (`COOPERATIVES_VIEW`). Every route below needs `COOPERATIVES_EDIT` and
   returns the same object.
2. `PUT /api/admin/cooperatives/{id}/page` replaces what it says: what is left out is cleared.
3. `PUT` (multipart `file`) and `DELETE /api/admin/cooperatives/{id}/cover`.
4. `PUT` and `DELETE /api/admin/cooperatives/{id}/publication`: on the site, or not any more.
5. Its papers: `POST /api/admin/cooperatives/{id}/licences` (`201`), `DELETE …/licences/{licenceId}`. A paper is never edited:
   remove it and add it again.
6. **Only after reading the paper itself**: `PUT …/licences/{licenceId}/verification` shows "verified" with the date;
   `DELETE` takes it back. Who verified it is kept, and never shown to visitors.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id`, `name`, `city`, `createdByUserId`, `artisanCount`, `createdAt` | | | As in [a cooperative](#a-cooperative) |
| `page` | object | yes | `story` (`fr`, `en`, `ar`), `crafts` (codes of the artisans' list), `foundedYear`, `memberCount` (what it declares), `contact` (`phone`, `email`, `website`), `location` (`latitude`, `longitude`) |
| `cover` | object | yes | The photo in three sizes ([photos.md](photos.md)) |
| `licences[]` | object | no | `id`, `kind` (`REGISTRATION`, `LICENCE`, `LABEL`), `name`, `number`, `issuer`, `expiresOn` (date), `state` (`DECLARED`, `VERIFIED`, `EXPIRED`), `verifiedAt`, `verifiedByUserId` |
| `publishedAt` | string (UTC time) | yes | Since when it is on the site |
| `missing` | array | no | What it needs before it can be published: `city`, `story` |

Body of `PUT …/page`: `story` (the three languages or nothing, ≤ 2000 characters each), `crafts`, `foundedYear` (1900 to 2100),
`memberCount` (≥ 1), `phone`, `email`, `website` (`https://…`), `location` (in Morocco). The contact is the cooperative's own, never a
person's. Body of `POST …/licences`: `kind` and `name` (required), `number`, `issuer`, `expiresOn`.

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 409 | `COOPERATIVE_NOT_PUBLISHABLE` | Publishing, or changing a published one, without a city or a story: `details.missing` | Say what is missing |
| 409 | `COOPERATIVE_LICENCE_LIMIT_REACHED` | It has 20 | Say it |
| 400 | `VALIDATION_ERROR` | A field is wrong: `details.fields` | Show each message under its field |

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/cooperatives`](#get-apiadmincooperatives) | The cooperatives, by name. |
| [`POST /api/admin/cooperatives`](#post-apiadmincooperatives) | Creates one. |
| [`PUT /api/admin/cooperatives/{id}`](#put-apiadmincooperativesid) | Changes its name and city: a city left out is cleared. |
| [`DELETE /api/admin/cooperatives/{id}`](#delete-apiadmincooperativesid) | Deletes one that has no artisan. |
| [`POST /api/admin/cooperatives/{id}/merge`](#post-apiadmincooperativesidmerge) | Moves its artisans to another cooperative and deletes it. |
| [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch) | Finds cooperatives by name, for the artisan form. |

### `GET /api/admin/cooperatives`

The cooperatives, by name.

| | |
|---|---|
| Who may call it | Staff with the permission `COOPERATIVES_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | compared without case, accents, spaces or punctuation | Text in the name |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/cooperatives?q=tissage&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a cooperative](#a-cooperative) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00070000000000000002",
      "name": "Coopérative de Tissage de Taznakht",
      "city": "Taznakht",
      "createdByUserId": null,
      "artisanCount": 1,
      "createdAt": "2026-12-25T10:24:28.053Z"
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged; by name.

### `POST /api/admin/cooperatives`

Creates one.

| | |
|---|---|
| Who may call it | Staff with the permission `COOPERATIVES_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 120 characters; at least one letter or digit | — | Name |
| `city` | string | no | ≤ 80 characters | none | City |

**Example request**

```http
POST /api/admin/cooperatives HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "name": "Coopérative Tissage du Sud", "city": "Taznakht" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a cooperative](#a-cooperative) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe82",
    "name": "Coopérative Tissage du Sud",
    "city": "Taznakht",
    "createdByUserId": null,
    "artisanCount": 0,
    "createdAt": "2026-12-25T10:25:26.510Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 409 | `COOPERATIVE_NAME_TAKEN` | A cooperative has this name | Offer to open the list with this name |

Example, `409 COOPERATIVE_NAME_TAKEN`:

```json
{
  "success": false,
  "requestId": "032c4704-29a1-4416-9924-f15cf0a639ef",
  "error": {
    "code": "COOPERATIVE_NAME_TAKEN",
    "message": "A cooperative with this name already exists",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `PUT /api/admin/cooperatives/{id}`

Changes its name and city: a city left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `COOPERATIVES_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Artisans show the new name at once |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The cooperative |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 120 characters; at least one letter or digit | — | Name |
| `city` | string | no | ≤ 80 characters | none | City |

**Example request**

```http
PUT /api/admin/cooperatives/6b2e449630a1b2a0d4b9fe82 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "name": "Coopérative Tissage du Grand Sud", "city": "Taznakht" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a cooperative](#a-cooperative) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe82",
    "name": "Coopérative Tissage du Grand Sud",
    "city": "Taznakht",
    "createdByUserId": null,
    "artisanCount": 0,
    "createdAt": "2026-12-25T10:25:26.510Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such cooperative | Reload the list |
| 409 | `COOPERATIVE_NAME_TAKEN` | Another cooperative has this name; `details.existingId` is its id | Offer to merge |

**Paging and sorting:** not a list.

### `DELETE /api/admin/cooperatives/{id}`

Deletes one that has no artisan.

| | |
|---|---|
| Who may call it | Staff with the permission `COOPERATIVES_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The cooperative |

**Example request**

```http
DELETE /api/admin/cooperatives/6b2e449630a1b2a0d4b9fe86 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Cooperative deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Cooperative deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such cooperative | Reload the list |
| 409 | `COOPERATIVE_IN_USE` | Artisans belong to it: `details.artisanCount` | Offer to merge instead |

Example, `409 COOPERATIVE_IN_USE`:

```json
{
  "success": false,
  "requestId": "b0597ad2-103e-4859-adbf-7d5d8355df62",
  "error": {
    "code": "COOPERATIVE_IN_USE",
    "message": "Artisans belong to this cooperative: merge it into another one instead",
    "statusCode": 409,
    "details": { "artisanCount": 2 }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/cooperatives/{id}/merge`

Moves its artisans to another cooperative and deletes it. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `COOPERATIVES_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Every artisan of `{id}` moves to `intoId` |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The cooperative that disappears |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `intoId` | string | yes | not blank | — | The cooperative to keep |

**Example request**

```http
POST /api/admin/cooperatives/6b2e449630a1b2a0d4b9fe82/merge HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "intoId": "5eed00070000000000000002" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The cooperative that was kept, with its new count: [a cooperative](#a-cooperative) |
| `message` | string | no | `"Cooperatives merged"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "5eed00070000000000000002",
    "name": "Coopérative de Tissage de Taznakht",
    "city": "Taznakht",
    "createdByUserId": null,
    "artisanCount": 1,
    "createdAt": "2026-12-25T10:24:28.053Z"
  },
  "message": "Cooperatives merged"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `intoId` is missing, unknown, or the same as `{id}` | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such cooperative | Reload the list |

**Paging and sorting:** not a list.

### `GET /api/public/cooperatives/search`

Finds cooperatives by name, for the artisan form.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | yes | — | at least 2 letters or digits | Compared without case, accents, spaces or punctuation |

**Example request**

```http
GET /api/public/cooperatives/search?q=poterie HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].name` | string | no | Name |
| `data[].city` | string | yes | City |

```json
{
  "success": true,
  "data": [{ "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" }]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `q` is missing or has fewer than 2 letters or digits | Do not search before 2 letters |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** at most 20 entries, not paged.

## What the frontend must build

- **Screens:** the list, the form, the merge with the choice of the one to keep.
- **States:** loading, empty, error (with a retry), success; no result.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`COOPERATIVE_IN_USE`, `COOPERATIVE_NAME_TAKEN`), and the texts of the
  screens. Suggested names: `COOPERATIVE.ERROR.<CODE>` and `COOPERATIVE.<KEY>`.
- **Rules to respect:** say which one disappears before merging.

## What changed for existing screens

Nothing: this document describes the API as it already is.
