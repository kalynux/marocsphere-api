# marocsphere-api — frontend integration guide

> **Start here.** This page is the shared contract for every endpoint. Each module then has its
> own page, linked at the bottom. A module's page is written when the module is ported (plan
> Step 3), so a missing page means a missing module.

Base URL in development: `http://localhost:8080/api`. Production: `https://api.marocsphere.com/api`.

---

## Signing in: the session cookie

The browsers never handle a token. Login and sign-up set an **httpOnly cookie**,
`ms_session`, which the browser sends back on every call. In production it lives on
`.marocsphere.com`, so `marocsphere.com` and every dashboard subdomain share one login
(D-40).

What a frontend must do:

- Send every request **with credentials**: `fetch(url, { credentials: 'include' })`, or
  `withCredentials: true` in Angular's `HttpClient`. Without it the cookie is neither stored
  nor sent.
- On load, call `GET /api/account/me` to find out who is signed in. A `401` means "not signed
  in": show the login.
- Never try to read the cookie: page scripts cannot see it, by design.
- After login, send the user to the dashboard of their `role` (D-36):

  | `role` | Goes to |
  |---|---|
  | `CLIENT` | the client area of the landing site |
  | `ARTISAN`, `GUIDE` | partner-dash |
  | `DEVELOPER`, `SUPER_ADMIN`, `ADMIN`, `ADMIN_DATA`, `SUPPORT` | admin-dash: it then calls `GET /api/account/permissions` to know which screens to show |
  | `DMC` | no dashboard yet: login is refused with `AUTH_ROLE_NO_DASHBOARD` |

Tools and tests may instead send `Authorization: Bearer <token>` (the token is the cookie's
value). When both are sent, the header wins.

The session lasts `JWT_TTL` (24 h in production); there is no refresh token. The login
response's `expiresAt` says when it ends.

Details and every auth endpoint: **[auth/README.md](./auth/README.md)**.

---

## The response envelope

Every endpoint returns one of two shapes.

### Success

```json
{
  "success": true,
  "data": { "...": "object, array, or null" },
  "meta": { "total": 120, "page": 1, "limit": 20, "pages": 6 },
  "message": "Optional human-readable note"
}
```

- `data` is always present: an object, an array, or `null`.
- `meta` appears only on paginated lists.
- `message` is optional.

### Error

```json
{
  "success": false,
  "requestId": "e80ddd18-c10f-4d96-853e-489c3f137a19",
  "error": {
    "code": "AUTH_INVALID_CREDENTIALS",
    "message": "Email or password is incorrect",
    "statusCode": 401,
    "details": { "...": "optional" }
  }
}
```

- **Switch on `error.code`, never on `message`.** Messages may be reworded; codes never are.
- `requestId` is also in the `X-Request-Id` response header. Show it in an error screen: it
  finds the request in the server logs.
- A validation failure is `400 VALIDATION_ERROR` with one message per invalid field in
  `details.fields`, keyed by the field's path (`email`, `artisan.cooperativeId`,
  `guide.languages[0]`).

### Error codes shared by every module

| Code | Status | Meaning |
|---|---|---|
| `VALIDATION_ERROR` | 400 | A field is missing or wrong: see `details.fields` |
| `REQUEST_MALFORMED` | 400 | The body is not valid JSON, or a value has the wrong type (e.g. an unknown `role`) |
| `NOT_FOUND` | 404 | No such resource or route |
| `METHOD_NOT_ALLOWED` | 405 | Wrong HTTP method |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The body is not `application/json` (or not `multipart/form-data` for an upload) |
| `UPLOAD_TOO_LARGE` | 413 | An uploaded file is over 10 MB |
| `STORAGE_UNAVAILABLE` | 503 | The file store did not answer: try again |
| `CONFLICT` | 409 | The request clashes with the current state |
| `INTERNAL_SERVER_ERROR` | 500 | A bug: report it with the `requestId` |
| `AUTH_MISSING_TOKEN` | 401 | Not signed in |
| `AUTH_TOKEN_INVALID` | 401 | The session is damaged: sign in again |
| `AUTH_TOKEN_EXPIRED` | 401 | The session has expired: sign in again |
| `AUTH_TOKEN_REVOKED` | 401 | The session was ended: logout, suspension, account closed, or password changed |
| `AUTH_FORBIDDEN` | 403 | Signed in, but not allowed. On `/api/admin/**`, `details.permission` names the permission that was missing (e.g. `ACCOUNTS_CLOSE`) when one would allow it |
| `SYSTEM_NOT_READY` | 503 | The server is starting or its database is unreachable |

Any `401` means the same thing to a frontend: the user is not signed in any more.

---

## What this deployment simulates (D-73)

`GET /api/public/platform`, public. Read it once when the app starts.

```json
{ "success": true, "data": { "environment": "preview", "simulated": ["PAYMENTS", "SHIPPING", "ASSISTANT", "EXCHANGE_RATES"] } }
```

