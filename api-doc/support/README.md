# Support agents — admin

Step 3.7. Source: `modules/support/`. Shared rules (envelope, paging, admin account management):
[../README.md](../README.md). What agents do: [../messaging/README.md](../messaging/README.md#support-for-the-agents).

A support agent signs in to admin-dash with role `SUPPORT` and answers the support
conversations. This is the only way to create a SUPPORT account: ADMIN and above manage them,
and every agent can see the team (`SUPPORT_STAFF_VIEW`).

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/support-agents?status=&q=&page=&limit=` | `SUPPORT_STAFF_VIEW` | The list ([shared shape](../README.md#accounts-managed-by-an-admin)) |
| `GET /api/admin/support-agents/{id}` | `SUPPORT_STAFF_VIEW` | One |
| `POST /api/admin/support-agents` | `SUPPORT_STAFF_EDIT` | Create |
| `PUT /api/admin/support-agents/{id}` | `SUPPORT_STAFF_EDIT` | Change |
| `POST /api/admin/support-agents/{id}/suspend` | `SUPPORT_STAFF_SUSPEND` | Suspend |
| `POST /api/admin/support-agents/{id}/reactivate` | `SUPPORT_STAFF_SUSPEND` | Lift a suspension |
| `DELETE /api/admin/support-agents/{id}` | `SUPPORT_STAFF_CLOSE` | Close and anonymise |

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
