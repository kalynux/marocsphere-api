# The artisan's profile

> For: partner-dash (artisans). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P4.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

An artisan chooses their craft, says which cooperative they belong to, whether they ship abroad, and
where the carrier collects their parcels. Visitors see everything except the pick-up address. Their
name, phone and language are in [sign-in-and-account.md](sign-in-and-account.md).

**Screens that need it:** profile page.

## The flow

1. The page opens → [`GET /api/artisan/me`](#get-apiartisanme) → the form is filled in.
2. They change cooperative → [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch) while they type → they pick one, or keep the name they typed (it is created, or joined when it exists), or none (independent).
3. They save → [`PUT /api/artisan/me`](#put-apiartisanme) with the **whole** profile → the page shows the answer.

## The profile

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The artisan's profile id |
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
| `visitPoint` | object | yes | Where travellers may come ([visit point](#where-travellers-may-come)); `null` when there is none |
| `visitPoint.latitude`, `visitPoint.longitude` | number | no | The point, in degrees |
| `visitPoint.directions` | string | yes | How to find the door |
| `visitPoint.hours` | string | yes | When someone is there |
| `visitPoint.shownAt` | string (UTC time) | yes | Since when it is shown to everyone; `null`: only the partner and the admins see it |
| `createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "id": "6b2e445f30a1b2a0d4b9fdd7",
  "account": {
    "userId": "6b2e445f30a1b2a0d4b9fdd5",
    "email": "nadia.berrada@example.com",
    "emailVerifiedAt": "2026-12-25T10:31:31.788Z",
    "firstName": "Nadia",
    "lastName": "Berrada",
    "phone": "+212 600 000 021",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:24:31.788Z"
  },
  "craftCategory": "WEAVING",
  "bio": "Tapis tissés à la main dans le Moyen Atlas.",
  "city": "Fès",
  "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
  "independent": false,
  "exportEligible": true,
  "pickupAddress": {
    "id": null,
    "fullName": "Atelier Nadia",
    "phone": "+212 600 000 021",
    "line1": "Derb 4, Talaa Kebira",
    "line2": null,
    "city": "Fès",
    "postalCode": "30110",
    "countryCode": "MA",
    "isDefault": null
  },
  "dmcId": null,
  "ratingAverage": 0,
  "ratingCount": 0,
  "visitPoint": null,
  "createdAt": "2026-12-25T10:24:31.901Z"
}
```

## The crafts

An artisan has one craft, a code of this list. It is not a product category: a craft is what the person does.
Show the code in the reader's language; these texts are suggestions.

| Code | English | French | Arabic |
|---|---|---|---|
| `CARPETS` | Carpets and rugs | Tapis | الزرابي |
| `WEAVING` | Weaving | Tissage | النسيج |
| `EMBROIDERY` | Embroidery | Broderie | التطريز |
| `POTTERY` | Pottery and ceramics | Poterie et céramique | الفخار والخزف |
| `ZELLIGE` | Zellige | Zellige | الزليج |
| `LEATHERWORK` | Leatherwork | Maroquinerie | الصناعة الجلدية |
| `JEWELRY` | Jewelry | Bijouterie | صياغة المجوهرات |
| `WOODWORK` | Woodwork | Menuiserie | النجارة |
| `METALWORK` | Metalwork | Dinanderie et ferronnerie | الصناعة المعدنية |
| `BASKETRY` | Basketry | Vannerie | صناعة السلال |
| `MUSICAL_INSTRUMENTS` | Musical instruments | Instruments de musique | الآلات الموسيقية |
| `COSMETICS` | Natural cosmetics | Cosmétiques naturels | مستحضرات التجميل الطبيعية |
| `FOOD` | Local food products | Produits du terroir | المنتجات المحلية |
| `OTHER` | Other craft | Autre métier | حرفة أخرى |

With `OTHER`, the artisan describes their work in `bio`: nothing more is asked.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/me`](#get-apiartisanme) | My profile. |
| [`PUT /api/artisan/me`](#put-apiartisanme) | Saves my whole profile: a field left out is cleared. |
| [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch) | Finds cooperatives by name, the names starting with `q` first. |

### `GET /api/artisan/me`

My profile.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/artisan/me HTTP/1.1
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
    "id": "5eed00030000000000000001",
    "account": {
      "userId": "5eed00010000000000000006",
      "email": "artisan1@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:28.053Z",
      "firstName": "Fatima",
      "lastName": "Zahra",
      "phone": null,
      "nationality": null,
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": "2026-12-25T10:24:30.208Z",
      "createdAt": "2026-12-25T10:24:28.053Z"
    },
    "craftCategory": "POTTERY",
    "bio": "Potière depuis vingt ans, émaux traditionnels de Safi.",
    "city": "Safi",
    "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
    "independent": false,
    "exportEligible": true,
    "pickupAddress": {
      "id": null,
      "fullName": "Fatima Zahra",
      "phone": "+212 600 000 006",
      "line1": "Quartier des Potiers, Colline de Safi",
      "line2": null,
      "city": "Safi",
      "postalCode": "46000",
      "countryCode": "MA",
      "isDefault": null
    },
    "dmcId": null,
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

### `PUT /api/artisan/me`

Saves my whole profile: a field left out is cleared.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May create the cooperative named in `cooperativeName` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `craftCategory` | string | yes | a code of [the crafts](#the-crafts) | — | The craft |
| `bio` | string | no | ≤ 2 000 characters | none | Presentation |
| `city` | string | no | ≤ 80 characters | none | City |
| `cooperativeId` | string | no | — | none | The cooperative picked from the search |
| `cooperativeName` | string | no | ≤ 120 characters; not with `cooperativeId` | none | A cooperative typed by hand: created, or joined when it exists. Neither field: independent |
| `exportEligible` | boolean | no | — | `false` | Whether they ship abroad |
| `pickupAddress` | object | no | `countryCode` must be `MA` | none | Where the carrier collects parcels. Needed to ship an order |
| `pickupAddress.fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `pickupAddress.phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `pickupAddress.line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `pickupAddress.line2` | string | no | ≤ 200 characters | none | Second line |
| `pickupAddress.city` | string | yes | not blank, ≤ 100 characters | — | City |
| `pickupAddress.postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `pickupAddress.countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `pickupAddress.isDefault` | boolean | no | — | none | Make it the default address |

**Example request**

```http
PUT /api/artisan/me HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "craftCategory": "WEAVING",
  "bio": "Tapis tissés à la main dans le Moyen Atlas.",
  "city": "Fès",
  "cooperativeId": "5eed00070000000000000001",
  "exportEligible": true,
  "pickupAddress": {
    "fullName": "Atelier Nadia",
    "phone": "+212 600 000 021",
    "line1": "Derb 4, Talaa Kebira",
    "city": "Fès",
    "postalCode": "30110",
    "countryCode": "MA"
  }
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
    "id": "6b2e445f30a1b2a0d4b9fdd7",
    "account": {
      "userId": "6b2e445f30a1b2a0d4b9fdd5",
      "email": "nadia.berrada@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:31.788Z",
      "firstName": "Nadia",
      "lastName": "Berrada",
      "phone": "+212 600 000 021",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:24:31.788Z"
    },
    "craftCategory": "WEAVING",
    "bio": "Tapis tissés à la main dans le Moyen Atlas.",
    "city": "Fès",
    "cooperative": { "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" },
    "independent": false,
    "exportEligible": true,
    "pickupAddress": {
      "id": null,
      "fullName": "Atelier Nadia",
      "phone": "+212 600 000 021",
      "line1": "Derb 4, Talaa Kebira",
      "line2": null,
      "city": "Fès",
      "postalCode": "30110",
      "countryCode": "MA",
      "isDefault": null
    },
    "dmcId": null,
    "ratingAverage": 0,
    "ratingCount": 0,
  "visitPoint": null,
    "createdAt": "2026-12-25T10:24:31.901Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type, or the craft is not a code of [the crafts](#the-crafts) (an empty text included) | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong: `details.fields` names each one (`craftCategory` left out or `null`, `pickupAddress.countryCode` outside Morocco, `cooperativeId` unknown, `cooperativeName` sent with an id or without a letter) | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `GET /api/public/cooperatives/search`

Finds cooperatives by name, the names starting with `q` first.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | yes | — | at least 2 letters or digits | Compared without case, accents, spaces or punctuation |

**Example request**

```http
GET /api/public/cooperatives/search?q=poterie HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].name` | string | no | Name |
| `data[].city` | string | yes | City |

```json
{
  "success": true,
  "data": [{ "id": "5eed00070000000000000001", "name": "Coopérative Poterie de Safi", "city": "Safi" }]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `q` is missing or has fewer than 2 letters or digits | Do not search before 2 letters |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "4b76048b-5109-4e42-b542-99514c9c3c43",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "q": "Type at least 2 letters" } }
  }
}
```

**Paging and sorting:** at most 20 entries, not paged.

## Where travellers may come

`PUT /api/artisan/visit-point` saves the workshop's place on the map (D-101). It has its own routes: `PUT /api/artisan/me` never changes it.
Called by a signed-in `ARTISAN`, for their own point, with the session cookie.

| Field | Type | Required | Limits | Meaning |
|---|---|---|---|---|
| `latitude`, `longitude` | number | yes | in Morocco | The point, in degrees |
| `directions` | string | no | ≤ 200 characters | How to find the door |
| `hours` | string | no | ≤ 120 characters | When someone is there |
| `shown` | boolean | yes | — | `true`: everyone sees the point, on the site's map and in the trips of the assistant |

```http
PUT /api/artisan/visit-point HTTP/1.1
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

