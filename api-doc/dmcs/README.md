# DMCs — admin

Step 3.2. Source: `modules/dmcs/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md).

A DMC (destination management company) is a local agency that artisans and guides may work
with. It has **no dashboard yet**: its account has no password, so login answers
`401 AUTH_INVALID_CREDENTIALS`. It exists so artisans and guides can be linked to it (their
`dmcId`). Only admins manage it.

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/dmcs?status=&q=&page=&limit=` | `ACCOUNTS_VIEW` | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/dmcs/{id}` | `ACCOUNTS_VIEW` | One, closed ones included |
| `POST /api/admin/dmcs` | `ACCOUNTS_EDIT` | Create |
| `PUT /api/admin/dmcs/{id}` | `ACCOUNTS_EDIT` | Change |
| `DELETE /api/admin/dmcs/{id}` | `ACCOUNTS_CLOSE` | Close |

There is no suspend: a DMC cannot sign in anyway.

```json
{
  "account": { "email": "contact@atlas-dmc.ma", "firstName": "Rachid", "lastName": "Bennani", "phone": "+212 522 000 000" },
  "profile": { "companyName": "Atlas DMC", "coverageArea": "Marrakech and the south" }
}
```

`account` as for the other kinds, **without `password`** (one sent is ignored); on `PUT`, the
identity fields only. `companyName` required (≤ 120), `coverageArea` optional (≤ 120).

```json
{ "id": "…", "account": { "userId": "…", "email": "contact@atlas-dmc.ma", "…": "…" }, "companyName": "Atlas DMC", "coverageArea": "…", "createdAt": "…" }
```

Linking: send the DMC's `id` as `dmcId` when an admin creates or updates an artisan or a guide.
An unknown `dmcId` is a `400 VALIDATION_ERROR` on `dmcId`.
