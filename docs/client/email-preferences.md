# Email preferences

> For: every app: the landing site (clients, and the page that a mail's link opens), partner-dash (artisans, guides) and admin-dash (staff). Added 2026-12-26 (P1.2), last changed 2026-12-28 (P2.6).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

MarocSphere sends emails about what happens to a person: a booking, an order, a payment, a message, a review.
Two kinds can be switched off, each on its own; both are on at the start. The others are always sent.

| Switch | What stops when it is off |
|---|---|
| `reviews` | "A client reviewed you" (artisans and guides); "Would you like to leave a review?", one day after a session or a delivery (clients) |
| `messages` | "You have a new message", in a conversation or the support chat, and "Your support request is closed" |

A person switches them in their profile, signed in, or with the link at the bottom of one of these mails,
without signing in. The link opens a page of the landing site, for everyone: clients, artisans, guides and
staff. The bell of the app ([notifications.md](notifications.md)) is not affected: a kind that is off still
gives its notification.

**Screens that need it:** the profile or settings page of each app (two switches); on the landing site only,
the page `/stop-emails`.

## The flow

In the profile, in every app:

1. The person opens their settings → the app calls [`GET /api/account/email-preferences`](#get-apiaccountemail-preferences) → two switches, as they are now.
2. They change one → the app calls [`PUT /api/account/email-preferences`](#put-apiaccountemail-preferences) with **both** values → the switches as saved. A mail of that kind that had not left yet is not sent.

From a mail, on the landing site:

1. The person clicks "Stop receiving this kind of message" → their browser opens `https://www.marocsphere.com/stop-emails?kind=REVIEWS&token=…`.
2. The page says which kind it is about, from `kind`, and shows a button. **It calls nothing by itself**: mail programs open links on their own to check them, and would switch the mails off without the person.
3. They click the button → the page calls [`POST /api/public/email-preferences/stop`](#post-apipublicemail-preferencesstop) with `kind` and `token` as they are in the address → "You will no longer receive these messages".
4. The link is wrong (cut by a mail program, or too old) → `EMAIL_STOP_LINK_INVALID` → the page says so and leads to the profile, where the switches are.

The link has no end date and works any number of times. It only switches off: to switch on again, the person
uses their profile.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/account/email-preferences`](#get-apiaccountemail-preferences) | My two switches. |
| [`PUT /api/account/email-preferences`](#put-apiaccountemail-preferences) | Saves both. |
| [`POST /api/public/email-preferences/stop`](#post-apipublicemail-preferencesstop) | Switches one off from the link of a mail, without signing in. |

### `GET /api/account/email-preferences`

My two switches.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/email-preferences HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.reviews` | boolean | no | `true`: the mails about reviews are sent |
| `data.messages` | boolean | no | `true`: the mails about messages and support requests are sent |

```json
{ "success": true, "data": { "reviews": true, "messages": true } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `PUT /api/account/email-preferences`

Saves both switches. The mails of a kind switched off that had not left yet are removed.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The waiting mails of a kind switched off are never sent |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reviews` | boolean | yes | `true`, `false` | — | Send the mails about reviews |
| `messages` | boolean | yes | `true`, `false` | — | Send the mails about messages and support requests |

**Example request**

```http
PUT /api/account/email-preferences HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reviews": true, "messages": false }
```

**Success: `200 OK`**

The switches as saved, with the fields of [`GET`](#get-apiaccountemail-preferences).

```json
{ "success": true, "data": { "reviews": true, "messages": false } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `reviews` or `messages` is missing or `null`: `details.fields` names it | A bug in the app: put the switch back and show a generic error |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value cannot be read as a boolean (`"yes"`) | A bug in the app: put the switch back and show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `POST /api/public/email-preferences/stop`

Switches one kind off for the person the mail was sent to. A second call changes nothing and answers the same.

| | |
|---|---|
| Who may call it | Anyone with the link of a mail |
| Authentication | None. A session, if there is one, is not looked at: the link decides whose mails stop |
| Rate limit | 30 in 10 minutes per internet address, then `429 RATE_LIMITED` ([basics.md](basics.md#limits)) |
| Side effects | The waiting mails of this kind are never sent |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `kind` | string | yes | `REVIEWS`, `MESSAGES` | — | The `kind` of the address, as it is |
| `token` | string | yes | not blank, ≤ 200 characters | — | The `token` of the address, as it is |

**Example request**

```http
POST /api/public/email-preferences/stop HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "kind": "REVIEWS", "token": "6b2e446b30a1b2a0d4b9fe4b.Zk3v0nq1Yw7m2c8Rk5b4T1u9oJxP6sQeLhDgFaVtNiM" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.kind` | string | no | The kind that is off now: `REVIEWS` or `MESSAGES` |

```json
{ "success": true, "data": { "kind": "REVIEWS" } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `EMAIL_STOP_LINK_INVALID` | The token was cut or changed, is for the other kind, was made before a change of the server's key, or the account is closed | "This link is no longer valid", with a link to the profile |
| 400 | `VALIDATION_ERROR` | `kind` is missing, or `token` is missing, blank or too long | The same text as `EMAIL_STOP_LINK_INVALID` |
| 400 | `REQUEST_MALFORMED` | `kind` is not one of the two, or is blank | The same text as `EMAIL_STOP_LINK_INVALID` |
| 429 | `RATE_LIMITED` | Too many tries from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** in each app, two switches in the profile or settings (admin-dash and the landing site may leave
  `reviews` out for people who receive no review, and still send its value as it was read). On the landing site
  only, the page `/stop-emails`: it reads `kind` and `token` from the address, works signed in or not, is not
  indexed by search engines, and never calls the API before the button is clicked.
- **States:** loading, error (with a retry), saved; for `/stop-emails`: before the click, stopped, link not valid,
  too many tries.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the names and explanations of the two switches, `EMAIL_STOP_LINK_INVALID`, and the texts of
  the page. Suggested names: `EMAIL_PREFERENCES.<KEY>` and `EMAIL_PREFERENCES.ERROR.<CODE>`.
- **Rules to respect:** say that mails about bookings, orders and payments are always sent; keep the token out of
  logs and analytics.

## What changed for existing screens

Nothing breaks. The mails that carry the link are sent as soon as this version of the API is online: the page
`/stop-emails` of the landing site must be online first.