`DELETE /api/artisan/visit-point` removes it: `200 OK`, `data: null`.

Errors: `400 VALIDATION_ERROR` (a field, or a point outside Morocco), `409 CONFLICT` (the profile changed meanwhile),
and the shared ones of [basics.md](basics.md).

**What the screen must say:** the point is public once shown, so never a home; `shown` starts off and only the partner
switches it on. Switched off or removed, the point leaves the site at once, old conversations with the assistant
included; the assistant forgets it within five minutes.

## What the frontend must build

- **Screens:** the profile form with the cooperative search and the pick-up address.
- **States:** loading, empty, error (with a retry), success; no pick-up address yet: orders cannot be shipped, so say it clearly.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `ARTISAN.ERROR.<CODE>` and `ARTISAN.<KEY>`.
  The 14 [crafts](#the-crafts) in fr, en and ar.
- **Rules to respect:** choose the craft in a list, not in a text field; send back `cooperativeId` when the cooperative did not change, or the artisan becomes independent; send `cooperativeId` or `cooperativeName`, never both.

## What changed for existing screens

Since D-101 (2026-12-28), the profile has one more field, `visitPoint`, with its own routes. Nothing breaks.

**Since P4.3 (2026-12-29), `craftCategory` is a code.** To change: a list of the 14 crafts, translated, in place of the text field
with its suggestions; the French words (`Tapis`, `Poterie`…) are now refused. The profiles that exist already have their code.

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
