# Support agents

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A support agent signs in to admin-dash and answers people in the support inbox
([support-inbox.md](support-inbox.md)). This is the only way to create an account with the role `SUPPORT`.
Other staff are in [staff-and-permissions.md](staff-and-permissions.md).

**Screens that need it:** support team list, one agent, agent form.

## The flow

1. The list → [`GET /api/admin/support-agents`](#get-apiadminsupport-agents), with a status filter and a search.
2. One opens → [`GET /api/admin/support-agents/{id}`](#get-apiadminsupport-agentsid).
3. Staff create one → [`POST /api/admin/support-agents`](#post-apiadminsupport-agents), choose a first password and give it to the person, who changes it after signing in.
4. They edit → [`PUT /api/admin/support-agents/{id}`](#put-apiadminsupport-agentsid) with everything the form shows.
5. A problem → [`POST /api/admin/support-agents/{id}/suspend`](#post-apiadminsupport-agentsidsuspend), later [`POST /api/admin/support-agents/{id}/reactivate`](#post-apiadminsupport-agentsidreactivate). A person who leaves for good → [`DELETE /api/admin/support-agents/{id}`](#delete-apiadminsupport-agentsid).

## A support agent

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The agent's profile id |
| `account` | object | no | The person behind the profile |
| `account.userId` | string | no | The account's id (not the profile's) |
| `account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `account.emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed: a staff address is, from the creation of the account |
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
| `specialty` | string | yes | What the agent deals with |
| `coverageArea` | string | yes | The area they cover |
| `createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "id": "6b2e449630a1b2a0d4b9fe7c",
  "account": {
    "userId": "6b2e449630a1b2a0d4b9fe7b",
    "email": "nadia.chraibi@example.com",
    "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
    "firstName": "Nadia",
    "lastName": "Chraibi",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:25:26.065Z"
  },
  "specialty": "Réservations",
  "coverageArea": "Maroc",
  "createdAt": "2026-12-25T10:25:26.172Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/support-agents`](#get-apiadminsupport-agents) | The support agents, newest account first. |
| [`GET /api/admin/support-agents/{id}`](#get-apiadminsupport-agentsid) | One support agent, closed ones included (without what identified the person). |
| [`POST /api/admin/support-agents`](#post-apiadminsupport-agents) | Creates a support agent: the account and its profile. |
| [`PUT /api/admin/support-agents/{id}`](#put-apiadminsupport-agentsid) | Changes the agent's identity and profile. |
| [`POST /api/admin/support-agents/{id}/suspend`](#post-apiadminsupport-agentsidsuspend) | Suspends a support agent. |
| [`POST /api/admin/support-agents/{id}/reactivate`](#post-apiadminsupport-agentsidreactivate) | Lifts the suspension. |
| [`DELETE /api/admin/support-agents/{id}`](#delete-apiadminsupport-agentsid) | Closes the account and removes what identifies the person. |

### `GET /api/admin/support-agents`

The support agents, newest account first.

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_VIEW` |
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
GET /api/admin/support-agents?q=Chraibi&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a support agent](#a-support-agent) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449630a1b2a0d4b9fe7c",
      "account": {
        "userId": "6b2e449630a1b2a0d4b9fe7b",
        "email": "nadia.chraibi@example.com",
        "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
        "firstName": "Nadia",
        "lastName": "Chraibi",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:26.065Z"
      },
      "specialty": "Réservations",
      "coverageArea": "Maroc",
      "createdAt": "2026-12-25T10:25:26.172Z"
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

### `GET /api/admin/support-agents/{id}`

One support agent, closed ones included (without what identified the person).

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The support agent's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
GET /api/admin/support-agents/6b2e449630a1b2a0d4b9fe7c HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support agent](#a-support-agent) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe7c",
    "specialty": "Réservations",
    "coverageArea": "Maroc",
    "account": {
      "userId": "6b2e449630a1b2a0d4b9fe7b",
      "email": "nadia.chraibi@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
      "firstName": "Nadia",
      "lastName": "Chraibi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:26.065Z"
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
| 404 | `NOT_FOUND` | No support agent with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/support-agents`

Creates a support agent: the account and its profile.

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person can sign in with this password at once |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person |
| `account.email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |
| `account.password` | string | yes | 12 to 72 characters; at most 72 bytes | — | The first password: staff choose it and pass it on |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | no | — | none | The agent's profile |
| `profile.specialty` | string | no | ≤ 120 characters | none | What the agent deals with |
| `profile.coverageArea` | string | no | ≤ 120 characters | none | The area they cover |

**Example request**

```http
POST /api/admin/support-agents HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "email": "nadia.chraibi@example.com",
    "password": "a first password",
    "firstName": "Nadia",
    "lastName": "Chraibi",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "specialty": "Réservations et paiements", "coverageArea": "Maroc" }
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support agent](#a-support-agent) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe7c",
    "specialty": "Réservations et paiements",
    "coverageArea": "Maroc",
    "account": {
      "userId": "6b2e449630a1b2a0d4b9fe7b",
      "email": "nadia.chraibi@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
      "firstName": "Nadia",
      "lastName": "Chraibi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:26.065Z"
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

### `PUT /api/admin/support-agents/{id}`

Changes the agent's identity and profile. It replaces the whole of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None. The email and the password cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The support agent's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person's identity (not the email or password) |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | no | — | none | The agent's profile, whole |
| `profile.specialty` | string | no | ≤ 120 characters | none | What the agent deals with |
| `profile.coverageArea` | string | no | ≤ 120 characters | none | The area they cover |

**Example request**

```http
PUT /api/admin/support-agents/6b2e449630a1b2a0d4b9fe7c HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "firstName": "Nadia",
    "lastName": "Chraibi",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "specialty": "Réservations", "coverageArea": "Maroc" }
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support agent](#a-support-agent) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe7c",
    "specialty": "Réservations",
    "coverageArea": "Maroc",
    "account": {
      "userId": "6b2e449630a1b2a0d4b9fe7b",
      "email": "nadia.chraibi@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
      "firstName": "Nadia",
      "lastName": "Chraibi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:26.065Z"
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
| 404 | `NOT_FOUND` | No support agent with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

Example, `409 ACCOUNT_CLOSED`:

```json
{
  "success": false,
  "requestId": "ede5cab8-ec12-4be2-9185-3202d5f4126f",
  "error": { "code": "ACCOUNT_CLOSED", "message": "This account is closed", "statusCode": 409 }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/support-agents/{id}/suspend`

Suspends a support agent.

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end at once, and they cannot sign in; their open conversations go back to the queue |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The support agent's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why, for the staff only |

**Example request**

```http
POST /api/admin/support-agents/6b2e449630a1b2a0d4b9fe7c/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Vérification en cours." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support agent](#a-support-agent) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe7c",
    "account": {
      "userId": "6b2e449630a1b2a0d4b9fe7b",
      "email": "nadia.chraibi@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
      "firstName": "Nadia",
      "lastName": "Chraibi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "SUSPENDED",
      "suspendedAt": "2026-12-25T10:25:26.315Z",
      "suspendedReason": "Vérification en cours.",
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:26.065Z"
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
| 404 | `NOT_FOUND` | No support agent with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `POST /api/admin/support-agents/{id}/reactivate`

Lifts the suspension.

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | They can sign in again |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The support agent's **profile** id (`data.id`), not the account's `userId` |

**Body:** none.

**Example request**

```http
POST /api/admin/support-agents/6b2e449630a1b2a0d4b9fe7c/reactivate HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support agent](#a-support-agent) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449630a1b2a0d4b9fe7c",
    "account": {
      "userId": "6b2e449630a1b2a0d4b9fe7b",
      "email": "nadia.chraibi@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:26.065Z",
      "firstName": "Nadia",
      "lastName": "Chraibi",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:26.065Z"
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
| 404 | `NOT_FOUND` | No support agent with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `DELETE /api/admin/support-agents/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `SUPPORT_STAFF_CLOSE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end; what identifies them is removed; their open conversations go back to the queue |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The support agent's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
DELETE /api/admin/support-agents/6b2e449630a1b2a0d4b9fe7c HTTP/1.1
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
| 404 | `NOT_FOUND` | No support agent with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one agent, the create and edit forms.
- **States:** loading, empty, error (with a retry), success; suspended (show the reason), closed (no action left).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `AUTH_EMAIL_TAKEN`), and the texts of the
  screens. Suggested names: `SUPPORT_AGENT.ERROR.<CODE>` and `SUPPORT_AGENT.<KEY>`.
- **Rules to respect:** hide what the person's permissions do not allow ([staff-and-permissions.md](staff-and-permissions.md)); ask twice before closing: it cannot be undone.

## What changed for existing screens

- Since P1.3 (2026-12-27), the first password has at least 12 characters (it was 8), or `400 VALIDATION_ERROR` on
  `account.password`: ask for 12 in the form. Passwords already in use keep working.
- Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
