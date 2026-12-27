# DMC accounts

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A DMC (destination management company) is a local agency that artisans and guides may work with. It has no
app yet: its account has no password and cannot sign in, so there is nothing to suspend. It exists so an
artisan or a guide can be linked to it (`dmcId`).

**Screens that need it:** DMC list, one DMC, DMC form, DMC choice in the artisan and guide forms.

## The flow

1. The list → [`GET /api/admin/dmcs`](#get-apiadmindmcs), with a status filter and a search.
2. One opens → [`GET /api/admin/dmcs/{id}`](#get-apiadmindmcsid).
3. Staff create one → [`POST /api/admin/dmcs`](#post-apiadmindmcs).
4. They edit → [`PUT /api/admin/dmcs/{id}`](#put-apiadmindmcsid) with everything the form shows.
5. An artisan or a guide is linked by sending the DMC's `id` as `dmcId` ([artisan-accounts.md](artisan-accounts.md), [guide-accounts.md](guide-accounts.md)).
6. It is no longer used → [`DELETE /api/admin/dmcs/{id}`](#delete-apiadmindmcsid).

## A DMC

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The DMC's id: the `dmcId` of artisans and guides |
| `account` | object | no | The contact person |
| `account.userId` | string | no | The account's id (not the profile's) |
| `account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `account.emailVerifiedAt` | string (UTC time) | yes | Usually `null`: a DMC cannot sign in, so it receives no link and nothing waits for it. Do not show it |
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
| `companyName` | string | no | Name of the agency |
| `coverageArea` | string | yes | Where it works |
| `createdAt` | string (UTC time) | no | When it was created |

```json
{
  "id": "6b2e449530a1b2a0d4b9fe77",
  "account": {
    "userId": "6b2e449530a1b2a0d4b9fe76",
    "email": "contact@example.com",
    "emailVerifiedAt": null,
    "firstName": "Rachid",
    "lastName": "Bennani",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:25:25.810Z"
  },
  "companyName": "Atlas DMC",
  "coverageArea": "Marrakech-Safi",
  "createdAt": "2026-12-25T10:25:25.819Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/dmcs`](#get-apiadmindmcs) | The DMCs, newest account first. |
| [`GET /api/admin/dmcs/{id}`](#get-apiadmindmcsid) | One DMC, closed ones included (without what identified the person). |
| [`POST /api/admin/dmcs`](#post-apiadmindmcs) | Creates a DMC: the account and its profile. |
| [`PUT /api/admin/dmcs/{id}`](#put-apiadmindmcsid) | Changes the contact person's identity and the agency. |
| [`DELETE /api/admin/dmcs/{id}`](#delete-apiadmindmcsid) | Closes the account and removes what identifies the person. |

### `GET /api/admin/dmcs`

The DMCs, newest account first.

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
GET /api/admin/dmcs?q=Bennani&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a DMC](#a-dmc) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449530a1b2a0d4b9fe77",
      "account": {
        "userId": "6b2e449530a1b2a0d4b9fe76",
        "email": "contact@example.com",
        "emailVerifiedAt": null,
        "firstName": "Rachid",
        "lastName": "Bennani",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:25.810Z"
      },
      "companyName": "Atlas DMC",
      "coverageArea": "Marrakech-Safi",
      "createdAt": "2026-12-25T10:25:25.819Z"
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

### `GET /api/admin/dmcs/{id}`

One DMC, closed ones included (without what identified the person).

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The DMC's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
GET /api/admin/dmcs/6b2e449530a1b2a0d4b9fe77 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a DMC](#a-dmc) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe77",
    "companyName": "Atlas DMC",
    "coverageArea": "Marrakech-Safi",
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe76",
      "email": "contact@example.com",
      "emailVerifiedAt": null,
      "firstName": "Rachid",
      "lastName": "Bennani",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.810Z"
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
| 404 | `NOT_FOUND` | No DMC with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/dmcs`

Creates a DMC: the account and its profile.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None: a DMC has no password, and one sent is ignored |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The contact person |
| `account.email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | yes | — | — | The agency |
| `profile.companyName` | string | yes | not blank, ≤ 120 characters | — | Name of the agency |
| `profile.coverageArea` | string | no | ≤ 120 characters | none | Where it works |

**Example request**

```http
POST /api/admin/dmcs HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "email": "contact@example.com",
    "firstName": "Rachid",
    "lastName": "Bennani",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "companyName": "Atlas DMC", "coverageArea": "Marrakech et le sud" }
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a DMC](#a-dmc) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe77",
    "companyName": "Atlas DMC",
    "coverageArea": "Marrakech et le sud",
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe76",
      "email": "contact@example.com",
      "emailVerifiedAt": null,
      "firstName": "Rachid",
      "lastName": "Bennani",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.810Z"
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
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email |

**Paging and sorting:** not a list.

### `PUT /api/admin/dmcs/{id}`

Changes the contact person's identity and the agency. It replaces the whole of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None. The email cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The DMC's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The contact person's identity (not the email) |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | yes | — | — | The agency |
| `profile.companyName` | string | yes | not blank, ≤ 120 characters | — | Name of the agency |
| `profile.coverageArea` | string | no | ≤ 120 characters | none | Where it works |

**Example request**

```http
PUT /api/admin/dmcs/6b2e449530a1b2a0d4b9fe77 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "firstName": "Rachid",
    "lastName": "Bennani",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "companyName": "Atlas DMC", "coverageArea": "Marrakech-Safi" }
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a DMC](#a-dmc) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe77",
    "companyName": "Atlas DMC",
    "coverageArea": "Marrakech-Safi",
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe76",
      "email": "contact@example.com",
      "emailVerifiedAt": null,
      "firstName": "Rachid",
      "lastName": "Bennani",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.810Z"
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
| 404 | `NOT_FOUND` | No DMC with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

Example, `409 ACCOUNT_CLOSED`:

```json
{
  "success": false,
  "requestId": "5eca58bf-2a3b-4616-889e-182b05c30878",
  "error": { "code": "ACCOUNT_CLOSED", "message": "This account is closed", "statusCode": 409 }
}
```

**Paging and sorting:** not a list.

### `DELETE /api/admin/dmcs/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_CLOSE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | What identifies the contact person is removed |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The DMC's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
DELETE /api/admin/dmcs/6b2e449530a1b2a0d4b9fe77 HTTP/1.1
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
| 404 | `NOT_FOUND` | No DMC with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one DMC, the create and edit forms.
- **States:** loading, empty, error (with a retry), success; suspended (show the reason), closed (no action left).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `AUTH_EMAIL_TAKEN`), and the texts of the
  screens. Suggested names: `DMC_ACCOUNT.ERROR.<CODE>` and `DMC_ACCOUNT.<KEY>`.
- **Rules to respect:** hide what the person's permissions do not allow ([staff-and-permissions.md](staff-and-permissions.md)); ask twice before closing: it cannot be undone.

## What changed for existing screens

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
