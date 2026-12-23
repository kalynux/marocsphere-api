# Staff: levels, permissions, audit log

Step 3.10 (D-64, D-65). Source: `modules/staff/`, `core/auth/Permission.java`. Shared rules
(envelope, paging, admin account management): [../README.md](../README.md). Who may do what:
**[../../docs/ADMIN-PERMISSIONS.md](../../docs/ADMIN-PERMISSIONS.md)**.

Staff are the accounts with a staff role: `DEVELOPER` (level 0), `SUPER_ADMIN` (1), `ADMIN` (2),
`SUPPORT` (3) and `ADMIN_DATA` (read only, counted between 2 and 3). This page covers the staff
accounts themselves, their permission matrices, the audit log, and how a dashboard learns what
the signed-in member may do.

## My permissions

| Endpoint | Who | What |
|---|---|---|
| `GET /api/account/permissions` | anyone signed in | The caller's role, level and effective permissions |

```json
{ "role": "ADMIN", "level": 2, "staff": true,
  "permissions": ["ACCOUNTS_VIEW", "ACCOUNTS_EDIT", "ACCOUNTS_CLOSE", "STATS_VIEW", "…"] }
```

`level` is `null` for ADMIN_DATA and for marketplace accounts, whose `permissions` is empty.
admin-dash calls it after login and after any `403`, and shows only what is in the list. The
server checks every call anyway: hiding a button is a convenience, not the protection.

## Staff accounts

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/staff?role=&status=&q=&page=&limit=` | the role's `*_STAFF_VIEW` | Staff, newest first |
| `GET /api/admin/staff/{id}` | the role's `*_STAFF_VIEW` (none for oneself) | One member |
| `POST /api/admin/staff` | `ADMIN_STAFF_EDIT`, `DATA_STAFF_EDIT` or `SUPER_ADMIN_STAFF_CREATE` | Create a SUPER_ADMIN, ADMIN or ADMIN_DATA |
| `PUT /api/admin/staff/{id}` | the role's `*_STAFF_EDIT` | Change the identity |
| `POST /api/admin/staff/{id}/suspend` | the role's `*_STAFF_SUSPEND` | Suspend, optional `{ "reason" }` |
| `POST /api/admin/staff/{id}/reactivate` | the role's `*_STAFF_SUSPEND` | Lift a suspension |
| `DELETE /api/admin/staff/{id}` | the role's `*_STAFF_CLOSE` | Close and anonymise |

"The role's" means the target's: `ADMIN_STAFF_*` for an ADMIN, `DATA_STAFF_*` for an ADMIN_DATA,
`SUPPORT_STAFF_*` for a SUPPORT, `SUPER_ADMIN_STAFF_VIEW` / `SUPER_ADMIN_STAFF_MANAGE` for a
SUPER_ADMIN, `DEVELOPER_STAFF_VIEW` for a DEVELOPER (who is never changed through the API).

- `{id}` is the **account** id (`data.id`, a `users` id): staff have no profile, except SUPPORT.
- Without `role`, the list covers every staff role the caller may view. `role` must be a staff
  role (`400` otherwise). Closed accounts appear only with `status=CLOSED`.
- Each entry: `{ "id", "role", "level", "account": {…} }`, `account` as in the
  [shared shape](../README.md#accounts-managed-by-an-admin).
- **Create** takes `{ "role": "ADMIN", "account": { "email", "password", "firstName", … } }`.
  The password is at least **12** characters. `SUPPORT` accounts are created at
  `/api/admin/support-agents` (they have a profile), `DEVELOPER` accounts only on the server
  (`admin create-developer`): both are a `400` here.
- **Update** takes the identity alone: `{ "firstName", "lastName", "phone", "nationality",
  "preferredLanguage" }`.

Besides the permission, two rules hold whatever the matrix says:

- **Never on oneself.** Editing, suspending or closing your own account here is a `403`: your
  name, phone and password go through `/api/account`.
- **Only downward.** The caller must be of a higher level than the target. A SUPER_ADMIN may
  *create* a SUPER_ADMIN, but not change one afterwards; only a DEVELOPER can.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `role` not creatable here, password too short, `role` filter not a staff role |
| `403 AUTH_FORBIDDEN` | Permission missing (`details.permission`), own account, or target not below the caller |
| `404 NOT_FOUND` | No staff account with this id (a marketplace account is not found here), or it is closed |
| `409 AUTH_EMAIL_TAKEN` | The email is in use |

## Permission matrices

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/staff/{id}/permissions` | `PERMISSIONS_VIEW` (none for oneself) | The member's matrix |
| `PUT /api/admin/staff/{id}/permissions` | `PERMISSIONS_MANAGE` | Replace their grants and revocations |

