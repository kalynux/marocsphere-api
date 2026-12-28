# Earnings and payouts

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-28 (P2.6).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

MarocSphere owes its artisans and guides what clients paid, less the commission. A session or a delivered
order makes an **earning**, held 7 days. A **payout** gathers what is due to one person: the team makes the
bank transfer, then marks it paid. On the 1st and the 15th, at 07:00 in Morocco, the server prepares the
payouts by itself.

**Screens that need it:** earnings, "who is owed what", payouts, one payout.

## The flow

1. "Due" → [`GET /api/admin/earnings/due`](#get-apiadminearningsdue).
2. The payouts are prepared by the server, or now: for everyone → [`POST /api/admin/payouts/run`](#post-apiadminpayoutsrun); for one person → [`POST /api/admin/payouts`](#post-apiadminpayouts). Each person is told that a transfer is being prepared.
3. The transfers to make → [`GET /api/admin/payouts`](#get-apiadminpayouts) with `status=PENDING`; one opens → [`GET /api/admin/payouts/{id}`](#get-apiadminpayoutsid) → the bank details and the `reference` to write on the transfer.
4. The transfer is made → [`POST /api/admin/payouts/{id}/mark-paid`](#post-apiadminpayoutsidmark-paid) → the person is told. It was refused → [`POST /api/admin/payouts/{id}/mark-failed`](#post-apiadminpayoutsidmark-failed) → the person is told, with the reason, and the money goes to the next payout.
5. The detail of what was earned → [`GET /api/admin/earnings`](#get-apiadminearnings).

## Bank details

The full `rib` is shown only with the permission `PAYOUTS_MANAGE`; with `PAYOUTS_VIEW` alone it is masked
(`masked` is `true`).

Always read `masked`, not the permission. In rare cases someone with `PAYOUTS_MANAGE` gets a masked `rib` too:
the server cannot read that bank account any more. The transfer cannot be made from the page: the person must
tell the technical team. The other fields are right.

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

The example is what someone without `PAYOUTS_MANAGE` sees.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `reference` | string | no | The number to put on the transfer (`MS-P-…`) |
| `beneficiaryType` | string | no | `ARTISAN` or `GUIDE` |
| `beneficiaryId` | string | no | Their profile id |
| `beneficiaryName` | string | yes | Name; `null` once the account is closed |
| `amount` | integer | no | Amount, in centimes |
| `currency` | string | no | Always `MAD` |
| `earningIds` | string array | no | The entries it pays |
| `account` | object | no | The bank account it goes to, as it was then |
| `account.holderName` | string | no | Name on the account |
| `account.bankName` | string | no | Name of the bank |
| `account.rib` | string | no | The RIB; only its last 4 digits when `masked` |
| `account.ribLast4` | string | no | Last 4 digits |
| `account.masked` | boolean | no | Whether `rib` is masked |
| `account.updatedAt` | string (UTC time) | yes | When it was saved; `null` on a payout |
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
  "beneficiaryName": "Hassan Idrissi",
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

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/earnings`](#get-apiadminearnings) | Every earning, newest first. |
| [`GET /api/admin/earnings/due`](#get-apiadminearningsdue) | Who is owed what now, the largest first. |
| [`GET /api/admin/payouts`](#get-apiadminpayouts) | The payouts, newest first. |
| [`GET /api/admin/payouts/{id}`](#get-apiadminpayoutsid) | One payout. |
| [`POST /api/admin/payouts`](#post-apiadminpayouts) | Prepares the payout of one person, with everything due to them. |
| [`POST /api/admin/payouts/run`](#post-apiadminpayoutsrun) | Prepares the payout of everyone who is owed something, and says who was left out. |
| [`POST /api/admin/payouts/{id}/mark-paid`](#post-apiadminpayoutsidmark-paid) | Says the transfer was made. |
| [`POST /api/admin/payouts/{id}/mark-failed`](#post-apiadminpayoutsidmark-failed) | Says the transfer did not go through. |

### `GET /api/admin/earnings`

Every earning, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `EARNINGS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `beneficiaryType` | string (one of) | no | none | `ARTISAN`, `GUIDE` | Artisans or guides |
| `beneficiaryId` | string | no | none | a valid id (24 hexadecimal characters) | One artisan or guide |
| `status` | string (one of) | no | none | `HELD`, `RELEASED`, `PAID`, `REVERSED` | One status |
| `reservationId` | string | no | none | a valid id (24 hexadecimal characters) | One booking |
| `orderId` | string | no | none | a valid id (24 hexadecimal characters) | One order |
| `payoutId` | string | no | none | a valid id (24 hexadecimal characters) | What one payout pays |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/earnings?beneficiaryType=GUIDE&limit=1 HTTP/1.1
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
      "status": "RELEASED",
      "holdUntil": "2026-12-25T09:25:23.364Z",
      "payoutId": null,
      "releasedAt": "2026-12-25T10:25:23.364Z",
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
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter (an id that is not a valid id included) or the paging is wrong: `details.fields` names it | A bug in the app: send only ids the API gave; show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/earnings/due`

Who is owed what now, the largest first.

| | |
|---|---|
| Who may call it | Staff with the permission `EARNINGS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/admin/earnings/due HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].beneficiaryType` | string | no | `ARTISAN` or `GUIDE` |
| `data[].beneficiaryId` | string | no | Their profile id |
| `data[].beneficiaryName` | string | yes | Name; `null` once the account is closed |
| `data[].currency` | string | no | Always `MAD` |
| `data[].amount` | integer | no | What is due now, in centimes |
| `data[].earnings` | integer | no | Number of entries it adds up |
| `data[].hasAccount` | boolean | no | Whether they gave a bank account |

```json
{
  "success": true,
  "data": [
    {
      "beneficiaryType": "GUIDE",
      "beneficiaryId": "5eed00040000000000000001",
      "beneficiaryName": "Hassan Idrissi",
      "currency": "MAD",
      "amount": 47500,
      "earnings": 2,
      "hasAccount": true
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** a short list, not paged.

### `GET /api/admin/payouts`

The payouts, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `beneficiaryType` | string (one of) | no | none | `ARTISAN`, `GUIDE` | Artisans or guides |
| `beneficiaryId` | string | no | none | a valid id (24 hexadecimal characters) | One artisan or guide |
| `status` | string (one of) | no | none | `PENDING`, `PAID`, `FAILED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/payouts?status=PAID&limit=1 HTTP/1.1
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
      "beneficiaryName": "Hassan Idrissi",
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
  "meta": { "total": 1, "page": 1, "limit": 1, "pages": 1 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter (an id that is not a valid id included) or the paging is wrong: `details.fields` names it | A bug in the app: send only ids the API gave; show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/payouts/{id}`

One payout.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The payout |

**Example request**

```http
GET /api/admin/payouts/6b2e449330a1b2a0d4b9fe5e HTTP/1.1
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
    "status": "PAID",
    "amount": 47500,
    "account": {
      "holderName": "Hassan Idrissi",
      "bankName": "Banque Exemple",
      "rib": "********************0267",
      "ribLast4": "0267",
      "masked": true,
      "updatedAt": null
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
| 404 | `NOT_FOUND` | No such payout | Back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/payouts`

Prepares the payout of one person, with everything due to them.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_MANAGE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Takes their earnings; no money moves: the team makes the transfer. The person is told by a notification and an email that a transfer is being prepared |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `beneficiaryType` | string | yes | `ARTISAN`, `GUIDE` | — | Who is paid |
| `beneficiaryId` | string | yes | not blank | — | Their profile id |

**Example request**

```http
POST /api/admin/payouts HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "beneficiaryType": "GUIDE", "beneficiaryId": "5eed00040000000000000001" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a payout](#a-payout) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449330a1b2a0d4b9fe5b",
    "reference": "MS-P-Y7Y5DA",
    "beneficiaryType": "GUIDE",
    "beneficiaryId": "5eed00040000000000000001",
    "beneficiaryName": "Hassan Idrissi",
    "amount": 47500,
    "currency": "MAD",
    "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
    "account": {
      "holderName": "Hassan Idrissi",
      "bankName": "Banque Exemple",
      "rib": "999000000000000000000267",
      "ribLast4": "0267",
      "masked": false,
      "updatedAt": null
    },
    "status": "PENDING",
    "bankReference": null,
    "failureReason": null,
    "createdAt": "2026-12-25T10:25:23.647Z",
    "paidAt": null,
    "failedAt": null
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
| 404 | `NOT_FOUND` | No such artisan or guide | A not-found state, with a way back |
| 409 | `PAYOUT_ACCOUNT_MISSING` | They have not given a bank account | Ask them to add it in partner-dash |
| 409 | `PAYOUT_NOTHING_DUE` | Nothing is due, or it adds up to zero or less (`details.amount`) | Reload what is due |
| 409 | `CONFLICT` | Their earnings changed at the same moment | Reload it, then let the person try again |

Example, `409 PAYOUT_NOTHING_DUE`:

```json
{
  "success": false,
  "requestId": "908ce1e7-5542-4aaa-b61c-0efc753bd94e",
  "error": {
    "code": "PAYOUT_NOTHING_DUE",
    "message": "Nothing is due to this artisan or guide yet",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/payouts/run`

Prepares the payout of everyone who is owed something, and says who was left out.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_MANAGE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Takes the earnings; no money moves: the team makes the transfers. Each person is told by a notification and an email that a transfer is being prepared |

**Body:** none.

**Example request**

```http
POST /api/admin/payouts/run HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.created` | array of objects | no | The payouts made ([a payout](#a-payout)) |
| `data.skipped[]` | array of objects | no | Who was left out, and why |
| `data.skipped[].beneficiaryType` | string | no | `ARTISAN` or `GUIDE` |
| `data.skipped[].beneficiaryId` | string | no | Their profile id |
| `data.skipped[].beneficiaryName` | string | yes | Name |
| `data.skipped[].amount` | integer | no | What is due, in centimes |
| `data.skipped[].reason` | string | no | An error code, for example `PAYOUT_ACCOUNT_MISSING` |

```json
{
  "success": true,
  "data": {
    "created": [
      {
        "id": "6b2e449330a1b2a0d4b9fe5e",
        "reference": "MS-P-2KMYTD",
        "beneficiaryType": "GUIDE",
        "beneficiaryId": "5eed00040000000000000001",
        "beneficiaryName": "Hassan Idrissi",
        "amount": 47500,
        "currency": "MAD",
        "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
        "account": {
          "holderName": "Hassan Idrissi",
          "bankName": "Banque Exemple",
          "rib": "999000000000000000000267",
          "ribLast4": "0267",
          "masked": false,
          "updatedAt": null
        },
        "status": "PENDING",
        "bankReference": null,
        "failureReason": null,
        "createdAt": "2026-12-25T10:25:23.796Z",
        "paidAt": null,
        "failedAt": null
      }
    ],
    "skipped": []
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** not a list.

### `POST /api/admin/payouts/{id}/mark-paid`

Says the transfer was made.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_MANAGE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its earnings become `PAID`; the person is told |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The payout |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `bankReference` | string | yes | not blank, ≤ 100 characters | — | The bank's number for the transfer |

**Example request**

```http
POST /api/admin/payouts/6b2e449330a1b2a0d4b9fe5e/mark-paid HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "bankReference": "VIR-2026-12-0042" }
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
    "beneficiaryName": "Hassan Idrissi",
    "amount": 47500,
    "currency": "MAD",
    "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
    "account": {
      "holderName": "Hassan Idrissi",
      "bankName": "Banque Exemple",
      "rib": "999000000000000000000267",
      "ribLast4": "0267",
      "masked": false,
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
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such payout | Back to the list |
| 409 | `PAYOUT_INVALID_STATUS` | Already `PAID` or `FAILED`: `details.status` | Reload the payout |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 PAYOUT_INVALID_STATUS`:

```json
{
  "success": false,
  "requestId": "0824e9e9-9b99-4363-b5cb-de4378471cdd",
  "error": {
    "code": "PAYOUT_INVALID_STATUS",
    "message": "The payout is PAID",
    "statusCode": 409,
    "details": { "status": "PAID" }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/payouts/{id}/mark-failed`

Says the transfer did not go through.

| | |
|---|---|
| Who may call it | Staff with the permission `PAYOUTS_MANAGE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its earnings go back to the next payout; the person is told by a notification and an email **with the `reason` as it was typed** |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The payout |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why it did not go through. The artisan or guide reads it |

**Example request**

```http
POST /api/admin/payouts/6b2e449330a1b2a0d4b9fe5b/mark-failed HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Compte clôturé." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a payout](#a-payout) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449330a1b2a0d4b9fe5b",
    "reference": "MS-P-Y7Y5DA",
    "beneficiaryType": "GUIDE",
    "beneficiaryId": "5eed00040000000000000001",
    "beneficiaryName": "Hassan Idrissi",
    "amount": 47500,
    "currency": "MAD",
    "earningIds": ["6b2e446630a1b2a0d4b9fe0f", "6b2e446630a1b2a0d4b9fe10"],
    "account": {
      "holderName": "Hassan Idrissi",
      "bankName": "Banque Exemple",
      "rib": "999000000000000000000267",
      "ribLast4": "0267",
      "masked": false,
      "updatedAt": null
    },
    "status": "FAILED",
    "bankReference": null,
    "failureReason": "Compte clôturé.",
    "createdAt": "2026-12-25T10:25:23.647Z",
    "paidAt": null,
    "failedAt": "2026-12-25T10:25:23.734Z"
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
| 404 | `NOT_FOUND` | No such payout | Back to the list |
| 409 | `PAYOUT_INVALID_STATUS` | Already `PAID` or `FAILED`: `details.status` | Reload the payout |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** what is due, the payouts with "paid" and "failed", the earnings.
- **States:** loading, empty, error (with a retry), success; nothing due, no bank account (`hasAccount` is `false`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`PAYOUT_ACCOUNT_MISSING`, `PAYOUT_INVALID_STATUS`, `PAYOUT_NOTHING_DUE`), and the texts of the
  screens, including one text per earning and payout status, and per `reason` of a person left out. Suggested names: `PAYOUT.ERROR.<CODE>` and `PAYOUT.<KEY>`.
- **Rules to respect:** let people copy the `rib`, the amount and the `reference`; never store the `rib`; ask before marking paid: it cannot be undone. When `masked` is `true` for someone who can make payouts, hide the "copy" button and say that the bank account cannot be read.

## What changed for existing screens

2026-12-28 (P2.6): the artisan or guide is now told when a payout is prepared, and when it is marked failed, with the
`reason` as it was typed. Say next to that field that they read it. No answer changes.

2026-12-26 (P1.11): the bank accounts are stored encrypted. The answers keep their shape; `masked` can now, rarely,
be `true` for someone with `PAYOUTS_MANAGE` (see [Bank details](#bank-details)).

2026-12-26 (P1.15): an id filter of the earnings or the payouts list that is not a valid id answers
`400 VALIDATION_ERROR` (`details.fields` names it), no longer `500`. Nothing to change in the app.
