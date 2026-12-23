# Artisans — profile, marketplace, admin

Step 3.2. Source: `modules/artisans/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md). The artisan's name, phone and language are changed with
`PUT /api/account/me` ([../auth/README.md](../auth/README.md)). Their products are in [../catalog/README.md](../catalog/README.md) (Step 3.3).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/artisan/me` | ARTISAN | My profile |
| `PUT /api/artisan/me` | ARTISAN | Change my profile |
| `GET /api/public/artisans?city=&craftCategory=&cooperativeId=&page=&limit=` | anyone | The marketplace list |
| `GET /api/public/artisans/{id}` | anyone | One artisan's public page |
| `GET /api/admin/artisans` | `ACCOUNTS_VIEW` | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/artisans/{id}` | `ACCOUNTS_VIEW` | One, closed ones included |
| `POST /api/admin/artisans` | `ACCOUNTS_EDIT` | Create: `{ "account", "profile", "dmcId" }` |
| `PUT /api/admin/artisans/{id}` | `ACCOUNTS_EDIT` | Change: `{ "account", "profile", "dmcId" }` |
| `POST /api/admin/artisans/{id}/suspend`, `/reactivate` | `ACCOUNTS_SUSPEND` | Suspend, lift |
| `DELETE /api/admin/artisans/{id}` | `ACCOUNTS_CLOSE` | Close and anonymise |

Earnings, payouts and the bank account they are paid on (`/api/artisan/earnings`, `/payouts`,
`/payout-account`): [payouts/README.md](../payouts/README.md).

---

## The profile

`PUT /api/artisan/me` and the admin's `profile` take the same body:

```json
{
  "craftCategory": "Tapis",
  "bio": "Rugs woven by hand in the Middle Atlas",
  "city": "Fès",
  "cooperativeId": "5eed00070000000000000001",
  "cooperativeName": null,
  "exportEligible": true,
  "pickupAddress": {
    "fullName": "Atelier Nadia", "phone": "+212 600 000 001", "line1": "Derb 4, Talaa Kebira",
    "city": "Fès", "postalCode": "30110", "countryCode": "MA"
  }
}
```

| Field | Rules |
|---|---|
| `craftCategory` | required, ≤ 80 |
| `bio` | optional, ≤ 2000 |
| `city` | optional, ≤ 80 |
| `cooperativeId` / `cooperativeName` | as at sign-up: the id from the [search](../cooperatives/README.md), or a name to create or join, or neither for an independent artisan; not both |
| `exportEligible` | optional, default `false`: may ship abroad (ADR-002) |
| `pickupAddress` | optional: where the carrier collects parcels. Same fields as a [client address](../clients/README.md#addresses) (`isDefault` is ignored), and **`countryCode` must be `MA`** |

A `PUT` replaces the whole profile: a field left out is cleared.

The answer (also of `GET /me` and the admin calls):

```json
{
  "id": "…",
  "account": { "userId": "…", "email": "…", "firstName": "Nadia", "…": "…" },
  "craftCategory": "Tapis", "bio": "…", "city": "Fès",
  "cooperative": { "id": "…", "name": "Coopérative Al Amal", "city": "Fès" },
  "independent": false,
  "exportEligible": true,
  "pickupAddress": { "…": "…" },
  "dmcId": null,
  "ratingAverage": 0, "ratingCount": 0,
  "createdAt": "…"
}
```

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | A field (`pickupAddress.countryCode` when not `MA`, `cooperativeId` when unknown, `cooperativeName` with an id or without letters; the admin calls prefix them with `profile.`, and `dmcId` when unknown) |

---

## The marketplace

Artisans whose account is enabled, best rated first, then newest. No email, phone, pick-up
address or account details: only what a visitor needs.

```json
{
  "id": "…", "firstName": "Nadia", "lastName": "Berrada",
  "craftCategory": "Tapis", "bio": "…", "city": "Fès",
  "cooperative": { "id": "…", "name": "Coopérative Al Amal", "city": "Fès" },
  "exportEligible": true, "ratingAverage": 4.6, "ratingCount": 12
}
```

- `city` and `craftCategory` match the whole value, ignoring case (`fès` finds `Fès`, `Fe`
  finds nothing). `cooperativeId` lists a cooperative's artisans.
- `ratingAverage` / `ratingCount` come from the clients' [reviews](../reviews/README.md) (3.6),
  after a completed booking. The list is best rated first.
- A suspended or closed artisan disappears from the list at once, and their page answers `404`.

---

## Admin

`POST` takes `{ "account": {…sign-up fields with an initial password}, "profile": {…}, "dmcId": null }`;
`PUT` takes `{ "account": {…identity}, "profile": {…}, "dmcId": null }`. `dmcId` links the artisan
to a [DMC](../dmcs/README.md) (optional; `null` removes the link).

Closing removes the bio and the pick-up address (D-38); the artisan's products and orders stay, and the products leave the marketplace.
