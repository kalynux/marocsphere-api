# Auth and account — sign-up, login, logout, who am I

Step 3.1 (password and identity: 3.2). Source: `modules/auth/` (sign-up, login, logout, password) and `modules/users/` (`/api/account/me`).
Shared rules (envelope, error codes, the cookie): [../README.md](../README.md).

| Endpoint | Who | What |
|---|---|---|
| `POST /api/auth/register` | anyone | Create a CLIENT, ARTISAN or GUIDE account, and sign in |
| `POST /api/auth/login` | anyone | Sign in |
| `POST /api/auth/logout` | anyone | End the session (always succeeds) |
| `GET /api/account/me` | any signed-in user | Who is signed in |
| `PUT /api/account/me` | any signed-in user | Change my name, phone, nationality, language |
| `PUT /api/account/password` | any signed-in user | Change my password |

Every call needs `credentials: 'include'`, or the cookie is neither stored nor sent.

---

## The signed-in user

Login, sign-up and `/me` return the same object:

```json
{
  "id": "5eed00010000000000000006",
  "email": "artisan1@marocsphere.test",
  "role": "ARTISAN",
  "firstName": "Fatima",
  "lastName": "Zahra",
  "phone": null,
  "nationality": null,
  "preferredLanguage": "fr",
  "profileId": "5eed00030000000000000001",
  "createdAt": "2026-12-22T08:46:18.236Z"
}
```

