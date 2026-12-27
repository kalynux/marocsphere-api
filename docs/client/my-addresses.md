# My profile and delivery addresses

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client keeps up to 10 delivery addresses; an order is shipped to one of them. There is always exactly
one default while the list is not empty. Their name, phone and language are in
[sign-in-and-account.md](sign-in-and-account.md).

**Screens that need it:** address book in the client area, address choice at checkout.

## The flow

1. The page opens → [`GET /api/client/addresses`](#get-apiclientaddresses) → the addresses, the default one marked.
2. The client adds one → [`POST /api/client/addresses`](#post-apiclientaddresses) → it appears; the first one is the default.
3. They change one → [`PUT /api/client/addresses/{addressId}`](#put-apiclientaddressesaddressid), or delete one → [`DELETE /api/client/addresses/{addressId}`](#delete-apiclientaddressesaddressid) → reload the list: the default may have moved.

## The default address

- The first address is the default, whatever `isDefault` says.
- Saving one with `isDefault: true` takes the default from the others.
- Saving the default with `isDefault: false` hands it to another address; left out, nothing changes.
- Deleting the default makes the first one left the default.

## An address

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The address's id |
| `fullName` | string | no | Who receives the parcel |
| `phone` | string | no | Their phone number |
| `line1` | string | no | Street and number |
| `line2` | string | yes | Second line |
| `city` | string | no | City |
| `postalCode` | string | yes | Postal code |
| `countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `isDefault` | boolean | no | Whether it is the default |

```json
{
  "id": "6b2e446030a1b2a0d4b9fdda",
  "fullName": "Amina Tazi",
  "phone": "+33 6 00 00 00 04",
  "line1": "4 avenue des Roses",
  "line2": "Bâtiment B",
  "city": "Lyon",
  "postalCode": "69003",
  "countryCode": "FR",
  "isDefault": true
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/client/me`](#get-apiclientme) | My client profile, with my addresses. |
| [`GET /api/client/addresses`](#get-apiclientaddresses) | My addresses. |
| [`POST /api/client/addresses`](#post-apiclientaddresses) | Adds an address. |
| [`PUT /api/client/addresses/{addressId}`](#put-apiclientaddressesaddressid) | Replaces an address: a field left out is cleared. |
| [`DELETE /api/client/addresses/{addressId}`](#delete-apiclientaddressesaddressid) | Deletes an address. |

### `GET /api/client/me`

My client profile, with my addresses.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/client/me HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.id` | string | no | The client's profile id |
| `data.account` | object | no | The person behind the profile |
| `data.account.userId` | string | no | The account's id (not the profile's) |
| `data.account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `data.account.emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed; `null`: not yet, so some actions are refused ([email-verification.md](email-verification.md)) |
| `data.account.firstName` | string | yes | First name; `null` once the account is closed |
| `data.account.lastName` | string | yes | Last name; `null` once the account is closed |
| `data.account.phone` | string | yes | Phone number |
| `data.account.nationality` | string | yes | Nationality |
| `data.account.preferredLanguage` | string | yes | Language tag |
| `data.account.status` | string | no | `ENABLED`, `SUSPENDED` or `CLOSED` |
| `data.account.suspendedAt` | string (UTC time) | yes | When it was suspended; `null` when it is not |
| `data.account.suspendedReason` | string | yes | The reason staff gave |
| `data.account.emailUndeliverableAt` | string (UTC time) | yes | Since when no mail is sent to this address, because the mail server said it does not exist; `null` when mails are sent |
| `data.account.emailUndeliverableReason` | string | yes | `ADDRESS_REFUSED` when the line above has a time, otherwise `null` |
| `data.account.lastLoginAt` | string (UTC time) | yes | Last sign-in |
| `data.account.createdAt` | string (UTC time) | no | When the account was created |
| `data.addresses` | array of objects | no | Delivery addresses ([an address](#an-address)) |
| `data.createdAt` | string (UTC time) | no | When the profile was created |

```json
{
  "success": true,
  "data": {
    "id": "5eed00020000000000000001",
    "account": {
      "userId": "5eed00010000000000000004",
      "email": "client1@example.com",
      "emailVerifiedAt": "2026-12-25T10:31:28.053Z",
      "firstName": "Sophie",
      "lastName": "Martin",
      "phone": null,
      "nationality": "FR",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": "2026-12-25T10:24:29.931Z",
      "createdAt": "2026-12-25T10:24:28.053Z"
    },
    "addresses": [
      {
        "id": "5eed0002000000000000a001",
        "fullName": "Sophie Martin",
        "phone": "+33 6 00 00 00 01",
        "line1": "12 rue des Lilas",
        "line2": null,
        "city": "Paris",
        "postalCode": "75011",
        "countryCode": "FR",
        "isDefault": true
      }
    ],
    "createdAt": "2026-12-25T10:24:28.053Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no client profile | A not-found state, with a way back |

**Paging and sorting:** not a list.

### `GET /api/client/addresses`

My addresses.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/client/addresses HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an address](#an-address) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446030a1b2a0d4b9fdda",
      "fullName": "Amina Tazi",
      "phone": "+33 6 00 00 00 04",
      "line1": "6 avenue des Roses",
      "line2": "Bâtiment B",
      "city": "Lyon",
      "postalCode": "69003",
      "countryCode": "FR",
      "isDefault": true
    },
    {
      "id": "6b2e446030a1b2a0d4b9fddb",
      "fullName": "Amina Tazi",
      "phone": "+33 6 00 00 00 04",
      "line1": "9 rue Test",
      "line2": "Bâtiment B",
      "city": "Casablanca",
      "postalCode": "20000",
      "countryCode": "MA",
      "isDefault": false
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** a short list, not paged.

### `POST /api/client/addresses`

Adds an address.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May move the default |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `line2` | string | no | ≤ 200 characters | none | Second line |
| `city` | string | yes | not blank, ≤ 100 characters | — | City |
| `postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `isDefault` | boolean | no | — | none | Make it the default address |

**Example request**

```http
POST /api/client/addresses HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "fullName": "Amina Tazi",
  "phone": "+33 6 00 00 00 04",
  "line1": "4 avenue des Roses",
  "line2": "Bâtiment B",
  "city": "Lyon",
  "postalCode": "69003",
  "countryCode": "FR",
  "isDefault": true
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an address](#an-address) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fdda",
    "fullName": "Amina Tazi",
    "phone": "+33 6 00 00 00 04",
    "line1": "4 avenue des Roses",
    "line2": "Bâtiment B",
    "city": "Lyon",
    "postalCode": "69003",
    "countryCode": "FR",
    "isDefault": true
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
| 409 | `CLIENT_ADDRESS_LIMIT_REACHED` | Already 10 addresses | Say so; hide the "add" button at 10 |

**Paging and sorting:** not a list.

### `PUT /api/client/addresses/{addressId}`

Replaces an address: a field left out is cleared.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May move the default. Orders already placed keep the address they had |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `addressId` | string (24 hex characters) | The address |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `line2` | string | no | ≤ 200 characters | none | Second line |
| `city` | string | yes | not blank, ≤ 100 characters | — | City |
| `postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `isDefault` | boolean | no | — | none | Make it the default address |

**Example request**

```http
PUT /api/client/addresses/6b2e446030a1b2a0d4b9fdda HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "fullName": "Amina Tazi",
  "phone": "+33 6 00 00 00 04",
  "line1": "6 avenue des Roses",
  "line2": "Bâtiment B",
  "city": "Lyon",
  "postalCode": "69003",
  "countryCode": "FR",
  "isDefault": true
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an address](#an-address) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fdda",
    "fullName": "Amina Tazi",
    "phone": "+33 6 00 00 00 04",
    "line1": "6 avenue des Roses",
    "line2": "Bâtiment B",
    "city": "Lyon",
    "postalCode": "69003",
    "countryCode": "FR",
    "isDefault": true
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
| 404 | `NOT_FOUND` | No such address of mine | Reload the list |

**Paging and sorting:** not a list.

### `DELETE /api/client/addresses/{addressId}`

Deletes an address.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | May move the default |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `addressId` | string (24 hex characters) | The address |

**Example request**

```http
DELETE /api/client/addresses/6b2e446030a1b2a0d4b9fddb HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Address deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Address deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such address of mine | Reload the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list and the address form (also reachable from checkout).
- **States:** loading, empty, error (with a retry), success; no address yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`CLIENT_ADDRESS_LIMIT_REACHED`), and the texts of the
  screens. Suggested names: `ADDRESS.ERROR.<CODE>` and `ADDRESS.<KEY>`.
- **Rules to respect:** choose the country from a list and send its 2-letter code; the phone is required because the carrier calls it.

## What changed for existing screens

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.
