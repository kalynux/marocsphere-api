# Guides — profile, certification, private tour, marketplace

Step 3.2. Source: `modules/guides/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md). The guide's name, phone and language are changed with
`PUT /api/account/me` ([../auth/README.md](../auth/README.md)). A guide's experiences are in
[../experiences/README.md](../experiences/README.md) (Step 3.4). The private tour's weekly availability and every booking: [../bookings/README.md](../bookings/README.md)
(Step 3.5).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/guide/me` | GUIDE | My profile |
| `PUT /api/guide/me` | GUIDE | Change my profile |
| `GET /api/guide/private-tour` | GUIDE | My private-tour offer |
| `PUT /api/guide/private-tour` | GUIDE | Change it |
| `GET /api/public/guides?city=&language=&page=&limit=` | anyone | The marketplace list |
| `GET /api/public/guides/{id}` | anyone | One guide's public page |
| `GET /api/admin/guides` | `ACCOUNTS_VIEW` | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/guides/{id}` | `ACCOUNTS_VIEW` | One, closed ones included |
| `POST /api/admin/guides` | `ACCOUNTS_EDIT` (+ `GUIDES_CERTIFY` to change the certification) | Create |
| `PUT /api/admin/guides/{id}` | `ACCOUNTS_EDIT` (+ `GUIDES_CERTIFY` to change the certification) | Change, **certify** |
| `POST /api/admin/guides/{id}/suspend`, `/reactivate` | `ACCOUNTS_SUSPEND` | Suspend, lift |
| `DELETE /api/admin/guides/{id}` | `ACCOUNTS_CLOSE` | Close and anonymise |

Earnings, payouts and the bank account they are paid on (`/api/guide/earnings`, `/payouts`,
`/payout-account`): [payouts/README.md](../payouts/README.md).

---

## Listed: certified, available, enabled

A guide is on the marketplace (`listed: true`) only when all three hold:

1. **certified**: `certificationStatus` is `CERTIFIED`. Only an admin sets it (`PENDING` →
   `CERTIFIED` or `REJECTED`, and back). Every new guide starts `PENDING`;
2. **available**: the guide's own switch. It can be on only while certified;
3. the account is enabled (not suspended or closed).

Rules a guide meets when editing their profile:

- asking for `available: true` while not certified → `409 GUIDE_NOT_CERTIFIED`;
- a certified guide who **changes their licence number** goes back to `PENDING` and off the
  marketplace (no error: the answer shows `certificationStatus: "PENDING"`, `available: false`).
  An admin then checks the new licence.

## The profile

`PUT /api/guide/me` and the admin's `profile` take the same body:

```json
{
  "bio": "Walks through the medina of Fès",
  "city": "Fès",
  "languages": ["fr", "en", "ar"],
  "specialties": ["History", "Food"],
  "yearsOfExperience": 7,
  "licenseNumber": "GT-12345",
  "available": true
}
```

| Field | Rules |
|---|---|
| `bio` | optional, ≤ 2000 |
| `city` | optional, ≤ 80 |
| `languages` | optional, ≤ 10 tags like `fr`, `en-GB` |
| `specialties` | optional, ≤ 10, each 1–60 characters |
| `yearsOfExperience` | optional, 0–80 |
| `licenseNumber` | optional, ≤ 60 |
| `available` | optional, default `false`: see above |

A `PUT` replaces the whole profile: a field left out is cleared (and `available` turns off).

The answer (also of `GET /me` and the admin calls):

```json
{
  "id": "…",
  "account": { "userId": "…", "email": "…", "firstName": "Youssef", "…": "…" },
  "bio": "…", "city": "Fès", "languages": ["fr", "en"], "specialties": ["History"],
  "yearsOfExperience": 7, "licenseNumber": "GT-12345",
  "certificationStatus": "CERTIFIED", "certificationScore": 4.5,
  "available": true, "listed": true,
  "dmcId": null,
  "privateTour": { "enabled": true, "pricePerHour": 25000, "currency": "MAD", "minHours": 2, "maxHours": 6, "minNoticeHours": 24 },
  "ratingAverage": 0, "ratingCount": 0,
  "createdAt": "…"
}
```

---

## The private tour

The guide's own offer, booked by the hour (ADR-002 D-1). Bookings come with Step 3.6.

```json
{ "enabled": true, "pricePerHour": 25000, "minHours": 2, "maxHours": 6, "minNoticeHours": 24 }
```

| Field | Rules |
|---|---|
| `enabled` | required |
| `pricePerHour` | **in centimes of MAD** (25000 = 250.00 MAD), 100 – 10 000 000; required when `enabled` |
| `minHours`, `maxHours` | required, 1–12, `maxHours` ≥ `minHours` |
| `minNoticeHours` | required, 0–168: how long before the start a booking must be made |

The answer adds `"currency": "MAD"`. The marketplace shows the offer only while `enabled`;
showing prices in EUR or USD is the frontend's job (D-39).

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | A field (`pricePerHour` missing while enabled, `maxHours` below `minHours`) |

---

## The marketplace

Listed guides only, best rated first, then newest. No email, phone, licence or certification
details.

```json
{
  "id": "…", "firstName": "Youssef", "lastName": "Alaoui",
  "bio": "…", "city": "Fès", "languages": ["fr", "en"], "specialties": ["History"],
  "yearsOfExperience": 7,
  "privateTour": { "pricePerHour": 25000, "currency": "MAD", "minHours": 2, "maxHours": 6, "minNoticeHours": 24 },
  "ratingAverage": 4.8, "ratingCount": 30
}
```

- `city` matches the whole value, ignoring case; `language` is one tag the guide speaks (`en`).
- `privateTour` is `null` when the guide offers none.
- `ratingAverage` / `ratingCount` come from the clients' [reviews](../reviews/README.md) (3.6),
  after a completed booking.
- A guide who is not listed any more answers `404` on their page.

---

## Admin

`POST` takes `{ "account": {…sign-up fields with an initial password}, "profile": {…},
"certificationStatus": "PENDING", "certificationScore": null, "dmcId": null }`;
`certificationStatus` defaults to `PENDING`.

`PUT` takes `{ "account": {…identity}, "profile": {…}, "certificationStatus": "CERTIFIED",
"certificationScore": 4.5, "dmcId": null }`, with `certificationStatus` **required**. An admin
can certify and set `available: true` in the same call, and can change the licence without
the certification being reset. `certificationScore` is 0–5, optional.

| Status | When |
|---|---|
| `409 GUIDE_NOT_CERTIFIED` | `available: true` with a status other than `CERTIFIED` |

Closing removes the bio and the licence number, and switches off the private tour (D-38).
