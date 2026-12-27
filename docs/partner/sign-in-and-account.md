# Sign-in and my account

> For: every app: the landing site (clients, visitors), partner-dash (artisans, guides) and admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A person signs in with their email and password, on any of the three apps: one session is shared by
all of them. They can change their name, phone, nationality and language, and their password. Changing
the password ends their sessions on every other device. The email is changed
with a link: [change-of-email.md](change-of-email.md). A forgotten
password: [password-reset.md](password-reset.md).

**Screens that need it:** sign-in page, app start-up, account or settings page, sign-out button.

## The flow

1. The app starts → it calls [`GET /api/account/me`](#get-apiaccountme) → the person is signed in (`200`) or not (`401`: show the sign-in).
2. The person fills in the sign-in form → [`POST /api/auth/login`](#post-apiauthlogin) → the app of their `role` opens ([basics.md](basics.md)). A wrong email and a wrong password give the same answer, on purpose. After several wrong passwords there is [a wait](#after-wrong-passwords).
3. On the account page they change their details → [`PUT /api/account/me`](#put-apiaccountme) → the page shows the saved values.
4. They change their password → [`PUT /api/account/password`](#put-apiaccountpassword) → this browser stays signed in; every other device must sign in again.
5. They sign out → [`POST /api/auth/logout`](#post-apiauthlogout) → the public home page or the sign-in.

## The signed-in person

Sign-in, [`GET /api/account/me`](#get-apiaccountme) and [`PUT /api/account/me`](#put-apiaccountme) answer the same object.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The account's id |
| `email` | string | no | Email address, in lower case |
| `emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed; `null`: not yet, so some actions are refused ([email-verification.md](email-verification.md)) |
| `role` | string | no | Decides the app the person goes to ([basics.md](basics.md)). One of `CLIENT`, `ARTISAN`, `GUIDE`, `DMC`, `SUPPORT`, `ADMIN`, `ADMIN_DATA`, `SUPER_ADMIN`, `DEVELOPER` |
| `firstName` | string | no | First name |
| `lastName` | string | no | Last name |
| `phone` | string | yes | Phone number |
| `nationality` | string | yes | Nationality, as typed or as a country code |
| `preferredLanguage` | string | no | Language tag: `fr`, `en`, `ar` |
| `profileId` | string | yes | The id of the role's profile (client, artisan, guide…): the id public pages and bookings use. `null` for staff without a profile |
| `createdAt` | string (UTC time) | no | When the account was created |

```json
{
  "id": "6b2e445f30a1b2a0d4b9fdd3",
  "email": "amina.tazi@example.com",
  "emailVerifiedAt": "2026-12-25T10:31:31.666Z",
  "role": "CLIENT",
  "firstName": "Amina",
  "lastName": "Tazi",
  "phone": "+33 6 00 00 00 03",
  "nationality": "FR",
  "preferredLanguage": "fr",
  "profileId": "6b2e445f30a1b2a0d4b9fdd4",
  "createdAt": "2026-12-25T10:24:31.666Z"
}
```

## After wrong passwords

Three wrong passwords in a row on one email are free. From the fourth on, each one starts a wait, during
which **every** sign-in on that email is refused with `429 RATE_LIMITED`, on every device and **with the
right password too**:

| Wrong password in a row | 1st to 3rd | 4th | 5th | 6th | 7th | 8th | 9th | 10th and more |
|---|---|---|---|---|---|---|---|---|
| Wait that follows | none | 1 min | 2 min | 4 min | 8 min | 15 min | 30 min | 60 min |

- The wrong password that starts a wait still answers `401 AUTH_INVALID_CREDENTIALS`; the next try gets the `429`.
- Tries refused during the wait never make it longer. They do count towards the 30 tries in 10 minutes of the internet address.
- A successful sign-in, a [password reset](password-reset.md), or 24 hours without a wrong password, sets the count back to zero.
- An email without account waits the same way: a `429` does not mean that the account exists, so never say so.
- At the 10th wrong password in a row, the account's owner gets an email, once a day at most.
- People already signed in are not affected.

On the `429`, show "Too many tries. Try again in 4 minutes", from `details.retryAfterSeconds`, and disable
the button until then. Disable it too while a sign-in is being answered: a double click counts as two tries.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/auth/login`](#post-apiauthlogin) | Signs the person in and sets the session cookie. |
| [`POST /api/auth/logout`](#post-apiauthlogout) | Ends the session. |
| [`GET /api/account/me`](#get-apiaccountme) | The signed-in person. |
| [`PUT /api/account/me`](#put-apiaccountme) | Changes my details. |
| [`PUT /api/account/password`](#put-apiaccountpassword) | Changes my password. |

### `POST /api/auth/login`

Signs the person in and sets the session cookie.

| | |
|---|---|
| Who may call it | Anyone (an old or expired cookie does not get in the way) |
| Authentication | None |
| Rate limit | 30 tries in 10 minutes per internet address, and [a growing wait after wrong passwords](#after-wrong-passwords) |
| Side effects | Sets the `ms_session` cookie; updates the last sign-in date; at the 10th wrong password in a row, an email to the account's owner |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `email` | string | yes | not blank, ≤ 254 characters | — | Upper and lower case are the same |
| `password` | string | yes | not blank, ≤ 200 characters | — | The password |

**Example request**

```http
POST /api/auth/login HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "email": "client1@example.com", "password": "the current password" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.user` | object | no | The signed-in person ([the signed-in person](#the-signed-in-person)) |
| `data.expiresAt` | string (UTC time) | no | When the session ends: 24 hours after sign-in, it is not extended |

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "5eed00010000000000000004",
      "email": "client1@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:28.053Z",
      "role": "CLIENT",
      "firstName": "Sophie",
      "lastName": "Martin",
      "phone": null,
      "nationality": "FR",
      "preferredLanguage": "fr",
      "profileId": "5eed00020000000000000001",
      "createdAt": "2026-12-25T10:24:28.053Z"
    },
    "expiresAt": "2026-12-26T10:24:29.931Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_INVALID_CREDENTIALS` | Unknown email or wrong password: one answer for both, so nobody can find out who has an account | "Email or password is incorrect", keep the email in the form |
| 403 | `AUTH_ACCOUNT_SUSPENDED` | Right password, but staff suspended the account | "This account is suspended", with a way to contact MarocSphere |
| 403 | `AUTH_ROLE_NO_DASHBOARD` | Right password, but the account is a `DMC`: there is no app for it yet | "This type of account cannot sign in yet" |
| 429 | `RATE_LIMITED` | Too many wrong passwords on this email, or too many tries from this internet address. The password was not read: a right one is refused too | "Too many tries. Try again in 4 minutes", from `details.retryAfterSeconds` ([after wrong passwords](#after-wrong-passwords)) |

Example, `401 AUTH_INVALID_CREDENTIALS`:

```json
{
  "success": false,
  "requestId": "00ef031b-b8df-482d-9c79-38f6ea83aee3",
  "error": {
    "code": "AUTH_INVALID_CREDENTIALS",
    "message": "Email or password is incorrect",
    "statusCode": 401
  }
}
```

Example, `429 RATE_LIMITED`:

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

**Paging and sorting:** not a list.

### `POST /api/auth/logout`

Ends the session. It always succeeds, signed in or not.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | Clears the cookie; the session stops working on the server too |

**Body:** none.

**Example request**

```http
POST /api/auth/logout HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Signed out"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Signed out" }
```

**Errors:** only the ones every endpoint can answer ([basics.md](basics.md)).

**Paging and sorting:** not a list.

### `GET /api/account/me`

The signed-in person. A `401` means nobody is signed in.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/me HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the signed-in person](#the-signed-in-person) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e445f30a1b2a0d4b9fdd3",
    "email": "amina.tazi@example.com",
    "emailVerifiedAt": "2026-12-25T10:31:31.666Z",
    "role": "CLIENT",
    "firstName": "Amina",
    "lastName": "Tazi",
    "phone": "+33 6 00 00 00 03",
    "nationality": "FR",
    "preferredLanguage": "fr",
    "profileId": "6b2e445f30a1b2a0d4b9fdd4",
    "createdAt": "2026-12-25T10:24:31.666Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `PUT /api/account/me`

Changes my details. It replaces all of them: a field left out is cleared, and a language left out becomes `fr`.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None. An `email` sent here is ignored: [change-of-email.md](change-of-email.md) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `phone` | string | no | ≤ 30 characters | none | Phone number |
| `nationality` | string | no | ≤ 80 characters | none | Nationality |
| `preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |

**Example request**

```http
PUT /api/account/me HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "firstName": "Amina",
  "lastName": "Tazi",
  "phone": "+33 6 00 00 00 04",
  "nationality": "FR",
  "preferredLanguage": "en"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the signed-in person](#the-signed-in-person) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e445f30a1b2a0d4b9fdd3",
    "email": "amina.tazi@example.com",
    "emailVerifiedAt": "2026-12-25T10:31:31.666Z",
    "role": "CLIENT",
    "firstName": "Amina",
    "lastName": "Tazi",
    "phone": "+33 6 00 00 00 04",
    "nationality": "FR",
    "preferredLanguage": "en",
    "profileId": "6b2e445f30a1b2a0d4b9fdd4",
    "createdAt": "2026-12-25T10:24:31.666Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `PUT /api/account/password`

Changes my password.

| | |
|---|---|
| Who may call it | Anyone signed in |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 10 tries an hour per account, whatever the answer ([basics.md](basics.md#limits)) |
| Side effects | Ends every other session of the account and sets a new cookie for this browser; cancels a [password reset](password-reset.md) link and a [change of address](change-of-email.md) still waiting; an email tells the person that their password was changed |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `currentPassword` | string | yes | not blank, ≤ 200 characters | — | The password in use now |
| `newPassword` | string | yes | not blank, 8 to 72 characters, **at least 12 for staff**; at most 72 bytes (an accented letter counts 2) | — | The new password |

**Example request**

```http
PUT /api/account/password HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "currentPassword": "a long password",
  "newPassword": "another long password"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.user` | object | no | The signed-in person ([the signed-in person](#the-signed-in-person)) |
| `data.expiresAt` | string (UTC time) | no | When the session ends: 24 hours after sign-in, it is not extended |
| `message` | string | no | `"Password changed"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "6b2e445f30a1b2a0d4b9fdd3",
      "email": "amina.tazi@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:31.666Z",
      "role": "CLIENT",
      "firstName": "Amina",
      "lastName": "Tazi",
      "phone": "+33 6 00 00 00 04",
      "nationality": "FR",
      "preferredLanguage": "en",
      "profileId": "6b2e445f30a1b2a0d4b9fdd4",
      "createdAt": "2026-12-25T10:24:31.666Z"
    },
    "expiresAt": "2026-12-26T10:24:33Z"
  },
  "message": "Password changed"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `AUTH_WRONG_PASSWORD` | `currentPassword` is wrong: nothing changed, the session stays | Show it under the current password |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 429 | `RATE_LIMITED` | Too many tries: nothing changed, the session stays | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

Example, `400 AUTH_WRONG_PASSWORD`:

```json
{
  "success": false,
  "requestId": "0e4de98a-6052-40de-bc79-df869ffd8ad4",
  "error": {
    "code": "AUTH_WRONG_PASSWORD",
    "message": "The current password is incorrect",
    "statusCode": 400
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the sign-in form; the account form (details, and password in its own form); the sign-out action.
- **States:** loading, empty, error (with a retry), success; signed out, signing in, session ended (any `401`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`AUTH_ACCOUNT_SUSPENDED`, `AUTH_INVALID_CREDENTIALS`, `AUTH_ROLE_NO_DASHBOARD`, `AUTH_WRONG_PASSWORD`), and the texts of the
  screens. Suggested names: `ACCOUNT.ERROR.<CODE>` and `ACCOUNT.<KEY>`.
- **Rules to respect:** never say whether an email has an account; after any `401`, forget the person and show the sign-in; staff-made accounts start with a password someone else chose, so invite the person to change it.

## What changed for existing screens

- 2026-12-27 (P1.3): a new **staff** password has at least 12 characters (it was 8): admin-dash asks for 12 in its
  password form. Nothing changes for clients, artisans and guides.
