# Artisan accounts

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P4.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff look after the artisans' accounts and profiles: their craft, cooperative, pick-up address and the
DMC (local agency) they work with. A suspended artisan and their products leave the marketplace until
reactivated.

**Screens that need it:** artisan list, one artisan, artisan form.

## The flow

1. The list → [`GET /api/admin/artisans`](#get-apiadminartisans), with a status filter and a search.
2. One opens → [`GET /api/admin/artisans/{id}`](#get-apiadminartisansid).
3. Staff create one → [`POST /api/admin/artisans`](#post-apiadminartisans), choose a first password and give it to the person, who changes it after signing in.
4. They edit → [`PUT /api/admin/artisans/{id}`](#put-apiadminartisansid) with everything the form shows.
5. A problem → [`POST /api/admin/artisans/{id}/suspend`](#post-apiadminartisansidsuspend), later [`POST /api/admin/artisans/{id}/reactivate`](#post-apiadminartisansidreactivate). A person who leaves for good → [`DELETE /api/admin/artisans/{id}`](#delete-apiadminartisansid).

## An artisan

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The artisan's profile id |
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
| `craftCategory` | string | no | The craft: a code of [the crafts](#the-crafts) |
| `bio` | string | yes | Presentation |
| `city` | string | yes | City |
| `cooperative` | object | yes | The cooperative; `null` when independent |
| `cooperative.id` | string | no | Its id |
| `cooperative.name` | string | no | Name |
| `cooperative.city` | string | yes | City |
| `independent` | boolean | no | `true` without a cooperative |
| `exportEligible` | boolean | no | Whether they ship abroad |
| `pickupAddress` | object | yes | Where the carrier collects parcels; `null` until it is set |
| `pickupAddress.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `pickupAddress.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `pickupAddress.phone` | string | yes | Their phone number |
| `pickupAddress.line1` | string | yes | Street and number |
| `pickupAddress.line2` | string | yes | Second line |
| `pickupAddress.city` | string | no | City |
| `pickupAddress.postalCode` | string | yes | Postal code |
| `pickupAddress.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `pickupAddress.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `dmcId` | string | yes | The DMC (local agency) they work with |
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
  "id": "6b2e44bc30a1b2a0d4b9fe99",
  "account": {
    "userId": "6b2e44bc30a1b2a0d4b9fe98",
    "email": "samira.fassi@example.com",
    "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
    "firstName": "Samira",
    "lastName": "Fassi",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:26:04.401Z"
  },
  "craftCategory": "JEWELRY",
  "bio": null,
  "city": "Tiznit",
  "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
  "independent": false,
  "exportEligible": true,
  "pickupAddress": null,
  "dmcId": "5eed00050000000000000001",
  "ratingAverage": 0,
  "ratingCount": 0,
  "visitPoint": null,
  "createdAt": "2026-12-25T10:26:04.506Z"
}
```

## The crafts

An artisan has one craft, a code of this list. It is not a product category: a craft is what the person does.
Show the code in the reader's language; these texts are suggestions.

| Code | English | French |
|---|---|---|
| `CARPETS` | Carpets and rugs | Tapis |
| `WEAVING` | Weaving | Tissage |
| `EMBROIDERY` | Embroidery | Broderie |
| `POTTERY` | Pottery and ceramics | Poterie et céramique |
| `ZELLIGE` | Zellige | Zellige |
| `LEATHERWORK` | Leatherwork | Maroquinerie |
| `JEWELRY` | Jewelry | Bijouterie |
| `WOODWORK` | Woodwork | Menuiserie |
| `METALWORK` | Metalwork | Dinanderie et ferronnerie |
| `BASKETRY` | Basketry | Vannerie |
| `MUSICAL_INSTRUMENTS` | Musical instruments | Instruments de musique |
| `COSMETICS` | Natural cosmetics | Cosmétiques naturels |
| `FOOD` | Local food products | Produits du terroir |
| `OTHER` | Other craft | Autre métier |

With `OTHER`, the artisan describes their work in `bio`: nothing more is asked.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/artisans`](#get-apiadminartisans) | The artisans, newest account first. |
| [`GET /api/admin/artisans/{id}`](#get-apiadminartisansid) | One artisan, closed ones included (without what identified the person). |
| [`POST /api/admin/artisans`](#post-apiadminartisans) | Creates a artisan: the account and its profile. |
| [`PUT /api/admin/artisans/{id}`](#put-apiadminartisansid) | Changes the artisan's identity, profile and DMC. |
| [`POST /api/admin/artisans/{id}/suspend`](#post-apiadminartisansidsuspend) | Suspends a artisan. |
| [`POST /api/admin/artisans/{id}/reactivate`](#post-apiadminartisansidreactivate) | Lifts the suspension. |
| [`DELETE /api/admin/artisans/{id}`](#delete-apiadminartisansid) | Closes the account and removes what identifies the person. |

### `GET /api/admin/artisans`

The artisans, newest account first.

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
GET /api/admin/artisans?q=Fassi&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an artisan](#an-artisan) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e44bc30a1b2a0d4b9fe99",
      "account": {
        "userId": "6b2e44bc30a1b2a0d4b9fe98",
        "email": "samira.fassi@example.com",
        "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
        "firstName": "Samira",
        "lastName": "Fassi",
        "phone": "+212 600 000 031",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:26:04.401Z"
      },
      "craftCategory": "JEWELRY",
      "bio": null,
      "city": "Tiznit",
      "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
      "independent": false,
      "exportEligible": true,
      "pickupAddress": null,
      "dmcId": "5eed00050000000000000001",
      "ratingAverage": 0,
      "ratingCount": 0,
  "visitPoint": null,
      "createdAt": "2026-12-25T10:26:04.506Z"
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

### `GET /api/admin/artisans/{id}`

One artisan, closed ones included (without what identified the person).

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
GET /api/admin/artisans/6b2e44bc30a1b2a0d4b9fe99 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e44bc30a1b2a0d4b9fe99",
    "craftCategory": "JEWELRY",
    "dmcId": "5eed00050000000000000001",
    "account": {
      "userId": "6b2e44bc30a1b2a0d4b9fe98",
      "email": "samira.fassi@example.com",
      "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
      "firstName": "Samira",
      "lastName": "Fassi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:26:04.401Z"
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
| 404 | `NOT_FOUND` | No artisan with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/artisans`

Creates a artisan: the account and its profile.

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
| `profile` | object | yes | — | — | The craft business |
| `profile.craftCategory` | string | yes | a code of [the crafts](#the-crafts) | — | The craft |
| `profile.bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `profile.city` | string | no | ≤ 80 characters | none | City |
| `profile.cooperativeId` | string | no | — | none | The cooperative picked from the search |
| `profile.cooperativeName` | string | no | ≤ 120 characters; not with `cooperativeId` | none | A cooperative typed by hand: created, or joined when it exists. Neither field: independent |
| `profile.exportEligible` | boolean | no | — | `false` | Whether they ship abroad |
| `profile.pickupAddress` | object | no | `countryCode` must be `MA` | none | Where the carrier collects parcels. Needed to ship an order |
| `profile.pickupAddress.fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `profile.pickupAddress.phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `profile.pickupAddress.line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `profile.pickupAddress.line2` | string | no | ≤ 200 characters | none | Second line |
| `profile.pickupAddress.city` | string | yes | not blank, ≤ 100 characters | — | City |
| `profile.pickupAddress.postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `profile.pickupAddress.countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `profile.pickupAddress.isDefault` | boolean | no | — | none | Make it the default address |
| `dmcId` | string | no | an existing DMC | none | The DMC they work with |

**Example request**

```http
POST /api/admin/artisans HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "email": "samira.fassi@example.com",
    "password": "a first password",
    "firstName": "Samira",
    "lastName": "Fassi",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": { "craftCategory": "JEWELRY", "city": "Tiznit", "exportEligible": true },
  "dmcId": null
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e44bc30a1b2a0d4b9fe99",
    "craftCategory": "JEWELRY",
    "dmcId": null,
    "account": {
      "userId": "6b2e44bc30a1b2a0d4b9fe98",
      "email": "samira.fassi@example.com",
      "emailVerifiedAt": null,
      "firstName": "Samira",
      "lastName": "Fassi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:26:04.401Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type, or the craft is not a code of [the crafts](#the-crafts) (an empty text included) | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email |

**Paging and sorting:** not a list.

### `PUT /api/admin/artisans/{id}`

Changes the artisan's identity, profile and DMC. It replaces the whole of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_EDIT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May create the cooperative named in `profile.cooperativeName`. The email and the password cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `account` | object | yes | — | — | The person's identity (not the email or password) |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `profile` | object | yes | — | — | The craft business, whole |
| `profile.craftCategory` | string | yes | a code of [the crafts](#the-crafts) | — | The craft |
| `profile.bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `profile.city` | string | no | ≤ 80 characters | none | City |
| `profile.cooperativeId` | string | no | — | none | The cooperative picked from the search |
| `profile.cooperativeName` | string | no | ≤ 120 characters; not with `cooperativeId` | none | A cooperative typed by hand: created, or joined when it exists. Neither field: independent |
| `profile.exportEligible` | boolean | no | — | `false` | Whether they ship abroad |
| `profile.pickupAddress` | object | no | `countryCode` must be `MA` | none | Where the carrier collects parcels. Needed to ship an order |
| `profile.pickupAddress.fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `profile.pickupAddress.phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `profile.pickupAddress.line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `profile.pickupAddress.line2` | string | no | ≤ 200 characters | none | Second line |
| `profile.pickupAddress.city` | string | yes | not blank, ≤ 100 characters | — | City |
| `profile.pickupAddress.postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `profile.pickupAddress.countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `profile.pickupAddress.isDefault` | boolean | no | — | none | Make it the default address |
| `dmcId` | string | no | an existing DMC | none | The DMC they work with; left out or `null` removes the link |

**Example request**

```http
PUT /api/admin/artisans/6b2e44bc30a1b2a0d4b9fe99 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "account": {
    "firstName": "Samira",
    "lastName": "Fassi",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  },
  "profile": {
    "craftCategory": "JEWELRY",
    "city": "Tiznit",
    "exportEligible": true,
    "cooperativeId": "5eed00070000000000000001"
  },
  "dmcId": "5eed00050000000000000001"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e44bc30a1b2a0d4b9fe99",
    "craftCategory": "JEWELRY",
    "dmcId": "5eed00050000000000000001",
    "account": {
      "userId": "6b2e44bc30a1b2a0d4b9fe98",
      "email": "samira.fassi@example.com",
      "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
      "firstName": "Samira",
      "lastName": "Fassi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:26:04.401Z"
    },
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type, or the craft is not a code of [the crafts](#the-crafts) (an empty text included) | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No artisan with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 ACCOUNT_CLOSED`:

```json
{
  "success": false,
  "requestId": "897f4a4e-6143-4772-8c31-87da38d6e02c",
  "error": { "code": "ACCOUNT_CLOSED", "message": "This account is closed", "statusCode": 409 }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/artisans/{id}/suspend`

Suspends a artisan.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end at once, and they cannot sign in; their page and products leave the marketplace |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan's **profile** id (`data.id`), not the account's `userId` |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why, for the staff only |

**Example request**

```http
POST /api/admin/artisans/6b2e44bc30a1b2a0d4b9fe99/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Vérification en cours." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e44bc30a1b2a0d4b9fe99",
    "account": {
      "userId": "6b2e44bc30a1b2a0d4b9fe98",
      "email": "samira.fassi@example.com",
      "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
      "firstName": "Samira",
      "lastName": "Fassi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "SUSPENDED",
      "suspendedAt": "2026-12-25T10:26:04.700Z",
      "suspendedReason": "Vérification en cours.",
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:26:04.401Z"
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
| 404 | `NOT_FOUND` | No artisan with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `POST /api/admin/artisans/{id}/reactivate`

Lifts the suspension.

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | They can sign in again; their page and published products are back |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan's **profile** id (`data.id`), not the account's `userId` |

**Body:** none.

**Example request**

```http
POST /api/admin/artisans/6b2e44bc30a1b2a0d4b9fe99/reactivate HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an artisan](#an-artisan) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e44bc30a1b2a0d4b9fe99",
    "account": {
      "userId": "6b2e44bc30a1b2a0d4b9fe98",
      "email": "samira.fassi@example.com",
      "emailVerifiedAt": "2026-12-25T10:33:04.401Z",
      "firstName": "Samira",
      "lastName": "Fassi",
      "phone": "+212 600 000 031",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:26:04.401Z"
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
| 404 | `NOT_FOUND` | No artisan with this id | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The account is closed: nothing can be changed any more | Reload it; hide the actions |

**Paging and sorting:** not a list.

### `DELETE /api/admin/artisans/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff with the permission `ACCOUNTS_CLOSE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end; their name, phone, presentation, pick-up address and bank account are removed; their products leave the marketplace; bookings and orders stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan's **profile** id (`data.id`), not the account's `userId` |

**Example request**

```http
DELETE /api/admin/artisans/6b2e44bc30a1b2a0d4b9fe99 HTTP/1.1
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
| 404 | `NOT_FOUND` | No artisan with this id | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, one artisan, the create and edit forms (cooperative and DMC chosen from lists).
- **States:** loading, empty, error (with a retry), success; suspended (show the reason), closed (no action left).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `AUTH_EMAIL_TAKEN`), and the texts of the
  screens. Suggested names: `ARTISAN_ACCOUNT.ERROR.<CODE>` and `ARTISAN_ACCOUNT.<KEY>`.
  The 14 [crafts](#the-crafts) in fr and en.
- **Rules to respect:** choose the craft in a list, not in a text field; hide what the person's permissions do not allow ([staff-and-permissions.md](staff-and-permissions.md)); ask twice before closing: it cannot be undone.

## What changed for existing screens

**Since P4.3 (2026-12-29), `craftCategory` is a code.** To change: a list of the 14 crafts, translated, in place of the text field of
the account page; the translation in the accounts list. The French words (`Tapis`, `Poterie`…) are now refused.
The profiles that exist already have their code.

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
