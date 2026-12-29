# Basics: admin-dash

> For: the developer of admin-dash (every staff role). Read this first: every other document
> of this folder relies on it. Added 2026-12-25, last
> changed 2026-12-26 (P1.10).

This folder describes the API calls admin-dash makes. Only staff use the app: a client is sent to
the site, artisans and guides to partner-dash.

| Route prefix | Who may call it |
|---|---|
| `/api/public/…` | anyone, signed in or not (a session sent there is ignored) |
| `/api/auth/…` | anyone: sign-in, sign-out |
| `/api/account/…` | any signed-in person |
| `/api/admin/…` | staff (`DEVELOPER`, `SUPER_ADMIN`, `ADMIN`, `ADMIN_DATA`, `SUPPORT`), and each route needs one **permission** (below) |
| `/api/support/…` | a signed-in `SUPPORT` agent only: the support inbox |

## Addresses

| | API base address |
|---|---|
| Development (the local stack) | `http://localhost:8080/api` |
| Production and the public preview | `https://api.marocsphere.com/api` |

Every path in these documents starts with `/api`, so `GET /api/account/me` is
`https://api.marocsphere.com/api/account/me`.

## Signing in: the session cookie

The app never handles a token. Sign-in and sign-up set an **httpOnly cookie**, `ms_session`,
that the browser stores and sends back by itself. Page scripts cannot read it, by design. In
production it lives on `.marocsphere.com`, so the site and the two dashboards share one sign-in.

What the app must do:

- Send **every** request with credentials: `withCredentials: true` in Angular's `HttpClient`, or
  `fetch(url, { credentials: 'include' })`. Without it the cookie is neither stored nor sent.
- When the app starts, call `GET /api/account/me` to learn who is signed in. A `401` means
  "nobody is signed in": show the sign-in.
- **Any `401`, on any call, means the same: the person is no longer signed in.** The session
  lasts 24 hours and is not refreshed; it also ends at once when the person signs out, changes
  their password, or when staff suspend or close the account.
- After sign-in, each role goes to its own app:

  | `role` | App |
  |---|---|
  | `CLIENT` | the landing site's client area |
  | `ARTISAN`, `GUIDE` | partner-dash |
  | `DEVELOPER`, `SUPER_ADMIN`, `ADMIN`, `ADMIN_DATA`, `SUPPORT` | admin-dash |
  | `DMC` | none yet: sign-in answers `401 AUTH_INVALID_CREDENTIALS` (staff create these accounts without a password), or `403 AUTH_ROLE_NO_DASHBOARD` if it has one |

Routes that read or change "my own" data never take my id: it comes from the session
(`GET /api/client/cart`, never `/api/clients/{id}/cart`).

## The response format

Every answer is one of two shapes.

**Success**

```json
{
  "success": true,
  "data": { "…": "an object, an array, or null" },
  "meta": { "total": 120, "page": 1, "limit": 20, "pages": 6 },
  "message": "Optional note"
}
```

`data` is always present. `meta` appears only on paged lists. `message` is optional and in
English: never show it to users.

**Error**

```json
{
  "success": false,
  "requestId": "e80ddd18-c10f-4d96-853e-489c3f137a19",
  "error": {
    "code": "AUTH_INVALID_CREDENTIALS",
    "message": "Email or password is incorrect",
    "statusCode": 401,
    "details": { "…": "optional" }
  }
}
```

- **Decide on `error.code`, never on `message`.** Messages are English and may be reworded;
  codes never change. Map each code to a translation key of the app.
- `requestId` is also in the `X-Request-Id` response header. Show it on an error screen: it finds
  the request in the server logs.
- A field problem is `400 VALIDATION_ERROR`, with one message per wrong field in
  `details.fields`, keyed by the field's path:

  ```json
  "details": { "fields": { "email": "must be a well-formed email address", "address.city": "must not be blank" } }
  ```

  Show each one under its field. A wrong filter, `page` or `limit` in the address is reported the
  same way, under the name of the parameter.
- A parameter that is missing, or that has the wrong type or an unknown value (`status=NOPE`), is
  `400 REQUEST_MALFORMED`, without `details`. So is an unknown value in a JSON body.
