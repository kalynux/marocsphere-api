# Guide accounts and certification

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff look after the guides' accounts and profiles, and **certify** them: visitors only see a guide who is
certified, available and enabled (`listed`). A guide who changes their licence number goes back to
`PENDING` and waits for staff.

**Screens that need it:** guide list, one guide, guide form, certification.

## The flow

1. The list → [`GET /api/admin/guides`](#get-apiadminguides), with a status filter and a search.
2. One opens → [`GET /api/admin/guides/{id}`](#get-apiadminguidesid).
3. Staff create one → [`POST /api/admin/guides`](#post-apiadminguides), choose a first password and give it to the person, who changes it after signing in.
4. They edit → [`PUT /api/admin/guides/{id}`](#put-apiadminguidesid) with everything the form shows.
5. They check the licence, then set `certificationStatus` to `CERTIFIED` or `REJECTED` in the same `PUT`; `profile.available: true` can go with it.
6. A problem → [`POST /api/admin/guides/{id}/suspend`](#post-apiadminguidesidsuspend), later [`POST /api/admin/guides/{id}/reactivate`](#post-apiadminguidesidreactivate). A person who leaves for good → [`DELETE /api/admin/guides/{id}`](#delete-apiadminguidesid).

## Certification

Changing `certificationStatus` or `certificationScore` needs the permission `GUIDES_CERTIFY` as well as
`ACCOUNTS_EDIT`. Someone without it still sends both back unchanged. Staff may change the licence number
without losing the certification.

## A guide

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The guide's profile id |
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
| `bio` | string | yes | Presentation |
| `city` | string | yes | City |
| `languages` | string array | no | Languages spoken |
| `specialties` | string array | no | Specialties |
| `yearsOfExperience` | integer | yes | Years of experience |
| `licenseNumber` | string | yes | Official guide licence |
| `certificationStatus` | string | no | Set by staff. One of `PENDING`, `CERTIFIED`, `REJECTED` |
| `certificationScore` | number | yes | 0 to 5, set by staff |
| `available` | boolean | no | The guide's own switch |
| `listed` | boolean | no | Whether visitors see the guide now: certified, available and account enabled |
| `dmcId` | string | yes | The DMC (local agency) they work with |
| `privateTour` | object | no | The private-tour offer; until it is set, `enabled` is `false` and `pricePerHour` is `null` |
| `privateTour.enabled` | boolean | no | Whether it is offered |
| `privateTour.pricePerHour` | integer | yes | Price of one hour, in centimes, for the whole group; `null` until it is set |
| `privateTour.currency` | string | no | Always `MAD` |
| `privateTour.minHours` | integer | yes | Shortest tour, in hours |
| `privateTour.maxHours` | integer | yes | Longest tour, in hours |
| `privateTour.minNoticeHours` | integer | yes | How long before the start a booking must be made, in hours |
| `ratingAverage` | number | no | Average of the visible reviews, one decimal; `0` when there is none |
| `ratingCount` | integer | no | Number of visible reviews |
| `visitPoint` | object | yes | Where travellers may come, set by the partner only; `null` when there is none |
| `visitPoint.latitude`, `visitPoint.longitude` | number | no | The point, in degrees |
| `visitPoint.directions` | string | yes | How to find the door |
| `visitPoint.hours` | string | yes | When someone is there |
| `visitPoint.shownAt` | string (UTC time) | yes | Since when it is shown to everyone; `null`: only the partner and the admins see it |
| `createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "id": "6b2e449530a1b2a0d4b9fe70",
  "account": {
    "userId": "6b2e449530a1b2a0d4b9fe6f",
    "email": "yasmine.berrada@example.com",
    "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
    "firstName": "Yasmine",
    "lastName": "Berrada",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:25:25.312Z"
  },
  "bio": null,
  "city": "Rabat",
  "languages": ["fr", "en"],
  "specialties": [],
  "yearsOfExperience": null,
  "licenseNumber": "GT-RAB-0101",
  "certificationStatus": "CERTIFIED",
  "certificationScore": 4.5,
  "available": true,
  "listed": true,
  "dmcId": null,
  "privateTour": {
    "enabled": false,
    "pricePerHour": null,
    "currency": "MAD",
    "minHours": 2,
    "maxHours": 8,
    "minNoticeHours": 24
  },
  "ratingAverage": 0,
  "ratingCount": 0,
  "visitPoint": null,
  "createdAt": "2026-12-25T10:25:25.412Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/guides`](#get-apiadminguides) | The guides, newest account first. |
| [`GET /api/admin/guides/{id}`](#get-apiadminguidesid) | One guide, closed ones included (without what identified the person). |
| [`POST /api/admin/guides`](#post-apiadminguides) | Creates a guide: the account and its profile. |
| [`PUT /api/admin/guides/{id}`](#put-apiadminguidesid) | Changes the guide's identity, profile, certification and DMC. |
| [`POST /api/admin/guides/{id}/suspend`](#post-apiadminguidesidsuspend) | Suspends a guide. |
| [`POST /api/admin/guides/{id}/reactivate`](#post-apiadminguidesidreactivate) | Lifts the suspension. |
| [`DELETE /api/admin/guides/{id}`](#delete-apiadminguidesid) | Closes the account and removes what identifies the person. |

### `GET /api/admin/guides`

The guides, newest account first.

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
GET /api/admin/guides?q=Berrada&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a guide](#a-guide) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449530a1b2a0d4b9fe70",
      "account": {
        "userId": "6b2e449530a1b2a0d4b9fe6f",
        "email": "yasmine.berrada@example.com",
        "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
        "firstName": "Yasmine",
        "lastName": "Berrada",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:25.312Z"
      },
      "bio": null,
      "city": "Rabat",
      "languages": ["fr", "en"],
      "specialties": [],
      "yearsOfExperience": null,
      "licenseNumber": "GT-RAB-0101",
      "certificationStatus": "CERTIFIED",
      "certificationScore": 4.5,
      "available": true,
      "listed": true,
      "dmcId": null,
      "privateTour": {
        "enabled": false,
        "pricePerHour": null,
        "currency": "MAD",
        "minHours": 2,
        "maxHours": 8,
        "minNoticeHours": 24
      },
      "ratingAverage": 0,
      "ratingCount": 0,
  "visitPoint": null,
      "createdAt": "2026-12-25T10:25:25.412Z"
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

### `GET /api/admin/guides/{id}`

One guide, closed ones included (without what identified the person).

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
GET /api/admin/guides/6b2e449530a1b2a0d4b9fe70 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe70",
    "certificationStatus": "CERTIFIED",
    "certificationScore": 4.5,
    "available": true,
    "listed": true,
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe6f",
      "email": "yasmine.berrada@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
      "firstName": "Yasmine",
      "lastName": "Berrada",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.312Z"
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
| 404 | `NOT_FOUND` | No guide with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/guides`

Creates a guide: the account and its profile.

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
| `profile` | object | yes | — | — | The guide's profile |
| `profile.bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `profile.city` | string | no | ≤ 80 characters | none | City |
| `profile.languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages spoken |
| `profile.specialties` | string array | no | ≤ 10 entries; each 1 to 60 characters | none | Specialties |
| `profile.yearsOfExperience` | integer | no | 0 to 80 | none | Years of experience |
| `profile.licenseNumber` | string | no | ≤ 60 characters | none | Official guide licence |
| `profile.available` | boolean | no | — | `false` | The guide's own switch: `true` puts them on the marketplace; only while certified |
| `certificationStatus` | string | no | `PENDING`, `CERTIFIED`, `REJECTED` | `PENDING` | The certification; another value than `PENDING` also needs `GUIDES_CERTIFY` |
| `certificationScore` | number | no | 0 to 5 | none | Score; also needs `GUIDES_CERTIFY` |
| `dmcId` | string | no | an existing DMC | none | The DMC they work with |

**Example request**

```http
POST /api/admin/guides HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "email": "yasmine.berrada@example.com",
    "password": "a first password",
    "firstName": "Yasmine",
    "lastName": "Berrada",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "city": "Rabat", "languages": ["fr", "en"], "licenseNumber": "GT-RAB-0101", "available": false },
  "certificationStatus": "PENDING",
  "certificationScore": null,
  "dmcId": null
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe70",
    "certificationStatus": "PENDING",
    "certificationScore": null,
    "available": false,
    "listed": false,
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe6f",
      "email": "yasmine.berrada@example.com",
      "emailVerifiedAt": null,
      "firstName": "Yasmine",
      "lastName": "Berrada",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.312Z"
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
| 403 | `AUTH_FORBIDDEN` | `ACCOUNTS_EDIT` is missing, or the certification is set without `GUIDES_CERTIFY`: `details.permission` | Hide the certification fields without `GUIDES_CERTIFY` |
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email |
| 409 | `GUIDE_NOT_CERTIFIED` | `profile.available` is `true` without `CERTIFIED` | Turn it off, or certify |

**Paging and sorting:** not a list.

### `PUT /api/admin/guides/{id}`

Changes the guide's identity, profile, certification and DMC. It replaces the whole of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The guide and their experiences enter or leave the marketplace. The email and the password cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person's identity (not the email or password) |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | yes | — | — | The guide's profile, whole |
| `profile.bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `profile.city` | string | no | ≤ 80 characters | none | City |
| `profile.languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages spoken |
| `profile.specialties` | string array | no | ≤ 10 entries; each 1 to 60 characters | none | Specialties |
| `profile.yearsOfExperience` | integer | no | 0 to 80 | none | Years of experience |
| `profile.licenseNumber` | string | no | ≤ 60 characters | none | Official guide licence |
| `profile.available` | boolean | no | — | `false` | The guide's own switch: `true` puts them on the marketplace; only while certified |
| `certificationStatus` | string | yes | `PENDING`, `CERTIFIED`, `REJECTED` | — | The certification; changing it also needs `GUIDES_CERTIFY` |
| `certificationScore` | number | no | 0 to 5 | none | Score; changing it also needs `GUIDES_CERTIFY` |
| `dmcId` | string | no | an existing DMC | none | The DMC they work with; left out or `null` removes the link |

**Example request**

```http
PUT /api/admin/guides/6b2e449530a1b2a0d4b9fe70 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "firstName": "Yasmine",
    "lastName": "Berrada",
    "phone": "+212 600 000 032",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "city": "Rabat", "languages": ["fr", "en"], "licenseNumber": "GT-RAB-0101", "available": true },
  "certificationStatus": "CERTIFIED",
  "certificationScore": 4.5,
  "dmcId": null
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe70",
    "certificationStatus": "CERTIFIED",
    "certificationScore": 4.5,
    "available": true,
    "listed": true,
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe6f",
      "email": "yasmine.berrada@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
      "firstName": "Yasmine",
      "lastName": "Berrada",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.312Z"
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
| 403 | `AUTH_FORBIDDEN` | `ACCOUNTS_EDIT` is missing, or the certification changes without `GUIDES_CERTIFY`: `details.permission` | Hide the certification fields without `GUIDES_CERTIFY` |
| 404 | `NOT_FOUND` | No guide with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |
| 409 | `GUIDE_NOT_CERTIFIED` | `profile.available` is `true` without `CERTIFIED` | Turn it off, or certify |

Example, `409 ACCOUNT_CLOSED`:

```json
{
  "success": false,
  "requestId": "146a647a-93f7-4dbd-a2cd-64a85aff8249",
  "error": { "code": "ACCOUNT_CLOSED", "message": "This account is closed", "statusCode": 409 }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/guides/{id}/suspend`

Suspends a guide.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end at once, and they cannot sign in; their page and experiences leave the marketplace |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why, for the staff only |

**Example request**

```http
POST /api/admin/guides/6b2e449530a1b2a0d4b9fe70/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Vérification en cours." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe70",
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe6f",
      "email": "yasmine.berrada@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
      "firstName": "Yasmine",
      "lastName": "Berrada",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "SUSPENDED",
      "suspendedAt": "2026-12-25T10:25:25.582Z",
      "suspendedReason": "Vérification en cours.",
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.312Z"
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
| 404 | `NOT_FOUND` | No guide with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `POST /api/admin/guides/{id}/reactivate`

Lifts the suspension.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | They can sign in again; they are back on the marketplace if certified and available |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide's **profile** id (`data.id`), not the account's `userId` |

**Body:** none.

**Example request**

```http
POST /api/admin/guides/6b2e449530a1b2a0d4b9fe70/reactivate HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a guide](#a-guide) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449530a1b2a0d4b9fe70",
    "account": {
      "userId": "6b2e449530a1b2a0d4b9fe6f",
      "email": "yasmine.berrada@example.com",
      "emailVerifiedAt": "2026-12-25T10:32:25.312Z",
      "firstName": "Yasmine",
      "lastName": "Berrada",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:25.312Z"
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
| 404 | `NOT_FOUND` | No guide with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `DELETE /api/admin/guides/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_CLOSE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end; their name, phone, presentation, licence number and bank account are removed; the private tour is switched off; their experiences leave the marketplace; bookings stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The guide's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
DELETE /api/admin/guides/6b2e449530a1b2a0d4b9fe70 HTTP/1.1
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
| 404 | `NOT_FOUND` | No guide with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one guide, the create and edit forms, the certification.
- **States:** loading, empty, error (with a retry), success; suspended (show the reason), closed (no action left).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `AUTH_EMAIL_TAKEN`, `GUIDE_NOT_CERTIFIED`), and the texts of the
  screens. Suggested names: `GUIDE_ACCOUNT.ERROR.<CODE>` and `GUIDE_ACCOUNT.<KEY>`.
- **Rules to respect:** hide what the person's permissions do not allow ([staff-and-permissions.md](staff-and-permissions.md)); ask twice before closing: it cannot be undone.

## What changed for existing screens

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
