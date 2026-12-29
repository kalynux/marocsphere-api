# The audit log

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P3.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Every successful change made by staff through admin-dash is written down: who, what, on which record, when. So is each
reading of a reported message or its conversation ([report-cases.md](report-cases.md)).
Refused and failed calls are not. Nothing is ever deleted from it.

**Screens that need it:** audit log page, "history" of a staff member or a record.

## The flow

1. The page opens → [`GET /api/admin/audit`](#get-apiadminaudit) → newest first.
2. Filters: one staff member (`actorUserId`), one record (`targetId`), a period.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/audit`](#get-apiadminaudit) | The entries, newest first. |

### `GET /api/admin/audit`

The entries, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `AUDIT_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `actorUserId` | string | no | none | an account id | What one member did |
| `targetId` | string | no | none | an id | What was done to one record: the `{id}` of the route |
| `from` | string (UTC time) | no | none | for example `2026-12-01T00:00:00Z` | From then |
| `to` | string (UTC time) | no | none | for example `2027-01-01T00:00:00Z` | Until then |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/audit?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | Its id |
| `data[].at` | string (UTC time) | no | When |
| `data[].actor` | object | no | Who did it |
| `data[].actor.id` | string | no | Their account id |
| `data[].actor.role` | string | no | Their role then. One of `CLIENT`, `ARTISAN`, `GUIDE`, `DMC`, `SUPPORT`, `ADMIN`, `ADMIN_DATA`, `SUPER_ADMIN`, `DEVELOPER` |
| `data[].actor.firstName` | string | yes | First name; `null` once the account is closed |
| `data[].actor.lastName` | string | yes | Last name; `null` once the account is closed |
| `data[].actor.email` | string | yes | Email address |
| `data[].method` | string | no | HTTP method; `GET` only for the reading of a reported message |
| `data[].route` | string | no | The route, for example `/api/admin/staff/{id}/suspend` |
| `data[].targetId` | string | yes | The `{id}` of the route, when it has one |
| `data[].pathVariables` | object | no | The values in the route's path |
| `data[].permissions` | string array | no | The permissions that were used |
| `data[].status` | integer | no | HTTP status answered |
| `data[].requestId` | string | yes | The request's id |
| `data[].details` | object | yes | More, for some actions: a permission change (`before`, `after`), a staff creation (`createdUserId`, `role`), a decision about a report (`reportCase`: `itemType`, `itemId`, `action`) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449730a1b2a0d4b9fe93",
      "at": "2026-12-25T10:25:27.571Z",
      "actor": {
        "id": "5eed0001000000000000000d",
        "role": "SUPER_ADMIN",
        "firstName": "Nadia",
        "lastName": "Superadmin",
        "email": "superadmin@example.com"
      },
      "method": "PUT",
      "route": "/api/admin/staff/{id}/permissions",
      "targetId": "6b2e449730a1b2a0d4b9fe90",
      "pathVariables": { "id": "6b2e449730a1b2a0d4b9fe90" },
      "permissions": ["PERMISSIONS_MANAGE"],
      "status": 200,
      "requestId": "f5fe6883-ad4f-46f4-9f25-5c26b8aa38ec",
      "details": {
        "before": { "grants": [], "revocations": [] },
        "after": { "grants": ["DATA_STAFF_VIEW", "DATA_STAFF_EDIT"], "revocations": ["ACCOUNTS_CLOSE"] }
      }
    }
  ],
  "meta": { "total": 47, "page": 1, "limit": 1, "pages": 47 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A filter or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`; newest first.

## What the frontend must build

- **Screens:** the list with its filters and the `details` of an entry.
- **States:** loading, empty, error (with a retry), success; no entry.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one sentence per `method` and `route` (show both as they are when unknown). Suggested names: `AUDIT.ERROR.<CODE>` and `AUDIT.<KEY>`.
- **Rules to respect:** an actor whose account was closed has no name: show the role.

## What changed for existing screens

Since P3.4 (2026-12-29), the log also holds entries with the method `GET`: someone read a reported message
(`/api/admin/report-cases/{id}`) or its conversation (`/api/admin/report-cases/{id}/messages`). They need a sentence each. Nothing breaks.
