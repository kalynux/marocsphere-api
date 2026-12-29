# The guide's profile and private tour

> For: partner-dash (guides). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A guide describes themselves and offers, if they wish, a private tour booked by the hour. Visitors see
a guide only when three things hold: MarocSphere **certified** them, they switched themselves
**available**, and their account is enabled. Their name, phone and language are in
[sign-in-and-account.md](sign-in-and-account.md).

**Screens that need it:** profile page, private tour page.

## The flow

1. The page opens → [`GET /api/guide/me`](#get-apiguideme) → the form, the certification and whether visitors see them (`listed`).
2. They save → [`PUT /api/guide/me`](#put-apiguideme) with the **whole** profile.
3. They offer private tours → [`PUT /api/guide/private-tour`](#put-apiguideprivate-tour), then set the hours in [availability.md](availability.md).

## Certification

| `certificationStatus` | Meaning | What the page says |
|---|---|---|
| `PENDING` | Staff have not checked them yet (every new guide) | "We are checking your licence" |
| `CERTIFIED` | They may switch themselves available | The switch works |
| `REJECTED` | Refused by staff | "Contact support" |

A certified guide who changes or removes their **licence number** goes back to `PENDING`, and leaves the
marketplace until staff check it: there is no error, the answer shows it. Warn them before saving.

## The profile

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The guide's profile id |
| `account` | object | no | The person behind the profile |
| `account.userId` | string | no | The account's id (not the profile's) |
| `account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `account.emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed; `null`: not yet, so some actions are refused ([email-verification.md](email-verification.md)) |
| `account.firstName` | string | yes | First name; `null` once the account is closed |
| `account.lastName` | string | yes | Last name; `null` once the account is closed |
| `account.phone` | string | yes | Phone number |
| `account.nationality` | string | yes | Nationality |
| `account.preferredLanguage` | string | yes | Language tag |
| `account.status` | string | no | `ENABLED`, `SUSPENDED` or `CLOSED` |
| `account.suspendedAt` | string (UTC time) | yes | When it was suspended; `null` when it is not |
| `account.suspendedReason` | string | yes | The reason staff gave |
| `account.emailUndeliverableAt` | string (UTC time) | yes | Since when no mail is sent to this address, because the mail server said it does not exist; `null` when mails are sent |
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
| `privateTour` | object | no | The private-tour offer; until it is set, `enabled` is `false` and `pricePerHour` is `null` ([the private tour](#the-private-tour)) |
| `ratingAverage` | number | no | Average of the visible reviews, one decimal; `0` when there is none |
| `ratingCount` | integer | no | Number of visible reviews |
| `visitPoint` | object | yes | Where travellers may come ([visit point](#where-travellers-may-come)); `null` when there is none |
| `visitPoint.latitude`, `visitPoint.longitude` | number | no | The point, in degrees |
| `visitPoint.directions` | string | yes | How to find the door |
| `visitPoint.hours` | string | yes | When someone is there |
| `visitPoint.shownAt` | string (UTC time) | yes | Since when it is shown to everyone; `null`: only the partner and the admins see it |
| `createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "id": "6b2e446030a1b2a0d4b9fdd9",
  "account": {
    "userId": "6b2e445f30a1b2a0d4b9fdd8",
    "email": "youssef.alaoui@example.com",
    "emailVerifiedAt": "2026-12-25T10:31:31.934Z",
    "firstName": "Youssef",
    "lastName": "Alaoui",
    "phone": "+212 600 000 022",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:24:31.934Z"
  },
  "bio": "Balades dans la médina de Fès.",
  "city": "Fès",
  "languages": ["fr", "en", "ar"],
  "specialties": ["Histoire", "Gastronomie"],
  "yearsOfExperience": 7,
  "licenseNumber": "GT-FES-0099",
  "certificationStatus": "PENDING",
  "certificationScore": null,
  "available": false,
  "listed": false,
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
  "createdAt": "2026-12-25T10:24:32.038Z"
}
```

## The private tour

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `enabled` | boolean | no | Whether it is offered |
| `pricePerHour` | integer | yes | Price of one hour, in centimes, for the whole group; `null` until it is set |
| `currency` | string | no | Always `MAD` |
| `minHours` | integer | yes | Shortest tour, in hours |
| `maxHours` | integer | yes | Longest tour, in hours |
| `minNoticeHours` | integer | yes | How long before the start a booking must be made, in hours |

```json
{
  "enabled": true,
  "pricePerHour": 25000,
  "currency": "MAD",
  "minHours": 2,
  "maxHours": 6,
  "minNoticeHours": 24
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/guide/me`](#get-apiguideme) | My profile. |
| [`PUT /api/guide/me`](#put-apiguideme) | Saves my whole profile: a field left out is cleared, and `available` left out turns off. |
| [`GET /api/guide/private-tour`](#get-apiguideprivate-tour) | My private-tour offer. |
| [`PUT /api/guide/private-tour`](#put-apiguideprivate-tour) | Saves my private-tour offer. |

### `GET /api/guide/me`

My profile.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/guide/me HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the profile](#the-profile) |

```json
{
  "success": true,
  "data": {
    "id": "5eed00040000000000000001",
    "account": {
      "userId": "5eed00010000000000000009",
      "email": "guide1@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:28.053Z",
      "firstName": "Hassan",
      "lastName": "Idrissi",
      "phone": null,
      "nationality": null,
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": "2026-12-25T10:24:30.603Z",
      "createdAt": "2026-12-25T10:24:28.053Z"
    },
    "bio": "Guide officiel, médina et cuisine marocaine.",
    "city": "Marrakech",
    "languages": ["fr", "en", "ar"],
    "specialties": ["Médina", "Gastronomie"],
    "yearsOfExperience": 12,
    "licenseNumber": "GT-MRK-0001",
    "certificationStatus": "CERTIFIED",
    "certificationScore": 4.5,
    "available": true,
    "listed": true,
    "dmcId": null,
    "privateTour": {
      "enabled": true,
      "pricePerHour": 25000,
      "currency": "MAD",
      "minHours": 2,
      "maxHours": 8,
      "minNoticeHours": 24
    },
    "ratingAverage": 0,
    "ratingCount": 0,
  "visitPoint": null,
    "createdAt": "2026-12-25T10:24:28.053Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** not a list.

### `PUT /api/guide/me`

Saves my whole profile: a field left out is cleared, and `available` left out turns off.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | My experiences enter or leave the marketplace with me |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `city` | string | no | ≤ 80 characters | none | City |
| `languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages spoken |
| `specialties` | string array | no | ≤ 10 entries; each 1 to 60 characters | none | Specialties |
| `yearsOfExperience` | integer | no | 0 to 80 | none | Years of experience |
| `licenseNumber` | string | no | ≤ 60 characters | none | Official guide licence |
| `available` | boolean | no | — | `false` | The guide's own switch: `true` puts them on the marketplace; only while certified |

**Example request**

```http
PUT /api/guide/me HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "bio": "Balades dans la médina de Fès.",
  "city": "Fès",
  "languages": ["fr", "en", "ar"],
  "specialties": ["Histoire", "Gastronomie"],
  "yearsOfExperience": 7,
  "licenseNumber": "GT-FES-0099",
  "available": false
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the profile](#the-profile) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fdd9",
    "account": {
      "userId": "6b2e445f30a1b2a0d4b9fdd8",
      "email": "youssef.alaoui@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:31.934Z",
      "firstName": "Youssef",
      "lastName": "Alaoui",
      "phone": "+212 600 000 022",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:24:31.934Z"
    },
    "bio": "Balades dans la médina de Fès.",
    "city": "Fès",
    "languages": ["fr", "en", "ar"],
    "specialties": ["Histoire", "Gastronomie"],
    "yearsOfExperience": 7,
    "licenseNumber": "GT-FES-0099",
    "certificationStatus": "PENDING",
    "certificationScore": null,
    "available": false,
    "listed": false,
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
    "createdAt": "2026-12-25T10:24:32.038Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |
| 409 | `GUIDE_NOT_CERTIFIED` | `available` is `true` but the guide is not certified | Turn the switch off, explain that staff certify first |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 GUIDE_NOT_CERTIFIED`:

```json
{
  "success": false,
  "requestId": "b9e48b68-d5ba-4be3-ac13-b49b5f26d7da",
  "error": {
    "code": "GUIDE_NOT_CERTIFIED",
    "message": "The guide must be certified by an admin before being available",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/guide/private-tour`

My private-tour offer. Until it is set, `enabled` is `false` and `pricePerHour` is `null`.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/guide/private-tour HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the private tour](#the-private-tour) |

```json
{
  "success": true,
  "data": {
    "enabled": true,
    "pricePerHour": 25000,
    "currency": "MAD",
    "minHours": 2,
    "maxHours": 8,
    "minNoticeHours": 24
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** not a list.

### `PUT /api/guide/private-tour`

Saves my private-tour offer.

| | |
|---|---|
| Who may call it | A signed-in `GUIDE`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see it while `enabled`; bookings already made keep their price |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `enabled` | boolean | yes | — | — | Whether it is offered |
| `pricePerHour` | integer | yes when `enabled` | 100 to 10 000 000 | none | Price of one hour, in centimes, for the whole group |
| `minHours` | integer | yes | 1 to 12 | — | Shortest tour, in hours |
| `maxHours` | integer | yes | 1 to 12; not below `minHours` | — | Longest tour, in hours |
| `minNoticeHours` | integer | yes | 0 to 168 | — | How long before the start a booking must be made, in hours |

**Example request**

```http
PUT /api/guide/private-tour HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "enabled": true,
  "pricePerHour": 25000,
  "minHours": 2,
  "maxHours": 6,
  "minNoticeHours": 24
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the private tour](#the-private-tour) |

```json
{
  "success": true,
  "data": {
    "enabled": true,
    "pricePerHour": 25000,
    "currency": "MAD",
    "minHours": 2,
    "maxHours": 6,
    "minNoticeHours": 24
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong: `pricePerHour` missing while `enabled`, `maxHours` below `minHours` | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 403 | `EMAIL_NOT_VERIFIED` | The person has not confirmed their email address yet, and the call switches the tour on: nothing was saved. With `enabled: false` the price and the hours are saved, and a tour that is on already can be changed | "Confirm your address first", with "Send again" ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## Where travellers may come

`PUT /api/guide/visit-point` saves the place where the guide meets travellers (D-101). It has its own routes: `PUT /api/guide/me` never changes it.
Called by a signed-in `GUIDE`, for their own point, with the session cookie.

| Field | Type | Required | Limits | Meaning |
|---|---|---|---|---|
| `latitude`, `longitude` | number | yes | in Morocco | The point, in degrees |
| `directions` | string | no | ≤ 200 characters | How to find the door |
| `hours` | string | no | ≤ 120 characters | When someone is there |
| `shown` | boolean | yes | — | `true`: everyone sees the point, on the site's map and in the trips of the assistant |

```http
PUT /api/guide/visit-point HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "latitude": 34.0617, "longitude": -4.984, "directions": "Porte bleue, à côté du four", "hours": "Lundi au samedi, 9h-18h", "shown": true }
```

**Success: `200 OK`**, the saved point:

```json
{
  "success": true,
  "data": {
    "latitude": 34.0617,
    "longitude": -4.984,
    "directions": "Porte bleue, à côté du four",
    "hours": "Lundi au samedi, 9h-18h",
    "shownAt": "2026-12-28T22:10:00Z"
  }
}
```

`DELETE /api/guide/visit-point` removes it: `200 OK`, `data: null`.

Errors: `400 VALIDATION_ERROR` (a field, or a point outside Morocco), `409 CONFLICT` (the profile changed meanwhile),
and the shared ones of [basics.md](basics.md).

**What the screen must say:** the point is public once shown, so never a home; `shown` starts off and only the partner
switches it on. Switched off or removed, the point leaves the site at once, old conversations with the assistant
included; the assistant forgets it within five minutes.

## What the frontend must build

- **Screens:** the profile form with the "available" switch, the private tour form.
- **States:** loading, empty, error (with a retry), success; waiting for certification, refused, certified but not available, on the marketplace.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`GUIDE_NOT_CERTIFIED`), and the texts of the
  screens, including one text per certification status. Suggested names: `GUIDE.ERROR.<CODE>` and `GUIDE.<KEY>`.
- **Rules to respect:** disable the switch while not certified; an offered tour cannot be booked before it has opening hours.

## What changed for existing screens

Since D-101 (2026-12-28), the profile has one more field, `visitPoint`, with its own routes. Nothing breaks.

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
