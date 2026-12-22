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
  | `ADMIN`, `ADMIN_DATA`, `SUPPORT` | admin-dash |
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
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The body is not `application/json` |
| `CONFLICT` | 409 | The request clashes with the current state |
| `INTERNAL_SERVER_ERROR` | 500 | A bug: report it with the `requestId` |
| `AUTH_MISSING_TOKEN` | 401 | Not signed in |
| `AUTH_TOKEN_INVALID` | 401 | The session is damaged: sign in again |
| `AUTH_TOKEN_EXPIRED` | 401 | The session has expired: sign in again |
| `AUTH_TOKEN_REVOKED` | 401 | The session was ended: logout, suspension, account closed, or password changed |
| `AUTH_FORBIDDEN` | 403 | Signed in, but this role cannot do that |
| `SYSTEM_NOT_READY` | 503 | The server is starting or its database is unreachable |

Any `401` means the same thing to a frontend: the user is not signed in any more.

---

## Routes are grouped by audience

| Prefix | Who |
|---|---|
| `/api/health/**`, `/api/public/**`, `/api/auth/**` | anyone (a token sent here is ignored) |
| `/api/account/**` | any signed-in user |
| `/api/client/**` | CLIENT |
| `/api/artisan/**` | ARTISAN |
| `/api/guide/**` | GUIDE |
| `/api/support/**` | SUPPORT |
| `/api/admin/**` | ADMIN (some reads also ADMIN_DATA) |

"My own …" routes never take the user's id: it comes from the session
(`GET /api/artisan/products`, not `/api/artisans/{id}/products`).

---

## Modules

| Module | Page | Status |
|---|---|---|
| auth + account | [auth/README.md](./auth/README.md) | ✅ Step 3.1 |
