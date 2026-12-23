# Earnings and payouts

Step 3.12 (ADR-002 D-8, D-67). Source: `modules/payouts/`. Shared rules (envelope, errors,
roles): [../README.md](../README.md).

The client pays MarocSphere; MarocSphere pays the artisan or guide later, by bank transfer, less
its commission. This module keeps that ledger and the transfers.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/{artisan,guide}/earnings?status=&page=&limit=` | ARTISAN, GUIDE | My earnings, newest first |
| `GET /api/{artisan,guide}/earnings/summary` | ARTISAN, GUIDE | Held, available, in a payout, paid |
| `GET /api/{artisan,guide}/payouts?status=&page=&limit=` | ARTISAN, GUIDE | The transfers made to me |
| `GET /api/{artisan,guide}/payouts/{id}` | ARTISAN, GUIDE | One of them |
| `GET /api/{artisan,guide}/payout-account` | ARTISAN, GUIDE | My bank account (masked), or `null` |
| `PUT /api/{artisan,guide}/payout-account` | ARTISAN, GUIDE | Save it (needs my password) |
| `GET /api/admin/earnings?beneficiaryType=&beneficiaryId=&status=&reservationId=&orderId=&payoutId=` | `EARNINGS_VIEW` | The whole ledger |
| `GET /api/admin/earnings/due` | `EARNINGS_VIEW` | Who is owed what now |
| `GET /api/admin/payouts?beneficiaryType=&beneficiaryId=&status=` | `PAYOUTS_VIEW` | Every payout |
| `GET /api/admin/payouts/{id}` | `PAYOUTS_VIEW` | One payout |
| `POST /api/admin/payouts` | `PAYOUTS_MANAGE` | Pay one artisan or guide (`201`) |
| `POST /api/admin/payouts/run` | `PAYOUTS_MANAGE` | Pay everyone owed something |
| `POST /api/admin/payouts/{id}/mark-paid` | `PAYOUTS_MANAGE` | The transfer was made |
| `POST /api/admin/payouts/{id}/mark-failed` | `PAYOUTS_MANAGE` | The transfer did not go through |

`beneficiaryType` is `ARTISAN` or `GUIDE`; `beneficiaryId` is the artisan's or guide's
**profile** id. Amounts are in centimes.

## Earnings

A booking that was charged earns its provider one **earning** when it closes:

| The booking ends | Earning |
|---|---|
| `COMPLETED` | what the client paid |
| `NO_SHOW` | what the client paid (nothing is refunded) |
| `CANCELLED` by the client too late (no refund) | what the client paid |
| `CANCELLED` with a full refund, or never charged | none |

A delivered **order** (3.13) earns its artisan one earning too (`sourceType: "ORDER"`,
`orderId`, the order's `MS-O-` reference):

- `gross` is the **items' price only**: shipping pays the carrier and is not the artisan's.
- A refund on the order comes out of the items first: `gross` is the items' price less what
  was refunded on the order, never below 0 (a refund of everything leaves no earning).
- It is held `EARNINGS_HOLD_DAYS` after **delivery**. An order cancelled before shipping earns
  nothing.

```json
{
  "id": "…", "beneficiaryType": "ARTISAN", "beneficiaryId": "…", "sourceType": "BOOKING",
  "reservationId": "…", "orderId": null, "reference": "MS-B-7K2Q9P", "adjusts": null, "currency": "MAD",
  "gross": 40000, "commissionPercent": 5, "commission": 2000, "net": 38000, "refunded": 0,
  "status": "HELD", "holdUntil": "2026-12-30T11:00:00Z", "payoutId": null,
  "releasedAt": null, "paidAt": null, "createdAt": "2026-12-23T11:00:00Z"
}
```

- `gross`: what the client paid and kept paid. `commission`: MarocSphere's share at the booking's
  `commissionPercent` (fixed when it was booked), rounded to the centime. `net`: what the
  provider gets.
- **`HELD`** until `holdUntil` (`EARNINGS_HOLD_DAYS`, 7 by default, after the session), in case of
  a complaint; then **`RELEASED`**: it can be paid out. A payout takes it (`payoutId`), and
  **`PAID`** once the transfer is made. **`REVERSED`**: everything was refunded before it was
  paid.
- **Refunds.** A refund made later lowers `gross`, `commission` and `net` while the earning is not
  in a payout. Once it is, a negative earning (`sourceType: "ADJUSTMENT"`, `adjusts`: the earning
  it corrects) is added, released at once, and the next payout deducts it.

`GET …/earnings/summary` answers one line per currency:

```json
[ { "currency": "MAD", "held": 38000, "available": 28500, "inPayout": 0, "paid": 114000 } ]
```

`available` is what the next payout would pay (adjustments included).

## The bank account

```
PUT /api/artisan/payout-account
{ "holderName": "Fatima Zahra", "bankName": "Banque Populaire",
  "rib": "181 330 21118 12345678901 23", "currentPassword": "…" }
