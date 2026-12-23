# Clients — profile and delivery addresses

Step 3.2. Source: `modules/clients/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md). The client's name, phone and language are changed with
`PUT /api/account/me` ([../auth/README.md](../auth/README.md)).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/me` | CLIENT | My profile with my addresses |
| `GET /api/client/addresses` | CLIENT | My addresses |
| `POST /api/client/addresses` | CLIENT | Add one |
| `PUT /api/client/addresses/{addressId}` | CLIENT | Replace one |
| `DELETE /api/client/addresses/{addressId}` | CLIENT | Remove one |
| `GET /api/admin/clients` | `ACCOUNTS_VIEW` | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/clients/{id}` | `ACCOUNTS_VIEW` | One, closed ones included |
| `POST /api/admin/clients` | `ACCOUNTS_EDIT` | Create: `{ "account": {…} }` |
| `PUT /api/admin/clients/{id}` | `ACCOUNTS_EDIT` | Change the identity: `{ "account": {…} }` |
| `POST /api/admin/clients/{id}/suspend`, `/reactivate` | `ACCOUNTS_SUSPEND` | Suspend, lift |
| `DELETE /api/admin/clients/{id}` | `ACCOUNTS_CLOSE` | Close and anonymise |

---

## The client

```json
{
  "id": "5eed00020000000000000001",
  "account": { "userId": "…", "email": "sara@example.com", "firstName": "Sara", "…": "…" },
  "addresses": [ { "id": "…", "fullName": "Sara Alami", "…": "…", "isDefault": true } ],
  "createdAt": "2026-12-22T08:46:18.236Z"
}
```

## Addresses

The places orders are shipped to (ADR-002 D-5):

```json
{
  "fullName": "Sara Alami",
  "phone": "+33 6 00 00 00 00",
  "line1": "12 rue des Lilas",
  "line2": "Bâtiment B",
  "city": "Paris",
  "postalCode": "75011",
  "countryCode": "FR",
  "isDefault": true
}
```

| Field | Rules |
|---|---|
| `fullName` | required, ≤ 100: the person who receives the parcel |
| `phone` | required, ≤ 30: the carrier calls it |
| `line1` | required, ≤ 200 |
| `line2` | optional, ≤ 200 |
| `city` | required, ≤ 100 |
| `postalCode` | optional, ≤ 20 |
| `countryCode` | required, 2 capital letters (ISO 3166: `MA`, `FR`, `US`) |
| `isDefault` | optional, see below |

The answer is the address with its `id`. **There is always exactly one default** while the list
is not empty:

- the first address is the default whatever `isDefault` says;
- adding or updating one with `isDefault: true` takes the default from the others;
- updating the default with `isDefault: false` hands it to another address (the only address
  stays the default); leaving `isDefault` out keeps it as it was;
- deleting the default makes the first remaining address the default.

A `PUT` replaces the whole address. At most **10** addresses.

| Status | When |
|---|---|
| `201` / `200` | Added / replaced (`data` = the address); `DELETE` answers `message: "Address deleted"` |
| `400 VALIDATION_ERROR` | A field: see `details.fields` |
| `404 NOT_FOUND` | No such address among mine |
| `409 CLIENT_ADDRESS_LIMIT_REACHED` | Already 10 addresses |

---

## Admin

Creating a client takes only `account` (the sign-up fields, with an initial `password`):

```json
{ "account": { "email": "karim@example.com", "password": "an initial password", "firstName": "Karim", "lastName": "Idrissi" } }
```

An admin sees a client's addresses but does not change them. Closing removes them (D-38).
