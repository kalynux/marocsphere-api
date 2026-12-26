# Addresses that receive no mail

> For: admin-dash (staff). Added 2026-12-26 (P1.1), last changed 2026-12-26 (P1.1).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

When MarocSphere sends a mail and the mail server answers that the address does not exist, the account is
**marked**: no mail is sent to that address any more, password and order mails included. Notifications
in the apps continue. Staff see the mark on the account's page, and can remove it once the problem is solved.

A full mailbox never marks an address: the mail is tried again for about a day. A mail server that is away
does not either: the mail waits for it, two days at most.
An address can also be wrong without being marked, when the failure is only reported later: no mark does
not prove that the mails arrive.

**Screens that need it:** the page of a client, artisan, guide, DMC, support agent or staff member (all
existing).

## The flow

1. The person opens an account → the app already receives `account.emailUndeliverableAt` and
   `account.emailUndeliverableReason` ([client-accounts.md](client-accounts.md),
   [artisan-accounts.md](artisan-accounts.md), [guide-accounts.md](guide-accounts.md),
   [dmc-accounts.md](dmc-accounts.md), [support-agents.md](support-agents.md),
   [staff-and-permissions.md](staff-and-permissions.md)).
2. `emailUndeliverableAt` is `null` → show nothing. Otherwise show a warning next to the address, with the date
   and the reason, and a button "Send mails again".
3. The button → the app calls
   [`DELETE /api/admin/accounts/{id}/email-undeliverable`](#delete-apiadminaccountsidemail-undeliverable)
   → the warning disappears. If the address still does not exist, the next mail marks it again.

## Endpoints

### `DELETE /api/admin/accounts/{id}/email-undeliverable`

Removes the mark: mails are sent to the address again. Mails that were due while the mark was there are not
sent later.

| | |
|---|---|
| Who may call it | Staff who may edit this account: `ACCOUNTS_EDIT` for a client, artisan, guide or DMC; for a staff member, the "Create, change" permission of their level ([staff-and-permissions.md](staff-and-permissions.md)). Never on one's own account; only a `DEVELOPER` for a `SUPER_ADMIN`; nobody for a `DEVELOPER` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Recorded in the audit log, with the date of the mark that was removed |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The **account's** id: `account.userId`, not the profile's `id` |

**Body:** none.

**Example request**

```http
DELETE /api/admin/accounts/66f1a2b3c4d5e6f708192a3b/email-undeliverable HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`** On an account without a mark, nothing changes and the answer is the same.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The account, with the same fields as `account` on the account pages |
| `data.emailUndeliverableAt` | string (UTC time) | yes | Always `null` here |
| `data.emailUndeliverableReason` | string | yes | Always `null` here |

```json
{
  "success": true,
  "data": {
    "userId": "66f1a2b3c4d5e6f708192a3b",
    "email": "sophie@example.com",
    "firstName": "Sophie",
    "lastName": "Martin",
    "phone": null,
    "nationality": "FR",
    "preferredLanguage": "fr",
    "status": "ENABLED",
    "suspendedAt": null,
    "suspendedReason": null,
    "emailUndeliverableAt": null,
    "emailUndeliverableReason": null,
    "lastLoginAt": null,
    "createdAt": "2026-12-26T08:08:04.219Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it); the account is one's own or a `DEVELOPER`'s, or the person is not staff (then without `details.permission`) | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No account with this id, or a closed staff account | "Not found", back to the list |
| 409 | `ACCOUNT_CLOSED` | The client, artisan, guide or DMC account is closed | Reload it; hide the actions |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** on each account page, the warning (since when, why) and the button "Send mails again".
- **States:** no mark (nothing shown), marked, removing, error (with a retry).
- **Translation keys** (fr, en): the warning, the button, and one text per reason. Suggested names:
  `ACCOUNT_EMAIL.UNDELIVERABLE`, `ACCOUNT_EMAIL.SEND_AGAIN`, `ACCOUNT_EMAIL.REASON.ADDRESS_REFUSED`. Show a
  general text for a reason the app does not know: more may come.
- **Rules to respect:** hide the button from people who may not edit the account
  ([staff-and-permissions.md](staff-and-permissions.md)), and on one's own account.

## What changed for existing screens

The account on every account page has two more fields. Nothing breaks.
