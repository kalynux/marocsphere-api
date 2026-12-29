# Sign-up

> For: the landing site (visitors who become clients, artisans or guides). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P4.3).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A visitor creates an account as a client, an artisan or a guide, and is signed in at once. An artisan
chooses their craft in a list and, if they belong to one, their cooperative. A guide is not on the marketplace yet:
staff certify them first.

**Screens that need it:** sign-up page, with a step for artisans and one for guides.

## The flow

1. The visitor chooses what they are: client, artisan or guide.
2. An artisan types the name of their cooperative → [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch) → they pick one, or keep what they typed, or say they work alone.
3. They send the form → [`POST /api/auth/register`](#post-apiauthregister) → they are signed in. A client stays on the site; an artisan or a guide goes to partner-dash ([basics.md](basics.md)).
   A mail with a link leaves: until it is used, some actions are refused ([email-verification.md](email-verification.md)).
4. The email is already used → a message under the email with a link to the sign-in.

## The new account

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
  "emailVerifiedAt": null,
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

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/cooperatives/search`](#get-apipubliccooperativessearch) | Finds cooperatives by name, the names starting with `q` first. |
| [`POST /api/auth/register`](#post-apiauthregister) | Creates the account and its profile, and signs the person in. |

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
| `q` | string | yes | — | at least 2 letters or digits | Compared without case, accents, spaces or punctuation: `amal` finds "Coopérative Al-Amal" |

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

### `POST /api/auth/register`

Creates the account and its profile, and signs the person in.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 10 sign-ups an hour per internet address, refused ones included ([basics.md](basics.md#limits)) |
| Side effects | Sets the `ms_session` cookie; a mail with a link to [confirm the address](email-verification.md); may create the cooperative named in `artisan.cooperativeName` |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |
| `password` | string | yes | not blank, 8 to 72 characters; at most 72 bytes (an accented letter counts 2) | — | The password |
| `firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `phone` | string | no | ≤ 30 characters | none | Phone number |
| `nationality` | string | no | ≤ 80 characters | none | Nationality |
| `preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |
| `role` | string | yes | `CLIENT`, `ARTISAN`, `GUIDE` | — | The kind of account |
| `artisan` | object | yes when `role` is `ARTISAN` | — | none | The craft business; ignored for the other roles |
| `artisan.craftCategory` | string | yes | a code of [the crafts](artisans-and-guides.md#the-crafts) | — | The craft |
| `artisan.city` | string | no | ≤ 80 characters | none | City |
| `artisan.cooperativeId` | string | no | — | none | The cooperative picked from the search |
| `artisan.cooperativeName` | string | no | ≤ 120 characters; not with `cooperativeId` | none | The cooperative typed by hand when the search did not find it: created, or joined when it exists |
| `artisan.exportEligible` | boolean | no | — | `false` | Whether they ship abroad |
| `guide` | object | no | — | none | The guide's activity; ignored for the other roles |
| `guide.city` | string | no | ≤ 80 characters | none | City |
| `guide.languages` | string array | no | ≤ 10 entries; tags like `fr`, `ar`, `en-GB` | none | Languages spoken |

The example is a client. For an artisan add, for example,
`"artisan": { "craftCategory": "WEAVING", "city": "Fès", "cooperativeName": "Coopérative Al Amal", "exportEligible": true }`;
for a guide, `"guide": { "city": "Fès", "languages": ["fr", "en", "ar"] }`.

**Example request**

```http
POST /api/auth/register HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "email": "amina.tazi@example.com",
  "password": "a long password",
  "firstName": "Amina",
  "lastName": "Tazi",
  "phone": "+33 6 00 00 00 03",
  "nationality": "FR",
  "preferredLanguage": "fr",
  "role": "CLIENT"
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.user` | object | no | The signed-in person ([the new account](#the-new-account)) |
| `data.expiresAt` | string (UTC time) | no | When the session ends: 24 hours after sign-in, it is not extended |

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "6b2e445f30a1b2a0d4b9fdd3",
      "email": "amina.tazi@example.com",
      "emailVerifiedAt": null,
      "role": "CLIENT",
      "firstName": "Amina",
      "lastName": "Tazi",
      "phone": "+33 6 00 00 00 03",
      "nationality": "FR",
      "preferredLanguage": "fr",
      "profileId": "6b2e445f30a1b2a0d4b9fdd4",
      "createdAt": "2026-12-25T10:24:31.666Z"
    },
    "expiresAt": "2026-12-26T10:24:31.769Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type, or the craft is not a code of [the crafts](artisans-and-guides.md#the-crafts) (an empty text included) | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one (`artisan` when an artisan sent none; `artisan.craftCategory` when it is left out or `null`; `artisan.cooperativeId` when it is unknown) | Show each message under its field |
| 400 | `AUTH_ROLE_NOT_ALLOWED` | `role` is a staff role or `DMC`: those accounts are not created by sign-up | A bug in the app: offer only the three roles |
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email, with a link to the sign-in |
| 429 | `RATE_LIMITED` | Too many sign-ups from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)); keep the form filled in |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "fd42fc09-7754-4f16-a0f2-fee8eaf83821",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "email": "Email is not valid" } }
  }
}
```

Example, `409 AUTH_EMAIL_TAKEN`:

```json
{
  "success": false,
  "requestId": "f5084450-9c39-4a4a-9e78-66dcfac101d4",
  "error": {
    "code": "AUTH_EMAIL_TAKEN",
    "message": "An account already exists with this email",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the choice of role, the common fields, the artisan's and the guide's extra fields.
- **States:** loading, empty, error (with a retry), success; searching cooperatives, no cooperative found (keep the typed name).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`AUTH_EMAIL_TAKEN`, `AUTH_ROLE_NOT_ALLOWED`), and the texts of the
  screens. Suggested names: `SIGN_UP.ERROR.<CODE>` and `SIGN_UP.<KEY>`.
  The 14 [crafts](artisans-and-guides.md#the-crafts) in fr, en and ar.
- **Rules to respect:** ask for the craft before sending (send no empty text for "nothing chosen"); send either `cooperativeId` or `cooperativeName`, never both; count the password in bytes too (72 at most); tell a new guide that staff must certify them before visitors see them.

## What changed for existing screens

**Since P4.3 (2026-12-29), `artisan.craftCategory` is a code.** To change: the list of the form sends the [codes](artisans-and-guides.md#the-crafts) instead of the
French words (`Tapis`, `Poterie`…), which are now refused, and shows the 14 crafts translated.
