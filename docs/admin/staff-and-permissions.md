# Staff and permissions

> For: admin-dash (staff). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P3.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Each staff role has a level with default permissions; a `SUPER_ADMIN` can give or take some for one person.
admin-dash asks which permissions the signed-in person holds, and shows only what they allow. The server
checks every call anyway. This document also covers the accounts of the other staff.

**Screens that need it:** app start-up, staff list, one staff member, permission page.

## The flow

1. After the sign-in → [`GET /api/account/permissions`](#get-apiaccountpermissions) → the menus and buttons to show. Ask again after any `403`.
2. The staff list → [`GET /api/admin/staff`](#get-apiadminstaff) → one member → [`GET /api/admin/staff/{id}`](#get-apiadminstaffid).
3. A new member → [`POST /api/admin/staff`](#post-apiadminstaff) with a first password. Support agents are created in [support-agents.md](support-agents.md).
4. Their permissions → [`GET /api/admin/staff/{id}/permissions`](#get-apiadminstaffidpermissions) → change some → [`PUT /api/admin/staff/{id}/permissions`](#put-apiadminstaffidpermissions) with the **whole** wanted lists → applied from their next request.
5. They leave → [`POST /api/admin/staff/{id}/suspend`](#post-apiadminstaffidsuspend) or [`DELETE /api/admin/staff/{id}`](#delete-apiadminstaffid).

## Levels

| Level | Role | Who |
|---|---|---|
| 0 | `DEVELOPER` | Maintains the platform; can do everything; never created or changed here |
| 1 | `SUPER_ADMIN` | The owner and people trusted as much |
| 2 | `ADMIN` | Runs operations |
| none | `ADMIN_DATA` | Analyst, read only; counts as between levels 2 and 3 |
| 3 | `SUPPORT` | Answers people |

## Who may do what

| On an account of role | See | Create, change | Suspend, reactivate | Close |
|---|---|---|---|---|
| `SUPPORT` | `SUPPORT_STAFF_VIEW` | `SUPPORT_STAFF_EDIT` (created in [support-agents.md](support-agents.md)) | `SUPPORT_STAFF_SUSPEND` | `SUPPORT_STAFF_CLOSE` |
| `ADMIN_DATA` | `DATA_STAFF_VIEW` | `DATA_STAFF_EDIT` | `DATA_STAFF_SUSPEND` | `DATA_STAFF_CLOSE` |
| `ADMIN` | `ADMIN_STAFF_VIEW` | `ADMIN_STAFF_EDIT` | `ADMIN_STAFF_SUSPEND` | `ADMIN_STAFF_CLOSE` |
| `SUPER_ADMIN` | `SUPER_ADMIN_STAFF_VIEW` | `SUPER_ADMIN_STAFF_CREATE` to create, `SUPER_ADMIN_STAFF_MANAGE` to change | `SUPER_ADMIN_STAFF_MANAGE` | `SUPER_ADMIN_STAFF_MANAGE` |
| `DEVELOPER` | `DEVELOPER_STAFF_VIEW` | nobody | nobody | nobody |

Two rules hold whatever the permissions:

- **never on yourself**: your own name, phone and password are in
  [sign-in-and-account.md](sign-in-and-account.md);
- **only downward**: you must be of a higher level than the person. A `SUPER_ADMIN` may create another one,
  but not change them afterwards.

## Every permission

"From level" is the lowest level that has it by default; the levels above have it too. "Can be given to" is
the lowest level it may be given to. `ADMIN_DATA` can only ever hold permissions that change nothing.

| Permission | What it allows | From level | `ADMIN_DATA` | Can be given to |
|---|---|---|---|---|
| `ACCOUNTS_VIEW` | See clients, artisans, guides, DMCs | `SUPPORT` | yes | `SUPPORT` |
| `ACCOUNTS_EDIT` | Create and change them, send mails to their address again, confirm it by hand ([email-delivery.md](email-delivery.md)) | `SUPPORT` | no | `SUPPORT` |
| `ACCOUNTS_SUSPEND` | Suspend and reactivate them | `SUPPORT` | no | `SUPPORT` |
| `ACCOUNTS_CLOSE` | Close them for good | `ADMIN` | no | `SUPPORT` |
| `GUIDES_CERTIFY` | Change a guide's certification | `ADMIN` | no | `SUPPORT` |
| `SUPPORT_STAFF_VIEW` | See support agents | `SUPPORT` | yes | `SUPPORT` |
| `SUPPORT_STAFF_EDIT` | Create and change them, send mails to their address again | `ADMIN` | no | `ADMIN` |
| `SUPPORT_STAFF_SUSPEND` | Suspend and reactivate them | `ADMIN` | no | `ADMIN` |
| `SUPPORT_STAFF_CLOSE` | Close them | `ADMIN` | no | `ADMIN` |
| `DATA_STAFF_VIEW` | See `ADMIN_DATA` accounts | `SUPER_ADMIN` | no | `ADMIN` |
| `DATA_STAFF_EDIT` | Create and change them, send mails to their address again | `SUPER_ADMIN` | no | `ADMIN` |
| `DATA_STAFF_SUSPEND` | Suspend and reactivate them | `SUPER_ADMIN` | no | `ADMIN` |
| `DATA_STAFF_CLOSE` | Close them | `SUPER_ADMIN` | no | `ADMIN` |
| `ADMIN_STAFF_VIEW` | See `ADMIN` accounts | `ADMIN` | no | `ADMIN` |
| `ADMIN_STAFF_EDIT` | Create and change them, send mails to their address again | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `ADMIN_STAFF_SUSPEND` | Suspend and reactivate them | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `ADMIN_STAFF_CLOSE` | Close them | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `SUPER_ADMIN_STAFF_VIEW` | See `SUPER_ADMIN` accounts | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `SUPER_ADMIN_STAFF_CREATE` | Create one | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `SUPER_ADMIN_STAFF_MANAGE` | Change, suspend, reactivate, close one, send mails to their address again | `DEVELOPER` | no | `DEVELOPER` |
| `DEVELOPER_STAFF_VIEW` | See `DEVELOPER` accounts | `DEVELOPER` | no | `DEVELOPER` |
| `PERMISSIONS_VIEW` | See someone else's permissions | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `PERMISSIONS_MANAGE` | Change them | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `AUDIT_VIEW` | Read the audit log | `SUPER_ADMIN` | no | `SUPER_ADMIN` |
| `BOOKINGS_VIEW` | See bookings | `SUPPORT` | yes | `SUPPORT` |
| `BOOKINGS_CANCEL` | Cancel a booking | `ADMIN` | no | `SUPPORT` |
| `REVIEWS_VIEW` | See reviews | `SUPPORT` | yes | `SUPPORT` |
| `REVIEWS_MODERATE` | Hide and show a review | `SUPPORT` | no | `SUPPORT` |
| `COMMUNITY_VIEW` | See the travellers' posts and the interest groups ([community-management.md](community-management.md)) | `SUPPORT` | yes | `SUPPORT` |
| `COMMUNITY_MODERATE` | Hide a post or a [travel group](travel-groups.md), show it again, invite or take out a traveller | `SUPPORT` | no | `SUPPORT` |
| `CATALOG_VIEW` | See products and experiences | `SUPPORT` | yes | `SUPPORT` |
| `CATALOG_MODERATE` | Hide a product or an experience, show it again | `ADMIN` | no | `SUPPORT` |
| `REPORTS_VIEW` | See what people reported ([report-cases.md](report-cases.md)) | `SUPPORT` | yes | `SUPPORT` |
| `REPORTS_HANDLE` | Decide about it: dismiss, hide, suspend | `SUPPORT` | no | `SUPPORT` |
| `REPORTED_CONVERSATIONS_VIEW` | Read the conversation of a reported message | `SUPPORT` | no | `SUPPORT` |
| `ORDERS_VIEW` | See orders and parcels | `SUPPORT` | yes | `SUPPORT` |
| `ORDERS_CANCEL` | Cancel an order | `ADMIN` | no | `SUPPORT` |
| `SHIPMENTS_MANAGE` | Ask the carrier for news of a parcel | `SUPPORT` | no | `SUPPORT` |
| `PLATFORM_REVIEWS_MODERATE` | See, approve, refuse, delete reviews of MarocSphere | `ADMIN` | no | `SUPPORT` |
| `PAYMENTS_VIEW` | See payments | `ADMIN` | yes | `SUPPORT` |
| `BOOKINGS_REFUND` | Refund a closed booking | `ADMIN` | no | `SUPPORT` |
| `ORDERS_REFUND` | Refund a damaged or lost parcel | `ADMIN` | no | `SUPPORT` |
| `EARNINGS_VIEW` | See earnings and what is due | `ADMIN` | yes | `SUPPORT` |
| `PAYOUTS_VIEW` | See payouts, bank details masked | `ADMIN` | yes | `SUPPORT` |
| `PAYOUTS_MANAGE` | Make payouts, see bank details in full | `SUPER_ADMIN` | no | `ADMIN` |
| `LANDMARKS_VIEW` | See landmarks in admin-dash | `SUPPORT` | yes | `SUPPORT` |
| `LANDMARKS_EDIT` | Create, change, delete them | `ADMIN` | no | `SUPPORT` |
| `LANDMARKS_IMPORT` | Import them from a file | `ADMIN` | no | `SUPPORT` |
| `COOPERATIVES_VIEW` | See cooperatives in admin-dash | `SUPPORT` | yes | `SUPPORT` |
| `COOPERATIVES_EDIT` | Create, rename, merge, delete them | `ADMIN` | no | `SUPPORT` |
| `COMMUNITY_GROUPS_EDIT` | Create, change, archive the interest groups | `ADMIN` | no | `SUPPORT` |
| `STATS_VIEW` | See the statistics, **the platform's money included** ([statistics.md](statistics.md)) | `ADMIN` | yes | `SUPPORT` |
| `PRICING_VIEW` | See the price predictions | `ADMIN` | yes | `SUPPORT` |

## A staff member

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The account's id |
| `role` | string | no | Role. One of `CLIENT`, `ARTISAN`, `GUIDE`, `DMC`, `SUPPORT`, `ADMIN`, `ADMIN_DATA`, `SUPER_ADMIN`, `DEVELOPER` |
| `level` | integer | yes | `0` to `3`; `null` for `ADMIN_DATA` |
| `account` | object | no | The person |
| `account.userId` | string | no | The account's id (not the profile's) |
| `account.email` | string | no | Email address; replaced by a placeholder once the account is closed |
| `account.emailVerifiedAt` | string (UTC time) | yes | Since when this address is confirmed: a staff address is, from the creation of the account |
| `account.firstName` | string | yes | First name; `null` once the account is closed |
| `account.lastName` | string | yes | Last name; `null` once the account is closed |
| `account.phone` | string | yes | Phone number |
| `account.nationality` | string | yes | Nationality |
| `account.preferredLanguage` | string | yes | Language tag |
| `account.status` | string | no | `ENABLED`, `SUSPENDED` or `CLOSED` |
| `account.suspendedAt` | string (UTC time) | yes | When it was suspended; `null` when it is not |
| `account.suspendedReason` | string | yes | The reason staff gave |
| `account.emailUndeliverableAt` | string (UTC time) | yes | Since when no mail is sent to this address, because the mail server said it does not exist; `null` when mails are sent ([email-delivery.md](email-delivery.md)) |
| `account.emailUndeliverableReason` | string | yes | `ADDRESS_REFUSED` when the line above has a time, otherwise `null` |
| `account.lastLoginAt` | string (UTC time) | yes | Last sign-in |
| `account.createdAt` | string (UTC time) | no | When the account was created |

```json
{
  "id": "6b2e449730a1b2a0d4b9fe90",
  "role": "ADMIN",
  "level": 2,
  "account": {
    "userId": "6b2e449730a1b2a0d4b9fe90",
    "email": "mehdi.lahlou@example.com",
    "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
    "firstName": "Mehdi",
    "lastName": "Lahlou",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-25T10:25:27.343Z"
  }
}
```

## A permission matrix

The example is cut to 3 permissions; the answer always holds all of them.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `member` | object | no | The staff member ([a staff member](#a-staff-member)) |
| `editable` | boolean | no | Whether you may change this matrix |
| `permissions[]` | array of objects | no | Every permission, in a fixed order |
| `permissions[].code` | string | no | The permission |
| `permissions[].group` | string | no | Its group, for headings |
| `permissions[].write` | boolean | no | Whether it changes something |
| `permissions[].byDefault` | boolean | no | The level has it |
| `permissions[].granted` | boolean | no | Given to this person beyond the level |
| `permissions[].revoked` | boolean | no | Taken away from this person |
| `permissions[].effective` | boolean | no | Whether they hold it now |
| `permissions[].grantable` | boolean | no | Whether it may be given to this level |

```json
{
  "member": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "account": {
      "userId": "6b2e449730a1b2a0d4b9fe90",
      "email": "mehdi.lahlou@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
      "firstName": "Mehdi",
      "lastName": "Lahlou",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:27.343Z"
    }
  },
  "editable": true,
  "permissions": [
    {
      "code": "ACCOUNTS_VIEW",
      "group": "ACCOUNTS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ACCOUNTS_EDIT",
      "group": "ACCOUNTS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ACCOUNTS_SUSPEND",
      "group": "ACCOUNTS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ACCOUNTS_CLOSE",
      "group": "ACCOUNTS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": true,
      "effective": false,
      "grantable": true
    },
    {
      "code": "GUIDES_CERTIFY",
      "group": "ACCOUNTS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "SUPPORT_STAFF_VIEW",
      "group": "STAFF",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "SUPPORT_STAFF_EDIT",
      "group": "STAFF",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "SUPPORT_STAFF_SUSPEND",
      "group": "STAFF",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "SUPPORT_STAFF_CLOSE",
      "group": "STAFF",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "DATA_STAFF_VIEW",
      "group": "STAFF",
      "write": false,
      "byDefault": false,
      "granted": true,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "DATA_STAFF_EDIT",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": true,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "DATA_STAFF_SUSPEND",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": true
    },
    {
      "code": "DATA_STAFF_CLOSE",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": true
    },
    {
      "code": "ADMIN_STAFF_VIEW",
      "group": "STAFF",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ADMIN_STAFF_EDIT",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "ADMIN_STAFF_SUSPEND",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "ADMIN_STAFF_CLOSE",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "SUPER_ADMIN_STAFF_VIEW",
      "group": "STAFF",
      "write": false,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "SUPER_ADMIN_STAFF_CREATE",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "SUPER_ADMIN_STAFF_MANAGE",
      "group": "STAFF",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "DEVELOPER_STAFF_VIEW",
      "group": "STAFF",
      "write": false,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "PERMISSIONS_VIEW",
      "group": "GOVERNANCE",
      "write": false,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "PERMISSIONS_MANAGE",
      "group": "GOVERNANCE",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "AUDIT_VIEW",
      "group": "GOVERNANCE",
      "write": false,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": false
    },
    {
      "code": "BOOKINGS_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "BOOKINGS_CANCEL",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "REVIEWS_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "REVIEWS_MODERATE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "REPORTS_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "REPORTS_HANDLE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "REPORTED_CONVERSATIONS_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "COMMUNITY_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "COMMUNITY_MODERATE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "CATALOG_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "CATALOG_MODERATE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ORDERS_VIEW",
      "group": "OPERATIONS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ORDERS_CANCEL",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "SHIPMENTS_MANAGE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "PLATFORM_REVIEWS_MODERATE",
      "group": "OPERATIONS",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "PAYMENTS_VIEW",
      "group": "FINANCE",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "BOOKINGS_REFUND",
      "group": "FINANCE",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "ORDERS_REFUND",
      "group": "FINANCE",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "EARNINGS_VIEW",
      "group": "FINANCE",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "PAYOUTS_VIEW",
      "group": "FINANCE",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "PAYOUTS_MANAGE",
      "group": "FINANCE",
      "write": true,
      "byDefault": false,
      "granted": false,
      "revoked": false,
      "effective": false,
      "grantable": true
    },
    {
      "code": "LANDMARKS_VIEW",
      "group": "CONTENT",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "LANDMARKS_EDIT",
      "group": "CONTENT",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "LANDMARKS_IMPORT",
      "group": "CONTENT",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "COOPERATIVES_VIEW",
      "group": "CONTENT",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "COOPERATIVES_EDIT",
      "group": "CONTENT",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "COMMUNITY_GROUPS_EDIT",
      "group": "CONTENT",
      "write": true,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "STATS_VIEW",
      "group": "ANALYTICS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    },
    {
      "code": "PRICING_VIEW",
      "group": "ANALYTICS",
      "write": false,
      "byDefault": true,
      "granted": false,
      "revoked": false,
      "effective": true,
      "grantable": true
    }
  ]
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/account/permissions`](#get-apiaccountpermissions) | What the signed-in person may do. |
| [`GET /api/admin/staff`](#get-apiadminstaff) | The staff, newest first: without `role`, every role you may see. |
| [`GET /api/admin/staff/{id}`](#get-apiadminstaffid) | One staff member. |
| [`POST /api/admin/staff`](#post-apiadminstaff) | Creates a `SUPER_ADMIN`, an `ADMIN` or an `ADMIN_DATA`. |
| [`PUT /api/admin/staff/{id}`](#put-apiadminstaffid) | Changes the person's identity. |
| [`POST /api/admin/staff/{id}/suspend`](#post-apiadminstaffidsuspend) | Suspends a staff member. |
| [`POST /api/admin/staff/{id}/reactivate`](#post-apiadminstaffidreactivate) | Lifts the suspension. |
| [`DELETE /api/admin/staff/{id}`](#delete-apiadminstaffid) | Closes the account and removes what identifies the person. |
| [`GET /api/admin/staff/{id}/permissions`](#get-apiadminstaffidpermissions) | What one member may do, permission by permission. |
| [`PUT /api/admin/staff/{id}/permissions`](#put-apiadminstaffidpermissions) | Replaces what was given to and taken from one member. |

### `GET /api/account/permissions`

What the signed-in person may do.

| | |
|---|---|
| Who may call it | Anyone signed in; someone who is not staff gets an empty list |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/account/permissions HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.role` | string | no | Your role. One of `CLIENT`, `ARTISAN`, `GUIDE`, `DMC`, `SUPPORT`, `ADMIN`, `ADMIN_DATA`, `SUPER_ADMIN`, `DEVELOPER` |
| `data.level` | integer | yes | `0` to `3`; `null` for `ADMIN_DATA` and people who are not staff |
| `data.staff` | boolean | no | Whether the account is staff |
| `data.permissions` | string array | no | Every permission you hold now. One of `ACCOUNTS_VIEW`, `ACCOUNTS_EDIT`, `ACCOUNTS_SUSPEND`, `ACCOUNTS_CLOSE`, `GUIDES_CERTIFY`, `SUPPORT_STAFF_VIEW`, `SUPPORT_STAFF_EDIT`, `SUPPORT_STAFF_SUSPEND`, `SUPPORT_STAFF_CLOSE`, `DATA_STAFF_VIEW`, `DATA_STAFF_EDIT`, `DATA_STAFF_SUSPEND`, `DATA_STAFF_CLOSE`, `ADMIN_STAFF_VIEW`, `ADMIN_STAFF_EDIT`, `ADMIN_STAFF_SUSPEND`, `ADMIN_STAFF_CLOSE`, `SUPER_ADMIN_STAFF_VIEW`, `SUPER_ADMIN_STAFF_CREATE`, `SUPER_ADMIN_STAFF_MANAGE`, `DEVELOPER_STAFF_VIEW`, `PERMISSIONS_VIEW`, `PERMISSIONS_MANAGE`, `AUDIT_VIEW`, `BOOKINGS_VIEW`, `BOOKINGS_CANCEL`, `REVIEWS_VIEW`, `REVIEWS_MODERATE`, `REPORTS_VIEW`, `REPORTS_HANDLE`, `REPORTED_CONVERSATIONS_VIEW`, `COMMUNITY_VIEW`, `COMMUNITY_MODERATE`, `CATALOG_VIEW`, `CATALOG_MODERATE`, `ORDERS_VIEW`, `ORDERS_CANCEL`, `SHIPMENTS_MANAGE`, `PLATFORM_REVIEWS_MODERATE`, `PAYMENTS_VIEW`, `BOOKINGS_REFUND`, `ORDERS_REFUND`, `EARNINGS_VIEW`, `PAYOUTS_VIEW`, `PAYOUTS_MANAGE`, `LANDMARKS_VIEW`, `LANDMARKS_EDIT`, `LANDMARKS_IMPORT`, `COOPERATIVES_VIEW`, `COOPERATIVES_EDIT`, `COMMUNITY_GROUPS_EDIT`, `STATS_VIEW`, `PRICING_VIEW` |

```json
{
  "success": true,
  "data": {
    "role": "SUPPORT",
    "level": 3,
    "staff": true,
    "permissions": [
      "ACCOUNTS_VIEW", "ACCOUNTS_EDIT", "ACCOUNTS_SUSPEND", "SUPPORT_STAFF_VIEW", "BOOKINGS_VIEW",
      "REVIEWS_VIEW", "REVIEWS_MODERATE", "REPORTS_VIEW", "REPORTS_HANDLE",
      "REPORTED_CONVERSATIONS_VIEW", "COMMUNITY_VIEW", "COMMUNITY_MODERATE", "CATALOG_VIEW", "ORDERS_VIEW", "SHIPMENTS_MANAGE",
      "LANDMARKS_VIEW", "COOPERATIVES_VIEW"
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |

**Paging and sorting:** not a list.

### `GET /api/admin/staff`

The staff, newest first: without `role`, every role you may see.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `role` | string (one of) | no | none | `DEVELOPER`, `SUPER_ADMIN`, `ADMIN`, `ADMIN_DATA`, `SUPPORT` | One role |
| `status` | string (one of) | no | every account that is not closed | `ENABLED`, `SUSPENDED`, `CLOSED` | One status |
| `q` | string | no | none | matched as typed, without case | Text in the email, first name or last name |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/staff?role=ADMIN&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a staff member](#a-staff-member) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e449730a1b2a0d4b9fe90",
      "role": "ADMIN",
      "level": 2,
      "account": {
        "userId": "6b2e449730a1b2a0d4b9fe90",
        "email": "mehdi.lahlou@example.com",
        "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
        "firstName": "Mehdi",
        "lastName": "Lahlou",
        "phone": "+212 600 000 031",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:27.343Z"
      }
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `role` is not a staff role, or the paging is out of range | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | You may not see this role, or no staff at all | Hide the page |

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `GET /api/admin/staff/{id}`

One staff member.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)); always your own |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Example request**

```http
GET /api/admin/staff/6b2e449730a1b2a0d4b9fe90 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a staff member](#a-staff-member) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission`), it is your own account, or the person is not below your level | "You cannot do this"; read your permissions again |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/staff`

Creates a `SUPER_ADMIN`, an `ADMIN` or an `ADMIN_DATA`.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person can sign in with this password at once |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `role` | string | yes | `SUPER_ADMIN`, `ADMIN`, `ADMIN_DATA` | — | The level |
| `account` | object | yes | — | — | The person |
| `account.email` | string | yes | not blank, a valid address, ≤ 254 characters | — | The sign-in email. Upper and lower case are the same |
| `account.password` | string | yes | 8 to 72 characters; for these accounts at least 12, and at most 72 bytes | — | The first password: staff choose it and pass it on |
| `account.firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `account.lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `account.phone` | string | no | ≤ 30 characters | none | Phone number |
| `account.nationality` | string | no | ≤ 80 characters | none | Nationality |
| `account.preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |

**Example request**

```http
POST /api/admin/staff HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "role": "ADMIN",
  "account": {
    "email": "mehdi.lahlou@example.com",
    "password": "a long staff password",
    "firstName": "Mehdi",
    "lastName": "Lahlou",
    "phone": "+212 600 000 031",
    "nationality": "MA",
    "preferredLanguage": "fr"
  }
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a staff member](#a-staff-member) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong, the password is too short, or `role` cannot be created here | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | You may not create this role: `details.permission` | Offer only the roles you may create |
| 409 | `AUTH_EMAIL_TAKEN` | An account already uses this email | Under the email |

**Paging and sorting:** not a list.

### `PUT /api/admin/staff/{id}`

Changes the person's identity. It replaces all of it: a field left out is cleared.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None. The email, role and password cannot be changed here |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `firstName` | string | yes | not blank, ≤ 80 characters | — | First name |
| `lastName` | string | yes | not blank, ≤ 80 characters | — | Last name |
| `phone` | string | no | ≤ 30 characters | none | Phone number |
| `nationality` | string | no | ≤ 80 characters | none | Nationality |
| `preferredLanguage` | string | no | a tag like `fr`, `ar` or `en-GB` | `fr` | Language of the person |

**Example request**

```http
PUT /api/admin/staff/6b2e449730a1b2a0d4b9fe90 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "firstName": "Mehdi",
  "lastName": "Lahlou",
  "phone": "+212 600 000 032",
  "nationality": "MA",
  "preferredLanguage": "fr"
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a staff member](#a-staff-member) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "account": {
      "userId": "6b2e449730a1b2a0d4b9fe90",
      "email": "mehdi.lahlou@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
      "firstName": "Mehdi",
      "lastName": "Lahlou",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:27.343Z"
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission`), it is your own account, or the person is not below your level | "You cannot do this"; read your permissions again |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/staff/{id}/suspend`

Suspends a staff member.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end at once, and they cannot sign in |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why, for the staff only |

**Example request**

```http
POST /api/admin/staff/6b2e449730a1b2a0d4b9fe90/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Congé." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a staff member](#a-staff-member) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "account": {
      "userId": "6b2e449730a1b2a0d4b9fe90",
      "email": "mehdi.lahlou@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
      "firstName": "Mehdi",
      "lastName": "Lahlou",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "SUSPENDED",
      "suspendedAt": "2026-12-25T10:25:27.669Z",
      "suspendedReason": "Congé.",
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:27.343Z"
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission`), it is your own account, or the person is not below your level | "You cannot do this"; read your permissions again |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

Example, `403 AUTH_FORBIDDEN`:

```json
{
  "success": false,
  "requestId": "f370c045-3deb-45f8-b493-894432aaaf0c",
  "error": {
    "code": "AUTH_FORBIDDEN",
    "message": "Not on your own account: your profile and password are under /api/account",
    "statusCode": 403
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/staff/{id}/reactivate`

Lifts the suspension.

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | They can sign in again |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Body:** none.

**Example request**

```http
POST /api/admin/staff/6b2e449730a1b2a0d4b9fe90/reactivate HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a staff member](#a-staff-member) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e449730a1b2a0d4b9fe90",
    "role": "ADMIN",
    "level": 2,
    "account": {
      "userId": "6b2e449730a1b2a0d4b9fe90",
      "email": "mehdi.lahlou@example.com",
      "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
      "firstName": "Mehdi",
      "lastName": "Lahlou",
      "phone": "+212 600 000 032",
      "nationality": "MA",
      "preferredLanguage": "fr",
      "status": "ENABLED",
      "suspendedAt": null,
      "suspendedReason": null,
      "emailUndeliverableAt": null,
      "emailUndeliverableReason": null,
      "lastLoginAt": null,
      "createdAt": "2026-12-25T10:25:27.343Z"
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission`), it is your own account, or the person is not below your level | "You cannot do this"; read your permissions again |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

### `DELETE /api/admin/staff/{id}`

Closes the account and removes what identifies the person. **It cannot be undone.**

| | |
|---|---|
| Who may call it | Staff, by the target's role (see [who may do what](#who-may-do-what)) |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Their sessions end; the audit log keeps their actions without their name |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Example request**

```http
DELETE /api/admin/staff/6b2e449730a1b2a0d4b9fe90 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Account closed"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Account closed" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission`), it is your own account, or the person is not below your level | "You cannot do this"; read your permissions again |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

### `GET /api/admin/staff/{id}/permissions`

What one member may do, permission by permission.

| | |
|---|---|
| Who may call it | Staff with the permission `PERMISSIONS_VIEW`, for someone of their level or below; always your own |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Example request**

```http
GET /api/admin/staff/6b2e449730a1b2a0d4b9fe90/permissions HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a permission matrix](#a-permission-matrix) |

```json
{
  "success": true,
  "data": {
    "member": {
      "id": "6b2e449730a1b2a0d4b9fe90",
      "role": "ADMIN",
      "level": 2,
      "account": {
        "userId": "6b2e449730a1b2a0d4b9fe90",
        "email": "mehdi.lahlou@example.com",
        "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
        "firstName": "Mehdi",
        "lastName": "Lahlou",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:27.343Z"
      }
    },
    "editable": true,
    "permissions": [
      {
        "code": "ACCOUNTS_VIEW",
        "group": "ACCOUNTS",
        "write": false,
        "byDefault": true,
        "granted": false,
        "revoked": false,
        "effective": true,
        "grantable": true
      },
      {
        "code": "ACCOUNTS_EDIT",
        "group": "ACCOUNTS",
        "write": true,
        "byDefault": true,
        "granted": false,
        "revoked": false,
        "effective": true,
        "grantable": true
      }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing, or the person is above your level | "You cannot do this" |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

### `PUT /api/admin/staff/{id}/permissions`

Replaces what was given to and taken from one member. Two empty lists bring back the level's defaults.

| | |
|---|---|
| Who may call it | Staff with the permission `PERMISSIONS_MANAGE`, for someone below their level |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Applies from the person's next request, without signing in again |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account** id (`data.id`) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `grants` | string array | no | ≤ 100 entries | none | Permissions given beyond the level's defaults: the whole wanted list |
| `revocations` | string array | no | ≤ 100 entries | none | Defaults taken away: the whole wanted list |

**Example request**

```http
PUT /api/admin/staff/6b2e449730a1b2a0d4b9fe90/permissions HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "grants": ["DATA_STAFF_VIEW", "DATA_STAFF_EDIT"],
  "revocations": ["ACCOUNTS_CLOSE"]
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a permission matrix](#a-permission-matrix) |

```json
{
  "success": true,
  "data": {
    "member": {
      "id": "6b2e449730a1b2a0d4b9fe90",
      "role": "ADMIN",
      "level": 2,
      "account": {
        "userId": "6b2e449730a1b2a0d4b9fe90",
        "email": "mehdi.lahlou@example.com",
        "emailVerifiedAt": "2026-12-25T10:25:27.343Z",
        "firstName": "Mehdi",
        "lastName": "Lahlou",
        "phone": "+212 600 000 032",
        "nationality": "MA",
        "preferredLanguage": "fr",
        "status": "ENABLED",
        "suspendedAt": null,
        "suspendedReason": null,
        "emailUndeliverableAt": null,
        "emailUndeliverableReason": null,
        "lastLoginAt": null,
        "createdAt": "2026-12-25T10:25:27.343Z"
      }
    },
    "editable": true,
    "permissions": [
      {
        "code": "ACCOUNTS_VIEW",
        "group": "ACCOUNTS",
        "write": false,
        "byDefault": true,
        "granted": false,
        "revoked": false,
        "effective": true,
        "grantable": true
      },
      {
        "code": "ACCOUNTS_EDIT",
        "group": "ACCOUNTS",
        "write": true,
        "byDefault": true,
        "granted": false,
        "revoked": false,
        "effective": true,
        "grantable": true
      }
    ]
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A code is not a permission, cannot be given to this level, or is in both lists: `details.fields["grants[0]"]` | Show it beside the permission |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | `PERMISSIONS_MANAGE` is missing, the person is not below you, or you give a permission you do not hold (`details.permission`) | "You can only give what you hold" |
| 404 | `NOT_FOUND` | No staff account with this id, or it is closed | "Not found", back to the list |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the staff list and form, the permission page by `group`.
- **States:** loading, empty, error (with a retry), success; suspended, matrix you may only read (`editable` is `false`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`AUTH_EMAIL_TAKEN`), and the texts of the
  screens, including one text per permission, per group and per role. Suggested names: `STAFF.ERROR.<CODE>` and `STAFF.<KEY>`.
- **Rules to respect:** hide or disable what is not in the permission list, never by role; after a `403`, ask for the permissions again; send the whole lists when saving a matrix.

## What changed for existing screens

Since P1.1 (2026-12-26), the account has two more fields, `emailUndeliverableAt` and `emailUndeliverableReason`. Nothing breaks.

Since P1.9 (2026-12-26), there are two more permissions, `CATALOG_VIEW` and `CATALOG_MODERATE`: the matrix needs their
names in each language. What they open: [listing-moderation.md](listing-moderation.md).

Since P3.4 (2026-12-29), there are three more: `REPORTS_VIEW`, `REPORTS_HANDLE` and `REPORTED_CONVERSATIONS_VIEW`. The matrix
needs their names too. What they open: [report-cases.md](report-cases.md).

Since P6.1 (2026-12-30), there are three more: `COMMUNITY_VIEW`, `COMMUNITY_MODERATE` and `COMMUNITY_GROUPS_EDIT`. The matrix
needs their names too. What they open: [community-management.md](community-management.md).
