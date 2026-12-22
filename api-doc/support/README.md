# Support agents — admin

Step 3.7. Source: `modules/support/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md). What agents do: [../messaging/README.md](../messaging/README.md#support-for-the-agents).

A support agent signs in to admin-dash with role `SUPPORT` and answers the support
conversations. Only admins manage the accounts.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/admin/support-agents?status=&q=&page=&limit=` | ADMIN, ADMIN_DATA | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/support-agents/{id}` | ADMIN, ADMIN_DATA | One |
| `POST /api/admin/support-agents` | ADMIN | Create |
| `PUT /api/admin/support-agents/{id}` | ADMIN | Change |
| `POST /api/admin/support-agents/{id}/suspend` | ADMIN | Suspend |
| `POST /api/admin/support-agents/{id}/reactivate` | ADMIN | Lift a suspension |
| `DELETE /api/admin/support-agents/{id}` | ADMIN | Close and anonymise |

```json
{
  "account": { "email": "nadia@marocsphere.com", "password": "…", "firstName": "Nadia", "lastName": "Chraibi" },
  "profile": { "specialty": "Bookings and payments", "coverageArea": "Morocco" }
}
```

`account` as for the other kinds, with a first `password` (required). On `PUT`, the identity
fields only. `profile` is optional; `specialty` and `coverageArea` up to 120 characters each.

```json
{ "id": "…", "account": { "userId": "…", "email": "nadia@marocsphere.com", "…": "…" }, "specialty": "Bookings and payments", "coverageArea": "Morocco", "createdAt": "…" }
```

Suspending or closing an agent sends their open conversations back to the support queue, where
another agent can take them.