- `role` decides the dashboard (table in [../README.md](../README.md#signing-in-the-session-cookie)).
- `profileId` is the id of the role's profile (client, artisan, guide…); `null` for roles
  without one (DEVELOPER, SUPER_ADMIN, ADMIN, ADMIN_DATA).
- `email` is always lowercase.

---

## `POST /api/auth/register`

Creates the account and its profile, then signs the user in: the response sets the cookie, so
the frontend can go straight to the dashboard.

```json
{
  "email": "sara@example.com",
  "password": "at least 8 characters",
  "firstName": "Sara",
  "lastName": "Alami",
  "phone": "+212 600 000 000",
  "nationality": "FR",
  "preferredLanguage": "fr",
  "role": "CLIENT"
}
```

| Field | Rules |
|---|---|
| `email` | required, valid, ≤ 254. Case is ignored: `Sara@X.com` and `sara@x.com` are one account |
| `password` | required, 8–72 characters and at most 72 bytes (an accented letter counts 2) |
| `firstName`, `lastName` | required, ≤ 80 |
| `phone` | optional, ≤ 30 |
| `nationality` | optional, ≤ 80 |
| `preferredLanguage` | optional, a tag like `fr`, `en`, `ar`, `en-GB`; default `fr` |
| `role` | required: `CLIENT`, `ARTISAN` or `GUIDE` |
| `artisan` | **required when `role` is `ARTISAN`**, ignored otherwise |
| `guide` | optional, for `GUIDE` |

### Artisan

```json
"artisan": {
  "craftCategory": "Poterie",
  "city": "Safi",
  "cooperativeId": "5eed00070000000000000001",
  "cooperativeName": null,
  "exportEligible": true
}
```

- `craftCategory` required (≤ 80); `city` optional (≤ 80); `exportEligible` optional, default `false`.
- **Cooperative (D-37)**, one of three:
  - `cooperativeId`: the artisan picked one from the search;
  - `cooperativeName`: theirs was not in the list. It is created, or the existing one is
    reused when only case, accents, spaces or punctuation differ (`Coopérative Al Fakhar` =
    `cooperative al-fakhar`);
  - neither: an independent artisan.

  Sending both is a `VALIDATION_ERROR`. The search: `GET /api/public/cooperatives/search?q=`
  ([../cooperatives/README.md](../cooperatives/README.md)).

### Guide

```json
"guide": { "city": "Fès", "languages": ["fr", "en", "ar"] }
```

Both optional; at most 10 languages. A new guide is **not yet listed or bookable**: an admin
certifies them first, then they set up their private tour ([../guides/README.md](../guides/README.md)).

### Answers

| Status | When |
|---|---|
| `201` | Created. `data` = `{ user, expiresAt }`, cookie set |
| `400 VALIDATION_ERROR` | A field: see `details.fields` (also `artisan` when missing, `artisan.cooperativeId` when unknown, `artisan.cooperativeName` when given with an id or with no letters) |
| `400 AUTH_ROLE_NOT_ALLOWED` | `role` is a staff role or DMC: those accounts are created by staff, or on the server |
| `400 REQUEST_MALFORMED` | `role` is not a known role, or the JSON is broken |
| `409 AUTH_EMAIL_TAKEN` | An account already uses this email |

---

## `POST /api/auth/login`

```json
{ "email": "sara@example.com", "password": "…" }
```

| Status | When |
|---|---|
| `200` | `data` = `{ user, expiresAt }`, cookie set |
| `400 VALIDATION_ERROR` | email or password missing |
| `401 AUTH_INVALID_CREDENTIALS` | Unknown email **or** wrong password: deliberately one answer, so the form cannot be used to find out who has an account |
| `403 AUTH_ACCOUNT_SUSPENDED` | Right password, but an admin suspended the account |
| `403 AUTH_ROLE_NO_DASHBOARD` | A DMC account: no dashboard yet |

A leftover or expired cookie never gets in the way: `/api/auth/**` ignores it.

## `POST /api/auth/logout`

No body. Always `200` with `message: "Signed out"`, and the cookie is cleared, whether or not
there was a session. The session's token is revoked on the server, so a copy of it stops
working too.

## `GET /api/account/me`

`200` with the signed-in user, or `401` when there is no valid session. Call it when an app
loads.

---

## `PUT /api/account/me`

Every role changes its own identity here (Step 3.2):

```json
{ "firstName": "Sara", "lastName": "Alami", "phone": "+33 6 00 00 00 00", "nationality": "FR", "preferredLanguage": "en" }
```

Same rules as sign-up: `firstName` and `lastName` required, the others optional. It replaces
the whole identity: a missing `phone` or `nationality` is cleared, a missing
`preferredLanguage` becomes `fr`. The email cannot be changed here (an `email` sent is ignored). `200` with the
signed-in user; `400 VALIDATION_ERROR`.

## `PUT /api/account/password`

```json
{ "currentPassword": "…", "newPassword": "at least 8 characters" }
```

| Status | When |
|---|---|
| `200` | Changed. `data` = `{ user, expiresAt }`, `message: "Password changed"`, and a **new cookie** |
| `400 AUTH_WRONG_PASSWORD` | `currentPassword` is wrong. Nothing changes, the session stays |
| `400 VALIDATION_ERROR` | `newPassword` is not 8–72 characters (72 bytes) |

Every other session of this account ends (other browsers and devices get `401
AUTH_TOKEN_REVOKED`); this browser stays signed in with the new cookie. Accounts an admin
created start with a password the admin chose: the person changes it here.

---

## When a session ends before it expires

The next call answers `401 AUTH_TOKEN_REVOKED` as soon as:

- the user logged out;
- an admin suspended or closed the account;
- the password was changed (sessions opened before the change end; the new one stays).

## Closed accounts (D-38)

Closing an account (an admin action: `DELETE /api/admin/<kind>/{id}`) removes what identifies the person:
email, names, phone, nationality, password, the client's addresses, the artisan's bio and
pick-up address, the guide's bio and licence. Orders, bookings, reviews and payouts stay, under
the same ids. The email is free again for a new account.

## Development accounts

After `seed`, every account in `core/seed/sets/AccountsSeed.java` (`developer@marocsphere.test`,
`superadmin@…`, `admin@…`, `data@…`, `support@…`,
`client1@…`, `artisan1@…`, `guide1@…`, …) signs in with the `SEED_PASSWORD` from your `.env`.