- `details` can hold other things for some codes (`details.stock`, `details.seatsLeft`, …): the
  document of the endpoint says which.

### Error codes every endpoint can answer

| Status | `error.code` | Meaning | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: see `details.fields` | Messages under the fields |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN` | Not signed in | Go to the sign-in |
| 401 | `AUTH_TOKEN_INVALID` | The session is damaged | Go to the sign-in |
| 401 | `AUTH_TOKEN_EXPIRED` | The session expired | Go to the sign-in |
| 401 | `AUTH_TOKEN_REVOKED` | The session was ended (sign-out, password change, suspension, closure) | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in, but not allowed | "You cannot do this" |
| 404 | `NOT_FOUND` | No such item or route | A not-found state |
| 405 | `METHOD_NOT_ALLOWED` | Wrong HTTP method | A bug in the app |
| 409 | `CONFLICT` | The item changed meanwhile (someone else saved first) | Reload it, then let the person try again |
| 413 | `UPLOAD_TOO_LARGE` | An uploaded file is over 10 MB | Say the limit |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Wrong body type (not JSON, or not `multipart/form-data` for an upload) | A bug in the app |
| 429 | `RATE_LIMITED` | Too many calls: only on the limited routes ([limits](#limits)) | Say how long to wait, from `details.retryAfterSeconds` |
| 500 | `INTERNAL_SERVER_ERROR` | A server bug | A generic error with the `requestId` |
| 503 | `STORAGE_UNAVAILABLE` | The file store did not answer | "Try again" |
| 503 | `SYSTEM_NOT_READY` | The server is starting or its database is unreachable | "Try again in a moment" |

Each feature document lists the codes of its own endpoints.

## Limits

A few routes refuse too many calls, to stop robots. A person using the app normally never meets one.

| What | Limit | Counted per |
|---|---|---|
| Login | 30 in 10 minutes | internet address |
| The two public lists this app reads (cooperative search, landmark zones) | 300 a minute, together with every public list of the site | internet address |
| Stopping a kind of email from the link of a mail (only the landing site calls it) | 30 in 10 minutes | internet address |
| Changing the password | 10 an hour | account |
| Asking for a [password reset](password-reset.md) link | 3 an hour | email address, account or not |
| The same, whatever the email | 10 an hour | internet address |
| Choosing the new password with the link | 30 in 10 minutes | internet address |
| Sending the link that [confirms the address](email-verification.md) again | 3 an hour | account |
| Confirming the address with the link | 30 in 10 minutes | internet address |
| Asking to [change the address](change-of-email.md), wrong passwords included | 5 an hour | account |
| Using the link that changes it | counted with the confirmations above | internet address |
| [Error reports](error-reports.md) of the app | 20 in 10 minutes | internet address |
| The same, everybody together | 500 an hour | the whole platform |

Everything else staff do is not limited, answers in the support inbox included.

Past the limit the answer is `429 RATE_LIMITED`, with the seconds to wait in
`details.retryAfterSeconds` and in the `Retry-After` header:

```json
{
  "success": false,
  "requestId": "6e067c8d-e0c9-4b09-a804-b702d028683b",
  "error": {
    "code": "RATE_LIMITED",
    "message": "Too many attempts, try again later",
    "statusCode": 429,
    "details": { "retryAfterSeconds": 60 }
  }
}
```

- Show the wait in words ("Try again in 4 minutes") and keep what the person typed.
- **Never repeat the call by itself** before that time. Calls refused meanwhile do not make the wait longer.
- People behind one connection (a hotel, an office) share its internet address, so somebody can meet such
  a limit without having done anything: do not accuse them.
- Wrong passwords have a wait of their own, for one email:
  [after wrong passwords](sign-in-and-account.md#after-wrong-passwords).

## Lists and paging

A list that can grow takes `page` (from 1, default 1) and `limit` (1 to 100, default 20) and
answers with `meta`:

```http
GET /api/public/guides?page=2&limit=12
```

```json
"meta": { "total": 40, "page": 2, "limit": 12, "pages": 4 }
```

A `page` past the end gives an empty `data`. A `limit` above 100 or a `page` below 1 is a
`400 VALIDATION_ERROR`. Short lists that cannot grow much are plain arrays without `meta`; each
document says which.

## Values

- **Ids** are strings of 24 hexadecimal characters (`"5eed00090000000000000001"`).
- **Money** is an integer number of **centimes of MAD**: `12000` is 120.00 MAD. Every charge is in
  MAD. Show amounts with the app's money formatting, never by dividing by hand in a template.
- **Times** are ISO-8601 in UTC (`"2026-12-22T14:12:18.565Z"`): show them in Morocco's time zone
  (`Africa/Casablanca`). The part after the seconds may be absent or have up to nine digits: read
  a time with the language's own parser, never by cutting the text. A plain date (`"2026-12-22"`) is a calendar day: never shift it.

## What this deployment runs

`GET /api/public/platform` (anyone, no sign-in). Call it once when the app starts:

```json
{ "success": true, "data": { "environment": "preview", "simulated": ["PAYMENTS", "SHIPPING", "ASSISTANT", "EXCHANGE_RATES"], "disabled": [] } }
```

| Field | Meaning |
|---|---|
| `environment` | `development`, `test`, `preview` or `production` |
| `simulated` | The stand-ins in use: `PAYMENTS` (nothing is charged), `SHIPPING` (nothing is shipped), `ASSISTANT` (canned answers), `EXCHANGE_RATES` (made-up EUR and USD rates). Always empty in production |
| `disabled` | What the owner turned off: `ASSISTANT` (the client's AI assistant), `PRICE_PREDICTIONS` (the predicted prices staff read), always together with the assistant, `COMMUNITY` (the travellers' posts and interest groups). Empty when everything runs. Production may have some |

**The "test site" banner.** While `simulated` holds `PAYMENTS` or `SHIPPING`, show on every page a banner saying that this is
a test site where nothing is charged, shipped or paid out. If the call fails, show nothing and do
not retry.

**What is turned off.** Hide everything that leads to a function named in `disabled`: its page, its menu entry,
its buttons. Its routes answer `503` with a code of their own (`ASSISTANT_DISABLED`, `PRICING_DISABLED`, `COMMUNITY_DISABLED`): trying again
changes nothing, so never offer it. Ignore a name you do not know. If the call fails, show the function as usual: its
own error says that it is off.

## Staff permissions

Staff have levels: `DEVELOPER` 0, `SUPER_ADMIN` 1, `ADMIN` 2, `SUPPORT` 3; `ADMIN_DATA` only
reads. A member acts only on members of a lower level, and never on themselves.

Every `/api/admin/…` route needs one **permission** (`ACCOUNTS_VIEW`, `BOOKINGS_CANCEL`, …). Each
level holds a set by default, and a `SUPER_ADMIN` may give a member more or take some away. Each
feature document names the permission of each endpoint.

**What the member may do:** `GET /api/account/permissions` (any signed-in person).

```json
{
  "success": true,
  "data": {
    "role": "ADMIN",
    "level": 2,
    "staff": true,
    "permissions": ["ACCOUNTS_VIEW", "ACCOUNTS_EDIT", "ACCOUNTS_CLOSE", "STATS_VIEW"]
  }
}
```

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `role` | string | no | The member's role |
| `level` | integer | yes | 0 to 3; `null` for `ADMIN_DATA` and for non-staff accounts |
| `staff` | boolean | no | Whether the account is staff |
| `permissions` | string array | no | Every permission the member holds now; empty for non-staff |

Every permission, its default levels and what it allows: [staff-and-permissions.md](staff-and-permissions.md).

Call it after sign-in, and again after any `403`: a `SUPER_ADMIN` may have changed the member's
permissions, and a change applies from the member's next request. Show only the menus and buttons
whose permission is in the list. The server checks every call anyway: hiding a button is a
convenience, not the protection.

**A missing permission** answers `403 AUTH_FORBIDDEN` with `details.permission`: the permission
that would allow it (a name, or a list of names when any of them would do).

```json
"error": { "code": "AUTH_FORBIDDEN", "statusCode": 403, "message": "…", "details": { "permission": "ACCOUNTS_CLOSE" } }
```

## Uploading files

Files (images, CSV imports) are sent as `multipart/form-data`. The server reads the file's type
from its content, never from its name, and refuses a file over **10 MB** with
`413 UPLOAD_TOO_LARGE`, unless a feature's document gives another limit.
