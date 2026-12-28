# When to ask for a review of MarocSphere

> For: the landing site (clients). Added 2026-12-28 (P2.7), last changed 2026-12-28 (P2.7).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

The site asks a client to review MarocSphere itself, in a small window. The API decides when, for every
device of the client. A client is asked only when all of this is true:

- they had a completed session, or received an order;
- they have not reviewed MarocSphere, whatever staff decided about the review;
- they did not answer "later" in the last 14 days. The deletion of their review, by them or by the staff, counts as "later" too.

They are asked again every 14 days until they write a review. A new client is never asked. The review itself
is written with [platform-review.md](platform-review.md).

**Screens that need it:** the review window that exists today (it opens at every sign-in: that must stop).

## The flow

1. A client is signed in and the site has loaded → [`GET /api/client/platform-review/prompt`](#get-apiclientplatform-reviewprompt), once per visit → `ask: true` opens the window, `ask: false` does nothing.
2. They send stars and a comment → `POST /api/account/platform-review` ([platform-review.md](platform-review.md)) → "Thank you". Nothing else to call.
3. They choose "later", or close the window without sending → [`POST /api/client/platform-review/prompt/later`](#post-apiclientplatform-reviewpromptlater) → the window closes, for 14 days.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/platform-review/prompt`](#get-apiclientplatform-reviewprompt) | Whether to ask this client now. |
| [`POST /api/client/platform-review/prompt/later`](#post-apiclientplatform-reviewpromptlater) | Not now: do not ask again for 14 days. |

### `GET /api/client/platform-review/prompt`

Whether to ask this client for a review of MarocSphere now.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None: asking does not count, only "later" does |

**Example request**

```http
GET /api/client/platform-review/prompt HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.ask` | boolean | no | `true`: open the window |

```json
{ "success": true, "data": { "ask": true } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Nothing: do not open the window |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Nothing: do not open the window |
| 404 | `NOT_FOUND` | The account has no client profile | Nothing: do not open the window |

**Paging and sorting:** not a list.

### `POST /api/client/platform-review/prompt/later`

The client does not want to review MarocSphere now: they are not asked again for 14 days.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The 14 days start again at each call |

**Example request** (no body)

```http
POST /api/client/platform-review/prompt/later HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Not asked again for now"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Not asked again for now" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Close the window |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Close the window |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the window opens from this answer, no longer from the sign-in page. Its form needs a comment as
  well as stars: a review without a comment is refused.
- **States:** none for the question itself: if it fails, the window simply stays closed. The form keeps its loading, error (with
  the text kept) and success states.
- **Translation keys** (fr, en, ar): the texts of the window; no new error code.
- **Rules to respect:** closing the window in any way without sending counts as "later". Do not remember the answer in the
  browser: the API does, for every device.

## What changed for existing screens

The sign-in page must stop opening the window: today it does so at every sign-in of a client without a review, and
"later" is forgotten.
