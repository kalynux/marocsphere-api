# Error reports

> For: every app: the landing site (its pages and its own server), partner-dash and admin-dash. Added 2026-12-27 (P1.13).
> The response format, errors and limits: [basics.md](basics.md).

## What it does

When an app breaks in a way nobody expected, it tells the API, and MarocSphere's team is warned. The person sees
nothing of it and has nothing to do. The report holds the error, never who met it: the API hides emails, long
numbers and tokens that slip into the text, and passes the rest on to the team's error service without the visitor's
internet address.

**Screens that need it:** none. It is one global error handler in each app (and one in the landing site's server).

## The flow

1. An error reaches the app's global error handler → the app calls [`POST /api/public/error-reports`](#post-apipublicerror-reports) → nothing changes on the screen.
2. The call fails, or answers `429` → the app forgets the report. It never tries again and never reports that failure.

**What to report:** an error the code did not expect: an exception in a component, a promise nobody caught, a
page the landing server could not render, an API answer `500` to `599`, an address the browser blocked because of the
Content-Security-Policy ([security-headers.md](security-headers.md)).

**What not to report:** an answer `400` to `499` (a wrong field, a session that ended, a limit), no network, a call the
app cancelled itself.

## Endpoints

### `POST /api/public/error-reports`

Reports one unexpected error.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None. A session sent with it is ignored |
| Rate limit | 20 in 10 minutes per internet address, and 500 an hour for everybody together, then `429 RATE_LIMITED` with `Retry-After`. The reports of the landing site's own server count only in the 500 |
| Side effects | The team is warned of a problem it does not know yet |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `app` | string | yes | `LANDING`, `LANDING_SERVER` (the landing site's own server), `PARTNER`, `ADMIN` | — | Where the error happened |
| `name` | string | yes | 1 to 100 characters, not blank | — | The kind of error: `error.name`, such as `TypeError` |
| `message` | string | no | ≤ 2,000 characters | none | `error.message` |
| `stack` | string | no | ≤ 16,000 characters | none | `error.stack` as the browser or Node gives it. The first 50 calls are kept |
| `page` | string | no | ≤ 500 characters | none | The path of the page, such as `/products/64f0…`. What follows `?` or `#` is dropped |
| `requestId` | string | no | 1 to 64 letters, digits, `.`, `_`, `-` | none | When the error comes from an API answer: its `requestId` ([basics.md](basics.md)) |
| `release` | string | no | 1 to 64 letters, digits, `.`, `_`, `-` | none | The version of the app, such as `sha-1a2b3c4` |

A text longer than its limit is refused, not cut: **cut `message` and `stack` before sending**.

**Example request**

```http
POST /api/public/error-reports HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "app": "LANDING",
  "name": "TypeError",
  "message": "Cannot read properties of undefined (reading 'title')",
  "stack": "TypeError: Cannot read properties of undefined (reading 'title')\n    at ProductPage.open (https://www.marocsphere.com/chunk-AB12CD34.js:10:2045)",
  "page": "/products/64f0c2a19be3d1a2b3c4d5e6",
  "requestId": "6e067c8d-e0c9-4b09-a804-b702d028683b",
  "release": "sha-1a2b3c4"
}
```

**Success: `200 OK`**

```json
{ "success": true, "data": null, "message": "Error noted" }
```

**Errors**

| Status | `error.code` | When | What the app does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing, too long or has a wrong form: `details.fields` names it | Nothing on the screen: correct the code |
| 400 | `REQUEST_MALFORMED` | The body is not JSON, or `app` is another value | Nothing on the screen: correct the code |
| 429 | `RATE_LIMITED` | Too many reports | Nothing: forget the report |

**Paging and sorting:** not a list.

## What the frontend must build

- **One global error handler per app** (Angular's `ErrorHandler`, which also gets the promises nobody caught) that sends
  the report. The landing site also does it in its server, with `LANDING_SERVER`, for a page it could not render.
- **`requestId`:** the apps already read it into their API error; pass it on.
- **`release`:** put the version in the app when its image is built. The files of the apps are minified: the version is what lets a
  developer find the line again.
- **The same error once:** an error that repeats (a timer, a list) is sent once per page view.
- **Never put personal data in an error message** of your own: no name, no email, nothing the person typed. The
  API recognises emails, long numbers and tokens, not names.
- **Only when hosted:** a developer's own computer sends nothing.
- **Translation keys:** none, the person sees nothing of it.

## What changed for existing screens

2026-12-29 (P5.1): the apps also report what the Content-Security-Policy blocks. The endpoint did not change.