| Field | Meaning |
|---|---|
| `environment` | `development`, `test`, `preview` or `production` |
| `simulated` | The stand-ins in use (D-49), in this order: `PAYMENTS` (the fake provider: nothing is charged), `SHIPPING` (the fake carrier: nothing is shipped), `ASSISTANT` (canned answers), `EXCHANGE_RATES` (made-up EUR / USD rates). Always empty in production, which refuses every stand-in |

With `PAYMENTS` or `SHIPPING` in `simulated`, every app shows a banner on every page: this is
a test site, nothing is charged, shipped or paid out. Unreachable: show nothing and do not retry.

## Routes are grouped by audience

| Prefix | Who |
|---|---|
| `/api/health/**`, `/api/public/**`, `/api/auth/**` | anyone (a token sent here is ignored) |
| `/api/webhooks/**` | outside services, each checked by its signature (Stripe: [payments](./payments/README.md)) |
| `/api/account/**` | any signed-in user |
| `/api/client/**` | CLIENT |
| `/api/artisan/**` | ARTISAN |
| `/api/guide/**` | GUIDE |
| `/api/support/**` | SUPPORT |
| `/api/admin/**` | staff (DEVELOPER, SUPER_ADMIN, ADMIN, ADMIN_DATA, SUPPORT), and each route needs one **permission** (below) |

### Staff permissions (3.10, D-64)

Staff have levels: DEVELOPER 0, SUPER_ADMIN 1, ADMIN 2, SUPPORT 3; ADMIN_DATA reads only.
Each admin route needs a permission (`ACCOUNTS_VIEW`, `BOOKINGS_CANCEL`, …). A level holds a
set by default, and a SUPER_ADMIN may give a member more, or take some away. The full list, who
has what by default and how far each may be given: **[docs/ADMIN-PERMISSIONS.md](../docs/ADMIN-PERMISSIONS.md)**.
The admin dashboard reads the signed-in member's permissions with `GET /api/account/permissions`
([staff/README.md](./staff/README.md)) to hide what they cannot do; the server checks anyway. A
change to someone's permissions applies from their next request.

"My own …" routes never take the user's id: it comes from the session
(`GET /api/artisan/products`, not `/api/artisans/{id}/products`).

---

## Lists and paging

Every list that can grow takes `page` (from 1) and `limit` (1–100, default 20) and answers with
`meta`:

```
GET /api/public/guides?page=2&limit=12
→ "meta": { "total": 40, "page": 2, "limit": 12, "pages": 4 }
```

A `page` past the end gives an empty `data`. `limit` above 100, or `page` below 1, is a
`VALIDATION_ERROR`. Short lists that cannot grow much (a client's addresses, the cooperative
search) are plain arrays without `meta`.

---

## Accounts managed by an admin

`/api/admin/clients`, `/artisans`, `/guides`, `/dmcs` and `/support-agents` share one shape:

| Endpoint | Permission (clients, artisans, guides, DMCs / support agents) | What |
|---|---|---|
| `GET /api/admin/<kind>?status=&q=&page=&limit=` | `ACCOUNTS_VIEW` / `SUPPORT_STAFF_VIEW` | The list, newest account first |
| `GET /api/admin/<kind>/{id}` | `ACCOUNTS_VIEW` / `SUPPORT_STAFF_VIEW` | One account, closed ones included (anonymised, `status: CLOSED`) |
| `POST /api/admin/<kind>` | `ACCOUNTS_EDIT` / `SUPPORT_STAFF_EDIT` | Create the account and its profile |
| `PUT /api/admin/<kind>/{id}` | `ACCOUNTS_EDIT` / `SUPPORT_STAFF_EDIT` | Change the identity and the profile |
| `POST /api/admin/<kind>/{id}/suspend` | `ACCOUNTS_SUSPEND` / `SUPPORT_STAFF_SUSPEND` | Suspend (not DMCs) |
| `POST /api/admin/<kind>/{id}/reactivate` | `ACCOUNTS_SUSPEND` / `SUPPORT_STAFF_SUSPEND` | Lift a suspension (not DMCs) |
| `DELETE /api/admin/<kind>/{id}` | `ACCOUNTS_CLOSE` / `SUPPORT_STAFF_CLOSE` | Close and anonymise the account |

By default SUPPORT views, creates, edits and suspends marketplace accounts; closing them is
ADMIN and above. Changing a guide's certification also needs `GUIDES_CERTIFY`. The other staff
(SUPER_ADMIN, ADMIN, ADMIN_DATA) are managed at `/api/admin/staff`.

- `{id}` is the **profile** id (`data.id`), not the account's `userId`.
- `status`: `ENABLED`, `SUSPENDED` or `CLOSED`. Without it the list shows every account that
  is **not** closed.
- `q` finds text in the email, first name or last name, ignoring case. It is matched as typed:
  `.*` is not a pattern.