```json
{
  "member": { "id": "…", "role": "ADMIN", "level": 2, "account": { "…": "…" } },
  "editable": true,
  "permissions": [
    { "code": "ACCOUNTS_CLOSE", "group": "ACCOUNTS", "write": true, "byDefault": true,
      "granted": false, "revoked": true, "effective": false, "grantable": true },
    { "code": "DATA_STAFF_EDIT", "group": "STAFF", "write": true, "byDefault": false,
      "granted": true, "revoked": false, "effective": true, "grantable": true }
  ]
}
```

Every permission is listed, in a fixed order, grouped by `group` (`ACCOUNTS`, `STAFF`,
`GOVERNANCE`, `OPERATIONS`, `CONTENT`, `ANALYTICS`). `byDefault`: the member's level has it.
`granted` / `revoked`: changed for this member. `effective`: what they can do now. `grantable`:
it may be given to this level. `editable`: the caller may change this matrix. A member may see
the matrix of someone of their own level or below, never above.

**Replacing** takes the whole wanted state, not a change:

```json
{ "grants": ["DATA_STAFF_VIEW", "DATA_STAFF_EDIT"], "revocations": ["ACCOUNTS_CLOSE"] }
```

- A grant must be **grantable** to the member's level (`400`, `details.fields["grants[0]"]`) and
  **held by the caller** (`403`, `details.permission`). A grant of what the level has anyway is
  dropped.
- A revocation of what the level does not have is dropped. A code both granted and revoked, or
  not a permission at all, is a `400`.
- `{ "grants": [], "revocations": [] }` puts the member back to their level's defaults.
- Not on oneself, not on a DEVELOPER, not on one's own level or above (`403`).
- The change applies from the member's **next request**: no need to sign in again.

## Audit log

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/audit?actorUserId=&targetId=&from=&to=&page=&limit=` | `AUDIT_VIEW` | Newest first |

Every **successful** change made through `/api/admin/**` (any method but `GET`) is recorded,
whoever made it. Refused and failed calls are not.

```json
{
  "id": "…", "at": "2026-12-23T09:12:00Z",
  "actor": { "id": "…", "role": "SUPER_ADMIN", "firstName": "Nadia", "lastName": "Superadmin",
             "email": "…" },
  "method": "PUT", "route": "/api/admin/staff/{id}/permissions", "targetId": "…",
  "pathVariables": { "id": "…" }, "permissions": ["PERMISSIONS_MANAGE"], "status": 200,
  "requestId": "e80ddd18-…",
  "details": { "before": { "grants": [], "revocations": [] },
               "after": { "grants": ["DATA_STAFF_EDIT"], "revocations": [] } }
}
```

- `targetId`: the `{id}` of the route, when it has one. `actorUserId` and `targetId` filter on
  them; `from` / `to` are ISO-8601 instants.
- `details` is filled by the actions that need more than the route: a permission change (before
  and after), a staff creation (`createdUserId`, `role`). Other entries have `null`.
- `actor` names and email come from the account as it is now: once it is closed and anonymised the
  names are `null` and the email a `closed+…@closed.invalid` placeholder.
- Entries are never deleted.
