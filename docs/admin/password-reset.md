# Forgotten password

> For: every app: the landing site (clients), partner-dash (artisans, guides) and admin-dash (staff). Added 2026-12-27 (P1.3), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A person who forgot their password types their email and receives a link. The link opens a page of
**their** app, where they choose a new password; then they sign in with it. The link works **once**, for
**one hour**, and **only the newest one works**: asking again cancels the link before it.

Nobody can find out here who has an account: the answer is the same for every address.

**Screens that need it:** a "Forgot password" page, linked from the sign-in, and the page the mail opens, `/reset-password`.

## The flow

1. On the sign-in, the person clicks "Forgot password" → a page with one field, the email.
2. They send it → [`POST /api/auth/password-reset`](#post-apiauthpassword-reset) → the page says "If an account has this email, a link is on its way. It works for one hour." Show it for every `200`: the app cannot know more.
3. The mail arrives, usually within a minute, in the language of the account. Its button opens `/reset-password#token=…` in the app of the account's role:

   | Role | The link opens |
   |---|---|
   | `CLIENT` | the landing site |
   | `ARTISAN`, `GUIDE` | partner-dash |
   | every staff role | admin-dash |

   So a person who asked on another app still lands in the right one.
4. The page reads the token **after the `#`** (`location.hash`, not the query), and shows the form: the new password. Without a token, show the "link no longer valid" message below.
5. They send it → [`POST /api/auth/password-reset/confirm`](#post-apiauthpassword-resetconfirm) →
   - `200`: "Your password was changed", then the **sign-in page**. Nobody is signed in by the reset.
   - `400 AUTH_RESET_LINK_INVALID`: the link was used, replaced by a newer one, or is older than an hour → "This link is no longer valid", with a button to ask for a new one.
   - `400 VALIDATION_ERROR`: the password is too short → show it under the field. The link still works.
6. A second mail tells the person that their password was changed. The same mail leaves when the password is
   changed from the profile. Its button opens the sign-in page (`/login`).

Who gets a link: every account that can sign in. A **suspended** person can choose a new password too; the
sign-in then answers `403 AUTH_ACCOUNT_SUSPENDED`, as usual. A `DMC` account gets no mail: it has no app yet.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/auth/password-reset`](#post-apiauthpassword-reset) | Sends a link to this email, if an account has it. |
| [`POST /api/auth/password-reset/confirm`](#post-apiauthpassword-resetconfirm) | Sets the new password with the link's token. |

### `POST /api/auth/password-reset`

Sends a link to this email, if an account has it.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 3 an hour for one email address, account or not; and 10 an hour per internet address ([basics.md](basics.md#limits)) |
| Side effects | A mail with a link, valid one hour; every link sent to this account before stops working |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |

**Example request**

```http
POST /api/auth/password-reset HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "email": "amina.tazi@example.com" }
```

**Success: `200 OK`**, with or without an account

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | A note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "If an account has this email, a link is on its way" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `email` is missing or is not an address: `details.fields.email` | Show it under the field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many requests for this email, or from this internet address: no mail was sent | "Try again in 42 minutes", from `details.retryAfterSeconds`, and "look in your spam folder". It does **not** mean that the account exists |

Example, `429 RATE_LIMITED`:

```json
{
  "success": false,
  "requestId": "1d636646-7b95-4535-a446-9688177a78ed",
  "error": {
    "code": "RATE_LIMITED",
    "message": "Too many attempts, try again later",
    "statusCode": 429,
    "details": { "retryAfterSeconds": 3570 }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/auth/password-reset/confirm`

Sets the new password with the link's token.

| | |
|---|---|
| Who may call it | Anyone who has the link |
| Authentication | None: the token is the proof |
| Rate limit | 30 tries in 10 minutes per internet address ([basics.md](basics.md#limits)) |
| Side effects | Every session of the account ends, on every device; the [wait after wrong passwords](sign-in-and-account.md#after-wrong-passwords) ends; the link stops working; a [change of address](change-of-email.md) still waiting is cancelled; a mail tells the person; their address counts as [confirmed](email-verification.md). No session is opened and no cookie is set |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `token` | string | yes | not blank, ≤ 200 characters | — | What follows `#token=` in the link, unchanged |
| `newPassword` | string | yes | not blank, 8 to 72 characters, **at least 12 for staff**; at most 72 bytes (an accented letter counts 2) | — | The new password |

**Example request**

```http
POST /api/auth/password-reset/confirm HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "token": "the-token-of-the-link",
  "newPassword": "a new long password"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | A note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Password changed: sign in with the new one" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `AUTH_RESET_LINK_INVALID` | The link was used, replaced by a newer one, is older than an hour, or never existed; or the account was closed; or its password was changed since. One code for all of them | "This link is no longer valid", with a button to the "Forgot password" page |
| 400 | `VALIDATION_ERROR` | `details.fields.newPassword`: too short or too long; the link still works. `details.fields.token`: missing or too long | Password: show it under the field. Token: the same screen as `AUTH_RESET_LINK_INVALID` |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many tries from this internet address: nothing changed, the link still works | "Try again in 4 minutes", from `details.retryAfterSeconds` |

Example, `400 AUTH_RESET_LINK_INVALID`:

```json
{
  "success": false,
  "requestId": "202623df-4577-4150-8519-f3747d2b84d6",
  "error": {
    "code": "AUTH_RESET_LINK_INVALID",
    "message": "This link is no longer valid: ask for a new one",
    "statusCode": 400
  }
}
```

Example, a staff password that is too short:

```json
{
  "success": false,
  "requestId": "0b8200b9-9806-49cb-99cf-26943ee4e720",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "newPassword": "A staff password is at least 12 characters" } }
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** "Forgot password" (one field), linked from the sign-in; `/reset-password` (the new password),
  open to signed-out **and** signed-in people. The address `/reset-password` and `/login` are written in the
  mails: do not rename them.
- **States:** sending, sent ("If an account has this email…"), link no longer valid, password changed, too many
  tries (with the time), error with a retry.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`AUTH_RESET_LINK_INVALID`, `RATE_LIMITED`), and
  the texts of the screens. Suggested names: `PASSWORD_RESET.ERROR.<CODE>` and `PASSWORD_RESET.<KEY>`.
- **Rules to respect:**
  - never say whether an account exists, neither after the `200` nor after the `429`;
  - disable the button while the request is being answered: a double click sends two mails, and only the newest link works;
  - remove the token from the address bar once it is read (`history.replaceState`), and never store or log it;
  - ask for 8 characters at least on the landing site and partner-dash, **12 on admin-dash**;
  - after the change, go to the sign-in, never straight to the account: the reset opens no session, and those of this account have ended. If this browser is signed in to **another** account, that session goes on: sign it out first ([`POST /api/auth/logout`](sign-in-and-account.md#post-apiauthlogout)).

## What changed for existing screens

- The sign-in gets a "Forgot password" link (on the landing site it exists and leads nowhere today).
- Admin-dash: a staff password now has at least **12** characters everywhere: the password form of the profile
  ([sign-in-and-account.md](sign-in-and-account.md#put-apiaccountpassword)) and the first password of a support agent.
  8 to 11 characters are refused with `400 VALIDATION_ERROR`. Passwords already in use keep working.
