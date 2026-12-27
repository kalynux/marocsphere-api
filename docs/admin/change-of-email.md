# Changing the email address

> For: every app: the landing site (clients), partner-dash (artisans, guides) and admin-dash (every staff role). Added 2026-12-27 (P1.5), last changed 2026-12-27 (P1.5).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A signed-in person gives a new address and their current password. A link goes to the **new** address. The
address of the account changes only when they use that link, **signed in to the same account**. Until then they
sign in with the old address, and all mails go there.

The link works **once, for one hour**. One change waits at a time: a new request replaces the one before, and only
the newest link works.

**Screens that need it:** the profile (a new form, and the change that waits), and the page the mail opens, `/change-email`.

## The mails

| When | To | What it says |
|---|---|---|
| The change is asked | the new address | The button that confirms, to `/change-email` in the app of the account's role |
| The change is asked | the old address | A new address was requested; if it was not you, choose a new password. The button opens the profile |
| The address has changed | the old address | It was changed; if it was not you, reply to the mail. The button opens the sign-in page |

The mails to the old address never say the new one. They are not sent when the old address was never
[confirmed](email-verification.md), because it may belong to somebody else, or when the mail server said that it does not exist.

## The flow

1. The person opens their profile → [`GET /api/account/email/change`](#get-apiaccountemailchange) → the form alone, or "Waiting for confirmation of amina.new@example.com" above it.
2. They give the new address and their current password → [`POST /api/account/email`](#post-apiaccountemail) → "We sent a link to amina.new@example.com. It works for one hour. Look in your spam folder too." The address shown as theirs does **not** change yet.
3. While a change waits, the profile offers:
   - **Send again**, or another address: the same form, password included → [`POST /api/account/email`](#post-apiaccountemail). The link before stops working;
   - **Cancel** → [`DELETE /api/account/email/change`](#delete-apiaccountemailchange) → the form alone.
4. The mail's button opens `/change-email#token=…`: the landing site for a client, partner-dash for an artisan or a guide, admin-dash for staff.
5. The page reads the token **after the `#`** (`location.hash`, not the query), and checks that somebody is signed in ([`GET /api/account/me`](sign-in-and-account.md#get-apiaccountme)).
   - Nobody: the sign-in form, with "Sign in with your current address, the old one". Keep the token in the memory of the page meanwhile, and come back to this page afterwards.
   - Somebody: a **button**, "Confirm my new address". Do not call the API without the click.
6. The click → [`POST /api/account/email/confirm`](#post-apiaccountemailconfirm) →
   - `200`: "Your address is now amina.new@example.com. Use it from now on to sign in."
   - `400 AUTH_EMAIL_LINK_INVALID`: read `GET /api/account/me` first. The account may have the new address already (a second click): then show the success. Otherwise: "This link is no longer valid, or it was sent for another account", and a button to the profile.
   - `409 AUTH_EMAIL_TAKEN`: "Another account uses this address now", and a button to the profile.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/account/email`](#post-apiaccountemail) | Sends the link to a new address. |
| [`GET /api/account/email/change`](#get-apiaccountemailchange) | The change that waits, if any. |
| [`DELETE /api/account/email/change`](#delete-apiaccountemailchange) | Cancels it. |
| [`POST /api/account/email/confirm`](#post-apiaccountemailconfirm) | Changes the address, with the link's token. |

### `POST /api/account/email`

Sends the link to a new address. The address of the account does not change yet.

| | |
|---|---|
| Who may call it | Any signed-in person, whatever the role, with a confirmed address or not |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 5 an hour per account, whatever the answer ([basics.md](basics.md#limits)) |
| Side effects | The link of an earlier request stops working; the two mails of a request ([the mails](#the-mails)) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `newEmail` | string | yes | a valid address, ≤ 254 characters | — | The new address. Upper and lower case are the same |
| `currentPassword` | string | yes | not blank, ≤ 200 characters | — | The password of the account |

**Example request**

```http
POST /api/account/email HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "newEmail": "amina.new@example.com", "currentPassword": "the current password" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.newEmail` | string | no | Where the link was sent, in lower case |
| `data.askedAt` | string (UTC time) | no | When the change was asked |
| `data.expiresAt` | string (UTC time) | no | Until when the link works: one hour later |

```json
{
  "success": true,
  "data": {
    "newEmail": "amina.new@example.com",
    "askedAt": "2026-12-27T14:05:12.417Z",
    "expiresAt": "2026-12-27T15:05:12.417Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `details.fields` names the field: `newEmail` missing, not an address or too long; `currentPassword` missing or too long | Show each message under its field |
| 400 | `AUTH_WRONG_PASSWORD` | The password is wrong. It is checked before the address | "This password is incorrect", under the password. Keep the address |
| 400 | `EMAIL_UNCHANGED` | The account has this address already | "This is already your address" |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 409 | `AUTH_EMAIL_TAKEN` | Another account has this address | "An account already exists with this email" |
| 429 | `RATE_LIMITED` | More than 5 requests in an hour, wrong passwords included. Nothing was sent; the link before still works | "Try again in 42 minutes", from `details.retryAfterSeconds` |

After any error, a change that waited before still waits.

Example, `409 AUTH_EMAIL_TAKEN`:

```json
{
  "success": false,
  "requestId": "7a0f2f0e-2c0f-4c53-9a3c-2b1f7c9d5e44",
  "error": {
    "code": "AUTH_EMAIL_TAKEN",
    "message": "An account already exists with this email",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/account/email/change`

The change that waits for its link, if any.

| | |
|---|---|
| Who may call it | Any signed-in person |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/email/change HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**, also when nothing waits: the three fields are then `null` together

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.newEmail` | string | yes | Where the link was sent |
| `data.askedAt` | string (UTC time) | yes | When the change was asked |
| `data.expiresAt` | string (UTC time) | yes | Until when the link works |

```json
{ "success": true, "data": { "newEmail": null, "askedAt": null, "expiresAt": null } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `DELETE /api/account/email/change`

Cancels the change that waits: its link stops working.

| | |
|---|---|
| Who may call it | Any signed-in person |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The mail with the link does not leave, if it has not left yet. No mail says that the change was cancelled |

**Body:** none.

**Example request**

```http
DELETE /api/account/email/change HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**, also when nothing waited

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | A note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Change cancelled" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `POST /api/account/email/confirm`

Changes the address of the signed-in account, with the token of the link.

| | |
|---|---|
| Who may call it | The signed-in person who asked for the change |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 30 tries in 10 minutes per internet address, together with the [confirmation of an address](email-verification.md) ([basics.md](basics.md#limits)) |
| Side effects | The person signs in with the new address from now on, and all mails go there. It counts as [confirmed](email-verification.md): what waited for that works at once. Sessions stay open, on every device. A [password reset](password-reset.md) link still waiting stops working. The old address is told ([the mails](#the-mails)) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `token` | string | yes | not blank, ≤ 200 characters | — | What follows `#token=` in the link, unchanged |

**Example request**

```http
POST /api/account/email/confirm HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "token": "the-token-of-the-link" }
```

**Success: `200 OK`**

`data` is the signed-in account, with its new `email` and `emailVerifiedAt`: the fields of
[`GET /api/account/me`](sign-in-and-account.md#get-apiaccountme).

```json
{
  "success": true,
  "data": {
    "id": "6a4f8f0a1c9d4e2b7f3a5c10",
    "email": "amina.new@example.com",
    "emailVerifiedAt": "2026-12-27T14:09:40.102Z",
    "role": "CLIENT",
    "firstName": "Amina",
    "lastName": "Tazi",
    "phone": "+212600000000",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "profileId": "6a4f8f0a1c9d4e2b7f3a5c11",
    "createdAt": "2026-12-25T10:31:31.666Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `AUTH_EMAIL_LINK_INVALID` | The link was used, replaced by a newer one, cancelled, or is older than one hour; the password changed since; or another account is signed in. One code for all of them | Step 6 of the flow |
| 400 | `VALIDATION_ERROR` | `details.fields.token`: missing or too long | The same screen as `AUTH_EMAIL_LINK_INVALID` |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | The sign-in form, then this page again. The link still works |
| 409 | `AUTH_EMAIL_TAKEN` | Another account took this address after the request. Nothing changed | "Another account uses this address now", and a button to the profile |
| 429 | `RATE_LIMITED` | Too many tries from this internet address: the link still works | "Try again in 4 minutes", from `details.retryAfterSeconds` |

Example, `400 AUTH_EMAIL_LINK_INVALID`:

```json
{
  "success": false,
  "requestId": "c1d9b7de-5b0a-4b8e-8d57-0e0c3f1a9b62",
  "error": {
    "code": "AUTH_EMAIL_LINK_INVALID",
    "message": "This link is no longer valid: ask for a new one",
    "statusCode": 400
  }
}
```

**Paging and sorting:** not a list.

## What ends a change that waits

Its link is used, one hour passes, a new request, "Cancel", a new password (from the profile or from a
[reset link](password-reset.md)), or the closing of the account.

## What the frontend must build

- **Each of the three apps, for its own users:**
  - in the profile: the form (new address, current password), and the change that waits with "Send again" and "Cancel";
  - the page `/change-email`, open to signed-out **and** signed-in people. The address is written in the mails: do not
    rename it. **It must be online before this version of the API.**
- **States:** for the form: ready, sending, sent, each error; for the page: signed out, ready to confirm, confirming, changed, link no longer valid, address taken, too many tries.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar; admin-dash fr, en): one text per
  error code of this feature (`AUTH_WRONG_PASSWORD`, `EMAIL_UNCHANGED`, `AUTH_EMAIL_TAKEN`, `AUTH_EMAIL_LINK_INVALID`,
  `RATE_LIMITED`), and the texts of the screens. Suggested names: `EMAIL_CHANGE.ERROR.<CODE>` and `EMAIL_CHANGE.<KEY>`.
- **Rules to respect:**
  - call the confirmation on a click only, never when the page opens;
  - remove the token from the address bar once it is read (`history.replaceState`), and never store or log it;
  - after the `200`, replace the account kept by the app with `data`, so the new address shows everywhere;
  - someone who mistyped their address at sign-up corrects it here: link to this form from the "Confirm your address" banner.

## What changed for existing screens

- The email of an account can now change: do not use it as an identifier, use `id`.
- `PUT /api/account/me` still ignores an `email`.
- A new password now also cancels a change of address that waits.