```

- `rib`: a Moroccan RIB, **24 digits**; spaces are ignored. Its check key is not verified: the
  first transfer is the real check.
- `currentPassword` is required, so a stolen session cannot send the money elsewhere. A wrong one
  answers `400 AUTH_WRONG_PASSWORD`.
- The owner always gets a notification (`PAYOUT_ACCOUNT_CHANGED`, with the last 4 digits).
- Read back **masked**:

  ```json
  { "holderName": "Fatima Zahra", "bankName": "Banque Populaire",
    "rib": "********************0123", "ribLast4": "0123", "masked": true, "updatedAt": "…" }
  ```

Payouts already made keep the account they were sent to. The account is deleted when the artisan's
or guide's account is closed.

## Payouts (the team)

The team sends the transfers from MarocSphere's bank; the API keeps track (no payout provider yet).

1. **`GET /api/admin/earnings/due`**: who is owed what, largest first.

   ```json
   [ { "beneficiaryType": "ARTISAN", "beneficiaryId": "…", "beneficiaryName": "Fatima Zahra",
       "currency": "MAD", "amount": 66500, "earnings": 2, "hasAccount": true } ]
   ```

2. **`POST /api/admin/payouts`** `{ "beneficiaryType": "ARTISAN", "beneficiaryId": "…" }` takes
   every released earning of that person not yet in a payout (in one currency) and answers the
   payout, `PENDING`, with the **full RIB** and a reference (`MS-P-…`) to put on the transfer.
   **`POST /api/admin/payouts/run`** does the same for everyone owed something and lists who it
   skipped and why:

   ```json
   { "created": [ { "…": "payouts" } ],
     "skipped": [ { "beneficiaryType": "GUIDE", "beneficiaryId": "…", "beneficiaryName": "Hassan Idrissi",
                    "amount": 28500, "reason": "PAYOUT_ACCOUNT_MISSING" } ] }
   ```

On the 1st and the 15th a job has already done step 2 (below).

3. Make the transfer, then **`POST /api/admin/payouts/{id}/mark-paid`**
   `{ "bankReference": "VIR-2026-12-0042" }`: its earnings become `PAID` and the person is told
   (`PROVIDER_PAYOUT_PAID`). Or **`…/mark-failed`** `{ "reason": "Account closed" }`: its earnings
   go back to the next payout.

```json
{
  "id": "…", "reference": "MS-P-4H7KQ2", "beneficiaryType": "ARTISAN", "beneficiaryId": "…",
  "beneficiaryName": "Fatima Zahra", "amount": 66500, "currency": "MAD", "earningIds": ["…", "…"],
  "account": { "holderName": "Fatima Zahra", "bankName": "Banque Populaire",
               "rib": "181330211181234567890123", "ribLast4": "0123", "masked": false, "updatedAt": null },
  "status": "PENDING", "bankReference": null, "failureReason": null,
  "createdAt": "…", "paidAt": null, "failedAt": null
}
```

- The full RIB is shown only to staff holding `PAYOUTS_MANAGE` (SUPER_ADMIN by default); with
  `PAYOUTS_VIEW` alone it is masked. The artisan or guide sees their payouts masked too.
- An earning is never in two payouts: taking them and writing the payout is one transaction.
- When what is due adds up to zero or less (an adjustment larger than new earnings), there is
  nothing to pay: the balance waits for the next earnings.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | A field is missing or too long |
| `403 AUTH_FORBIDDEN` | The permission is missing (`details.permission`) |
| `404 NOT_FOUND` | No such artisan, guide or payout (an artisan or guide reading someone else's payout too) |
| `409 PAYOUT_ACCOUNT_MISSING` | The person has not given a bank account |
| `409 PAYOUT_NOTHING_DUE` | Nothing released, or it adds up to zero or less (`details.amount`) |
| `409 PAYOUT_INVALID_STATUS` | The payout is already `PAID` or `FAILED` (`details.status`) |
| `409 CONFLICT` | Changed meanwhile: reload and try again |

## The jobs

- **Every hour:** releases the earnings whose hold is over, and records any earning a booking's
  closing missed (an error, a restart) for bookings closed in the last 3 days.
- **The 1st and the 15th, 07:00 in Morocco** (D-46): does what `POST /api/admin/payouts/run`
  does, so the payouts are ready (`PENDING`) when the team comes in. The team makes the
  transfers and marks them paid; a payout the job prepared has no creator.
