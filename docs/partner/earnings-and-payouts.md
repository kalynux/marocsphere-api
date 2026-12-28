# Earnings, payouts and bank account

> For: partner-dash (artisans and guides). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.6).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients pay MarocSphere; MarocSphere pays the artisan or guide by bank transfer, less its commission. A
session or a delivered order makes an **earning**, held 7 days, then paid with the next transfer:
payouts are prepared on the 1st and the 15th. The same addresses exist for guides, with `/api/guide`
instead of `/api/artisan`.

**Screens that need it:** earnings page, payouts page, bank account page.

## The flow

1. The page opens → [`GET /api/artisan/earnings/summary`](#get-apiartisanearningssummary-and-get-apiguideearningssummary) → waiting, available, being transferred, paid.
2. The detail → [`GET /api/artisan/earnings`](#get-apiartisanearnings-and-get-apiguideearnings); the transfers → [`GET /api/artisan/payouts`](#get-apiartisanpayouts-and-get-apiguidepayouts), [`GET /api/artisan/payouts/{id}`](#get-apiartisanpayoutsid-and-get-apiguidepayoutsid).
3. The bank account → [`GET /api/artisan/payout-account`](#get-apiartisanpayout-account-and-get-apiguidepayout-account); `null` → "Add your bank account to be paid".
4. They save it with their password → [`PUT /api/artisan/payout-account`](#put-apiartisanpayout-account-and-put-apiguidepayout-account) → a notification confirms it.
5. A transfer is prepared, then sent, or it fails → each time a notification and an email. When it failed, they say why (`failureReason`): the amount goes to the next transfer, and the person should check their bank account before then.

## What earns money

| When | `gross` |
|---|---|
| A booking is `COMPLETED` or `NO_SHOW` | what the client paid |
| A booking is cancelled by the client too late to be refunded | what the client paid |
| An order is `DELIVERED` | the products' price; the shipping goes to the carrier |
| Everything was refunded, or nothing was charged | no earning |

A refund made later lowers the earning while it is not in a payout. After that, a negative entry
(`ADJUSTMENT`) is taken from the next payout.

## An earning

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `beneficiaryType` | string | no | `ARTISAN` or `GUIDE` |
| `beneficiaryId` | string | no | Their profile id |
| `sourceType` | string | no | `BOOKING`, `ORDER`, or `ADJUSTMENT` (a refund made after the money was paid out: a negative entry) |
| `reservationId` | string | yes | The booking; `null` otherwise |
| `orderId` | string | yes | The order; `null` otherwise |
| `reference` | string | yes | The booking's or order's number |
| `adjusts` | string | yes | For an `ADJUSTMENT`, the entry it corrects |
| `currency` | string | no | Always `MAD` |
| `gross` | integer | no | What the client paid and was not given back (for an order, the products only, without shipping), in centimes |
| `commissionPercent` | number | no | MarocSphere's share, in percent |
| `commission` | integer | no | MarocSphere's share, in centimes |
| `net` | integer | no | What the artisan or guide gets, in centimes |
| `refunded` | integer | no | Given back to the client, in centimes |
| `status` | string | no | `HELD` (waiting), `RELEASED` (can be paid out), `PAID` or `REVERSED` (refunded before it was paid) |
| `holdUntil` | string (UTC time) | yes | Held until then: 7 days after the session or the delivery |
| `payoutId` | string | yes | The payout it is in |
| `releasedAt` | string (UTC time) | yes | When the hold ended |
| `paidAt` | string (UTC time) | yes | When the transfer was made |
| `createdAt` | string (UTC time) | no | When it was created |

```json
{
  "id": "6b2e446630a1b2a0d4b9fe10",
  "beneficiaryType": "GUIDE",
  "beneficiaryId": "5eed00040000000000000001",
  "sourceType": "BOOKING",
  "reservationId": "6b2e446430a1b2a0d4b9fdfd",
  "orderId": null,
  "reference": "MS-B-6895BA",
  "adjusts": null,
  "currency": "MAD",
  "gross": 30000,
  "commissionPercent": 5,
  "commission": 1500,
  "net": 28500,
  "refunded": 0,
  "status": "RELEASED",
  "holdUntil": "2026-12-25T09:25:23.364Z",
  "payoutId": null,
  "releasedAt": "2026-12-25T10:25:23.364Z",
  "paidAt": null,
  "createdAt": "2026-12-25T10:24:38.165Z"
}
```

## A payout

A payout keeps the bank account it was sent to.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `reference` | string | no | The number to put on the transfer (`MS-P-…`) |
| `beneficiaryType` | string | no | `ARTISAN` or `GUIDE` |
| `beneficiaryId` | string | no | Their profile id |
| `beneficiaryName` | string | yes | Always `null` here: it is the person signed in |
| `amount` | integer | no | Amount, in centimes |
| `currency` | string | no | Always `MAD` |
| `earningIds` | string array | no | The entries it pays |
| `account` | object | no | The bank account it goes to, as it was then ([the bank account](#the-bank-account)) |
| `status` | string | no | `PENDING` (the transfer is to be made), `PAID` or `FAILED` |
| `bankReference` | string | yes | The bank's number for the transfer |
| `failureReason` | string | yes | Why it failed |
| `createdAt` | string (UTC time) | no | When it was created |
| `paidAt` | string (UTC time) | yes | When it was paid |
| `failedAt` | string (UTC time) | yes | When it failed |

```json
{
  "id": "6b2e449330a1b2a0d4b9fe5e",
  "reference": "MS-P-2KMYTD",
  "beneficiaryType": "GUIDE",
  "beneficiaryId": "5eed00040000000000000001",
  "beneficiaryName": null,
  "amount": 47500,
  "currency": "MAD",
  "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
  "account": {
    "holderName": "Hassan Idrissi",
    "bankName": "Banque Exemple",
    "rib": "********************0267",
    "ribLast4": "0267",
    "masked": true,
    "updatedAt": null
  },
  "status": "PAID",
  "bankReference": "VIR-2026-12-0042",
  "failureReason": null,
  "createdAt": "2026-12-25T10:25:23.796Z",
  "paidAt": "2026-12-25T10:25:23.843Z",
  "failedAt": null
}
```

## The bank account

The RIB is stored encrypted and never shown in full again.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `holderName` | string | no | Name on the account |
| `bankName` | string | no | Name of the bank |
| `rib` | string | no | The RIB; only its last 4 digits when `masked` |
| `ribLast4` | string | no | Last 4 digits |
| `masked` | boolean | no | Whether `rib` is masked |
| `updatedAt` | string (UTC time) | yes | When it was saved; `null` on a payout |

```json
{
  "holderName": "Fatima Zahra",
  "bankName": "Banque Exemple",
  "rib": "********************0170",
  "ribLast4": "0170",
  "masked": true,
  "updatedAt": "2026-12-26T11:32:20.115Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/earnings/summary` and `GET /api/guide/earnings/summary`](#get-apiartisanearningssummary-and-get-apiguideearningssummary) | My totals, one entry per currency (always `MAD`); an empty list before the first earning. |
| [`GET /api/artisan/earnings` and `GET /api/guide/earnings`](#get-apiartisanearnings-and-get-apiguideearnings) | My earnings, newest first. |
| [`GET /api/artisan/payouts` and `GET /api/guide/payouts`](#get-apiartisanpayouts-and-get-apiguidepayouts) | The transfers made to me, newest first. |
| [`GET /api/artisan/payouts/{id}` and `GET /api/guide/payouts/{id}`](#get-apiartisanpayoutsid-and-get-apiguidepayoutsid) | One transfer. |
| [`GET /api/artisan/payout-account` and `GET /api/guide/payout-account`](#get-apiartisanpayout-account-and-get-apiguidepayout-account) | My bank account, masked; `data` is `null` until it is given. |
| [`PUT /api/artisan/payout-account` and `PUT /api/guide/payout-account`](#put-apiartisanpayout-account-and-put-apiguidepayout-account) | Saves my bank account. |

### `GET /api/artisan/earnings/summary` and `GET /api/guide/earnings/summary`

My totals, one entry per currency (always `MAD`); an empty list before the first earning.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/guide/earnings/summary HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].currency` | string | no | Always `MAD` |
| `data[].held` | integer | no | Waiting for the end of the hold, in centimes |
| `data[].available` | integer | no | What the next payout would pay, in centimes |
| `data[].inPayout` | integer | no | In a payout being transferred, in centimes |
| `data[].paid` | integer | no | Already transferred, in centimes |

```json
{
  "success": true,
  "data": [{ "currency": "MAD", "held": 0, "available": 47500, "inPayout": 0, "paid": 0 }]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** a short list, not paged.

### `GET /api/artisan/earnings` and `GET /api/guide/earnings`

My earnings, newest first.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `HELD`, `RELEASED`, `PAID`, `REVERSED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/guide/earnings?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an earning](#an-earning) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446630a1b2a0d4b9fe10",
      "beneficiaryType": "GUIDE",
      "beneficiaryId": "5eed00040000000000000001",
      "sourceType": "BOOKING",
      "reservationId": "6b2e446430a1b2a0d4b9fdfd",
      "orderId": null,
      "reference": "MS-B-6895BA",
      "adjusts": null,
      "currency": "MAD",
      "gross": 30000,
      "commissionPercent": 5,
      "commission": 1500,
      "net": 28500,
      "refunded": 0,
      "status": "HELD",
      "holdUntil": "2026-12-31T06:24:38.031Z",
      "payoutId": null,
      "releasedAt": null,
      "paidAt": null,
      "createdAt": "2026-12-25T10:24:38.165Z"
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/artisan/payouts` and `GET /api/guide/payouts`

The transfers made to me, newest first.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `PENDING`, `PAID`, `FAILED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/guide/payouts?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a payout](#a-payout) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449330a1b2a0d4b9fe5e",
      "reference": "MS-P-2KMYTD",
      "beneficiaryType": "GUIDE",
      "beneficiaryId": "5eed00040000000000000001",
      "beneficiaryName": null,
      "amount": 47500,
      "currency": "MAD",
      "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
      "account": {
        "holderName": "Hassan Idrissi",
        "bankName": "Banque Exemple",
        "rib": "********************0267",
        "ribLast4": "0267",
        "masked": true,
        "updatedAt": null
      },
      "status": "PAID",
      "bankReference": "VIR-2026-12-0042",
      "failureReason": null,
      "createdAt": "2026-12-25T10:25:23.796Z",
      "paidAt": "2026-12-25T10:25:23.843Z",
      "failedAt": null
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/artisan/payouts/{id}` and `GET /api/guide/payouts/{id}`

One transfer.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The payout |

**Example request**

```http
GET /api/guide/payouts/6b2e449330a1b2a0d4b9fe5e HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a payout](#a-payout) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449330a1b2a0d4b9fe5e",
    "reference": "MS-P-2KMYTD",
    "beneficiaryType": "GUIDE",
    "beneficiaryId": "5eed00040000000000000001",
    "beneficiaryName": null,
    "amount": 47500,
    "currency": "MAD",
    "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
    "account": {
      "holderName": "Hassan Idrissi",
      "bankName": "Banque Exemple",
      "rib": "********************0267",
      "ribLast4": "0267",
      "masked": true,
      "updatedAt": null
    },
    "status": "PAID",
    "bankReference": "VIR-2026-12-0042",
    "failureReason": null,
    "createdAt": "2026-12-25T10:25:23.796Z",
    "paidAt": "2026-12-25T10:25:23.843Z",
    "failedAt": null
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such payout of mine | Back to the payouts |

**Paging and sorting:** not a list.

### `GET /api/artisan/payout-account` and `GET /api/guide/payout-account`

My bank account, masked; `data` is `null` until it is given.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/artisan/payout-account HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | yes | The result: [the bank account](#the-bank-account) |

```json
{
  "success": true,
  "data": {
    "holderName": "Fatima Zahra",
    "bankName": "Banque fictive (démo)",
    "rib": "********************0170",
    "ribLast4": "0170",
    "masked": true,
    "updatedAt": "2026-12-26T11:32:20.115Z"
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

### `PUT /api/artisan/payout-account` and `PUT /api/guide/payout-account`

Saves my bank account.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | I get a notification; payouts already made keep the old account |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `holderName` | string | yes | not blank, 2 to 100 characters | — | Name on the account |
| `bankName` | string | yes | not blank, 2 to 100 characters | — | Name of the bank |
| `rib` | string | yes | not blank, 24 digits, spaces allowed; the last two must match the others | — | The Moroccan RIB |
| `currentPassword` | string | yes | not blank | — | The person's password: a stolen session must not redirect the money |

**Example request**

```http
PUT /api/artisan/payout-account HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "holderName": "Fatima Zahra",
  "bankName": "Banque Exemple",
  "rib": "999 000 0000000000000001 70",
  "currentPassword": "the current password"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the bank account](#the-bank-account) |

```json
{
  "success": true,
  "data": {
    "holderName": "Fatima Zahra",
    "bankName": "Banque Exemple",
    "rib": "********************0170",
    "ribLast4": "0170",
    "masked": true,
    "updatedAt": "2026-12-26T11:32:20.115Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is wrong; `rib` is not 24 digits (spaces are ignored) | Show each message under its field |
| 400 | `AUTH_WRONG_PASSWORD` | `currentPassword` is wrong: nothing changed | Show it under the password |
| 400 | `PAYOUT_ACCOUNT_RIB_INVALID` | `rib` has 24 digits but is mistyped: its last two digits (the check key) do not match the others. Nothing changed | Show it under the RIB: "Check the RIB: a digit is wrong" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `400 AUTH_WRONG_PASSWORD`:

```json
{
  "success": false,
  "requestId": "d03b6586-4c45-423f-9bb1-37755afe1a5b",
  "error": {
    "code": "AUTH_WRONG_PASSWORD",
    "message": "The current password is incorrect",
    "statusCode": 400
  }
}
```

Example, `400 PAYOUT_ACCOUNT_RIB_INVALID`:

```json
{
  "success": false,
  "requestId": "88fb93d3-8c3d-44ee-986d-6934de96611b",
  "error": {
    "code": "PAYOUT_ACCOUNT_RIB_INVALID",
    "message": "The RIB is not valid: check its digits",
    "statusCode": 400
  }
}
```

A RIB that passes is well typed; it is not proof that the account exists. To try the form,
`999000000000000000000170` is a made-up RIB that passes.

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the totals, the two lists, the bank account form with the password.
- **States:** loading, empty, error (with a retry), success; no earning yet, no bank account yet (no transfer can be made).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`AUTH_WRONG_PASSWORD`, `PAYOUT_ACCOUNT_RIB_INVALID`), and the texts of the
  screens, including one text per earning and payout status. Suggested names: `PAYOUT.ERROR.<CODE>` and `PAYOUT.<KEY>`.
- **Rules to respect:** explain the 7 days and the commission; never keep the RIB or the password in the app.

## What changed for existing screens

- **2026-12-28 (P2.6):** the person is told when a transfer is prepared and when it failed (two new kinds,
  [notifications.md](notifications.md)). Both open the payout: show `failureReason` there, with a link to the bank account.
- **2026-12-26 (P1.11):** saving the bank account can answer `400 PAYOUT_ACCOUNT_RIB_INVALID`: translate it (fr, en, ar) and
  show it under the RIB. Without it, the page shows its generic error. Nothing else changes.