- Each entry carries `account`, the person behind the profile:

  ```json
  "account": {
    "userId": "…", "email": "amina@example.com", "firstName": "Amina", "lastName": "Tazi",
    "phone": "+212 600 000 000", "nationality": "MA", "preferredLanguage": "fr",
    "status": "SUSPENDED", "suspendedAt": "2026-12-22T09:00:00Z", "suspendedReason": "Chargebacks",
    "lastLoginAt": "2026-12-21T18:12:00Z", "createdAt": "2026-11-02T10:00:00Z"
  }
  ```

**Creating.** The body is `{ "account": {…}, "profile": {…} }` (clients have no `profile`).
`account` takes the sign-up fields: `email`, `password`, `firstName`, `lastName`, `phone`,
`nationality`, `preferredLanguage`. The admin sets an initial `password` (required, except for a
DMC, which has none) and gives it to the person, who changes it with
`PUT /api/account/password`. `409 AUTH_EMAIL_TAKEN` when the email is in use.

**Updating.** `account` is the identity only (`firstName`, `lastName`, `phone`, `nationality`,
`preferredLanguage`): an admin does not change emails or passwords here.

**Suspending** takes an optional `{ "reason": "≤ 500 characters" }`. The person's sessions end at
once (`401 AUTH_TOKEN_REVOKED`), login answers `403 AUTH_ACCOUNT_SUSPENDED`, and an artisan or
guide leaves the marketplace until reactivated.

**Closing** (`DELETE`) ends the sessions and removes what identifies the person (D-38: details
in [auth/README.md](./auth/README.md#closed-accounts-d-38)). It cannot be undone: a closed
account answers `409 ACCOUNT_CLOSED` to updates, suspension and reactivation. Its email is free
for a new account.

| Status | When |
|---|---|
| `403 AUTH_FORBIDDEN` | The permission is missing (`details.permission`), or the role is not staff at all |
| `404 NOT_FOUND` | No profile with this id |
| `409 ACCOUNT_CLOSED` | The account is closed |

---

## Modules

| Module | Page | Status |
|---|---|---|
| auth + account | [auth/README.md](./auth/README.md) | ✅ Step 3.1, password and identity 3.2 |
| clients | [clients/README.md](./clients/README.md) | ✅ Step 3.2 |
| artisans | [artisans/README.md](./artisans/README.md) | ✅ Step 3.2 |
| guides | [guides/README.md](./guides/README.md) | ✅ Step 3.2 |
| cooperatives | [cooperatives/README.md](./cooperatives/README.md) | ✅ Step 3.2 |
| DMCs | [dmcs/README.md](./dmcs/README.md) | ✅ Step 3.2 |
| catalog: products, images, sustainability | [catalog/README.md](./catalog/README.md) | ✅ Step 3.3 |
| experiences | [experiences/README.md](./experiences/README.md) | ✅ Step 3.4 |
| bookings: availability, slots, reservations, payment | [bookings/README.md](./bookings/README.md) | ✅ Step 3.5, Stripe and refunds 3.12 |
| reviews: artisans, guides, MarocSphere | [reviews/README.md](./reviews/README.md) | ✅ Step 3.6 |
| favorites | [favorites/README.md](./favorites/README.md) | ✅ Step 3.6 |
| notifications | [notifications/README.md](./notifications/README.md) | ✅ Step 3.6 |
| messaging: direct and support conversations | [messaging/README.md](./messaging/README.md) | ✅ Step 3.7 |
| support agents (admin) | [support/README.md](./support/README.md) | ✅ Step 3.7 |
| landmarks: map, filters, CSV import | [landmarks/README.md](./landmarks/README.md) | ✅ Step 3.8 |
| itineraries | [itineraries/README.md](./itineraries/README.md) | ✅ Step 3.8 |
| AI assistant (n8n contract: [assistant/N8N-CONTRACT.md](./assistant/N8N-CONTRACT.md)) | [assistant/README.md](./assistant/README.md) | ✅ Step 3.9 (fake until the n8n workflow exists) |
| price predictions (admin) | [pricing/README.md](./pricing/README.md) | ✅ Step 3.9 (fake until the n8n workflow exists) |
| staff: levels, permissions, audit log | [staff/README.md](./staff/README.md) | ✅ Step 3.10 |
| statistics (admin) | [stats/README.md](./stats/README.md) | ✅ Step 3.10 |
| cart: several artisans, grouped per artisan, visitor cart merge | [cart/README.md](./cart/README.md) | ✅ Step 3.11 |
| payments: Stripe, webhook, fake, admin | [payments/README.md](./payments/README.md) | ✅ Step 3.12 (Stripe ready; runs on the fake until the keys are set) |
| earnings and payouts: ledger, bank accounts, transfers | [payouts/README.md](./payouts/README.md) | ✅ Step 3.12, orders 3.13 |
| checkout, orders, shipping: quote, one order per artisan, label, tracking | [orders/README.md](./orders/README.md) | ✅ Step 3.13 (fake carrier until the DHL account exists) |
| display currencies: EUR / USD rates | [fx/README.md](./fx/README.md) | ✅ Step 3.13 |
