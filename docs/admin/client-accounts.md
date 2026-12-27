# Client accounts

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff look after the clients' accounts: find one, correct their identity, suspend an abusive one, close the
account of someone who asks for it.

**Screens that need it:** client list, one client, client form.

## The flow

1. The list → [`GET /api/admin/clients`](#get-apiadminclients), with a status filter and a search.
2. One opens → [`GET /api/admin/clients/{id}`](#get-apiadminclientsid).
3. Staff create one → [`POST /api/admin/clients`](#post-apiadminclients), choose a first password and give it to the person, who changes it after signing in.
4. They edit → [`PUT /api/admin/clients/{id}`](#put-apiadminclientsid) with everything the form shows.
5. A problem → [`POST /api/admin/clients/{id}/suspend`](#post-apiadminclientsidsuspend), later [`POST /api/admin/clients/{id}/reactivate`](#post-apiadminclientsidreactivate). A person who leaves for good → [`DELETE /api/admin/clients/{id}`](#delete-apiadminclientsid).

## A client

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The client's profile id |
| `account` | object | no | The person behind the profile |
| `account.userId` | string | no | The account's id (not the profile's) |
| `account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `account.emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed; `null`: not yet, so some actions are refused ([email-delivery.md](email-delivery.md)) |
| `account.firstName` | string | yes | First name; `null` once the account is closed |
| `account.lastName` | string | yes | Last name; `null` once the account is closed |
| `account.phone` | string | yes | Phone number |
| `account.nationality` | string | yes | Nationality |
| `account.preferredLanguage` | string | yes | Language tag |
| `account.status` | string | no | `ENABLED`, `SUSPENDED` or `CLOSED` |
| `account.suspendedAt` | string (UTC time) | yes | When it was suspended; `null` when it is not |
| `account.suspendedReason` | string | yes | The reason staff gave |
| `account.emailUndeliverableAt` | string (UTC time) | yes | Since when no mail is sent to this address, because the mail server said it does not exist; `null` when mails are sent ([email-delivery.md](email-delivery.md)) |
| `account.emailUndeliverableReason` | string | yes | `ADDRESS_REFUSED` when the line above has a time, otherwise `null` |
| `account.lastLoginAt` | string (UTC time) | yes | Last sign-in |
| `account.createdAt` | string (UTC time) | no | When the account was created |
| `addresses[]` | array of objects | no | Delivery addresses |
| `addresses[].id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `addresses[].fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `addresses[].phone` | string | yes | Their phone number |
| `addresses[].line1` | string | yes | Street and number |
| `addresses[].line2` | string | yes | Second line |
| `addresses[].city` | string | no | City |
| `addresses[].postalCode` | string | yes | Postal code |
| `addresses[].countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `addresses[].isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "id": "6b2e449430a1b2a0d4b9fe63",
  "account": {
    "userId": "6b2e449430a1b2a0d4b9fe62",
    "email": "karim.idrissi@example.com",
    "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
    "firstName": "Karim",
    "lastName": "Idrissi",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:25:24.164Z"
  },
  "addresses": [],
  "createdAt": "2026-12-25T10:25:24.272Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/clients`](#get-apiadminclients) | The clients, newest account first. |
| [`GET /api/admin/clients/{id}`](#get-apiadminclientsid) | One client, closed ones included (without what identified the person). |
| [`POST /api/admin/clients`](#post-apiadminclients) | Creates a client: the account and its profile. |
| [`PUT /api/admin/clients/{id}`](#put-apiadminclientsid) | Changes the client's identity. |
| [`POST /api/admin/clients/{id}/suspend`](#post-apiadminclientsidsuspend) | Suspends a client. |
| [`POST /api/admin/clients/{id}/reactivate`](#post-apiadminclientsidreactivate) | Lifts the suspension. |
| [`DELETE /api/admin/clients/{id}`](#delete-apiadminclientsid) | Closes the account and removes what identifies the person. |

### `GET /api/admin/clients`

The clients, newest account first.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | every account that is not closed | `ENABLED`, `SUSPENDED`, `CLOSED` | One status |
| `q` | string | no | none | matched as typed, without case | Text in the email, first name or last name |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/clients?q=Idrissi&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a client](#a-client) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449430a1b2a0d4b9fe63",
      "account": {
        "userId": "6b2e449430a1b2a0d4b9fe62",
        "email": "karim.idrissi@example.com",
        "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
        "firstName": "Karim",
        "lastName": "Idrissi",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:24.164Z"
      },
      "addresses": [],
      "createdAt": "2026-12-25T10:25:24.272Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/clients/{id}`

One client, closed ones included (without what identified the person).

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The client's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
GET /api/admin/clients/6b2e449430a1b2a0d4b9fe63 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a client](#a-client) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449430a1b2a0d4b9fe63",
    "account": {
      "userId": "6b2e449430a1b2a0d4b9fe62",
      "email": "karim.idrissi@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
      "firstName": "Karim",
      "lastName": "Idrissi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:24.164Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No client with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/clients`

Creates a client: the account and its profile.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person can sign in with this password at once, and receives a link by mail to [confirm the address](email-verification.md) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person |
| `account.email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |
| `account.password` | string | yes | 8 to 72 characters; at most 72 bytes | — | The first password: staff choose it and pass it on |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |

**Example request**

```http
POST /api/admin/clients HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "email": "karim.idrissi@example.com",
    "password": "a first password",
    "firstName": "Karim",
    "lastName": "Idrissi",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  }
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a client](#a-client) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449430a1b2a0d4b9fe63",
    "account": {
      "userId": "6b2e449430a1b2a0d4b9fe62",
      "email": "karim.idrissi@example.com",
      "emailVerifiedAt": null,
      "firstName": "Karim",
      "lastName": "Idrissi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:24.164Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one. A password over 72 bytes is reported as `password`, not `account.password` | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "d2ff4164-a6fa-4c07-84e2-3ffb08c5bd60",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "account.password": "Password is required" } }
  }
}
```

**Paging and sorting:** not a list.

### `PUT /api/admin/clients/{id}`

Changes the client's identity. It replaces the whole of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None. The email and the password cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The client's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person's identity (not the email or password) |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |

**Example request**

```http
PUT /api/admin/clients/6b2e449430a1b2a0d4b9fe63 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "firstName": "Karim",
    "lastName": "Idrissi",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr"
  }
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a client](#a-client) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449430a1b2a0d4b9fe63",
    "account": {
      "userId": "6b2e449430a1b2a0d4b9fe62",
      "email": "karim.idrissi@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
      "firstName": "Karim",
      "lastName": "Idrissi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:24.164Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No client with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

Example, `409 ACCOUNT_CLOSED`:

```json
{
  "success": false,
  "requestId": "a3821888-69a3-472f-af2f-68336f39868d",
  "error": { "code": "ACCOUNT_CLOSED", "message": "This account is closed", "statusCode": 409 }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/clients/{id}/suspend`

Suspends a client.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end at once, and they cannot sign in |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The client's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why, for the staff only |

**Example request**

```http
POST /api/admin/clients/6b2e449430a1b2a0d4b9fe63/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Vérification en cours." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a client](#a-client) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449430a1b2a0d4b9fe63",
    "account": {
      "userId": "6b2e449430a1b2a0d4b9fe62",
      "email": "karim.idrissi@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
      "firstName": "Karim",
      "lastName": "Idrissi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "SUSPENDED",
      "suspendedAt": "2026-12-25T10:25:24.442Z",
      "suspendedReason": "Vérification en cours.",
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:24.164Z"
    },
    "…": "the other fields, as above"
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
| 404 | `NOT_FOUND` | No client with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `POST /api/admin/clients/{id}/reactivate`

Lifts the suspension.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | They can sign in again |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The client's **profile** id (`data.id`), not the account's `userId` |

**Body:** none.

**Example request**

```http
POST /api/admin/clients/6b2e449430a1b2a0d4b9fe63/reactivate HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a client](#a-client) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449430a1b2a0d4b9fe63",
    "account": {
      "userId": "6b2e449430a1b2a0d4b9fe62",
      "email": "karim.idrissi@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:24.164Z",
      "firstName": "Karim",
      "lastName": "Idrissi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:24.164Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No client with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `DELETE /api/admin/clients/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_CLOSE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end; their name, phone, addresses, favorites, itineraries, cart and assistant conversations are removed; bookings, orders and reviews stay, without their name |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The client's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
DELETE /api/admin/clients/6b2e449430a1b2a0d4b9fe63 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`** Closing an account that is already closed changes nothing and answers the same.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Account closed"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Account closed" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No client with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one client, the create and edit forms.
- **States:** loading, empty, error (with a retry), success; suspended (show the reason), closed (no action left).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `AUTH_EMAIL_TAKEN`), and the texts of the
  screens. Suggested names: `CLIENT_ACCOUNT.ERROR.<CODE>` and `CLIENT_ACCOUNT.<KEY>`.
- **Rules to respect:** hide what the person's permissions do not allow ([staff-and-permissions.md](staff-and-permissions.md)); ask twice before closing: it cannot be undone.

## What changed for existing screens

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
