# Reporting something to MarocSphere

> For: the landing site (clients) and partner-dash (artisans, guides). Added 2026-12-29 (P3.4), last changed 2026-12-30 (P6.1).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A signed-in client, artisan or guide tells MarocSphere that something is wrong: a product, an experience, an artisan, a
guide, a review, a message they received, or a traveller's post. They choose a reason and may add a note. Staff look at the item and decide; the
person then gets a notification that says whether action was taken, never which one. Whoever wrote or made the item is never
told who reported it.

A person has at most one report waiting per item. Once staff decided, they may report the same item again.

**Screens that need it:** a "Report" entry next to each item below, and one dialog with the reason and the note.

| App | Where | `itemType` | `itemId` |
|---|---|---|---|
| landing | the page of a product | `PRODUCT` | the product's `id` |
| landing | the page of an experience | `EXPERIENCE` | the experience's `id` |
| landing | the page of an artisan | `ARTISAN` | the artisan's `id` |
| landing | the page of a guide | `GUIDE` | the guide's `id` |
| landing | each review on those pages | `REVIEW` | the review's `id` |
| landing | each post of the community, but their own | `POST` | the post's `id` |
| landing | each travel group, but their own | `TRIP` | the group's `id` |
| landing | each message of a travel group's discussion, but their own | `TRIP_MESSAGE` | the message's `id` |
| landing, partner-dash | each message received in a conversation with a partner or a client | `MESSAGE` | the message's `id` |
| partner-dash | each review received | `REVIEW` | the review's `id` |

## The flow

1. The person chooses "Report" → the dialog opens. A visitor who is not signed in goes to the sign-in first, then back to the page.
2. They choose a reason, add a note if they want (they must with "Other") and send → [`POST /api/account/reports`](#post-apiaccountreports).
3. `201` → the dialog says "Thank you, we will look at it and tell you here" and closes. Nothing changes on the page: the item stays visible (a post is hidden once three people with a confirmed address reported it).
4. They had reported it already (`409 REPORT_ALREADY_OPEN`), or many people did (`409 REPORT_LIMIT_REACHED`) → the dialog says that MarocSphere is looking at it already.
5. Later, staff decide → a notification of kind `REPORT_DECIDED` ([notifications.md](notifications.md)): `data.outcome` is `ACTION_TAKEN` or `NO_PROBLEM_FOUND`.

## The reasons

| `reason` | Say, for example |
|---|---|
| `SCAM` | It is a scam |
| `FALSE_INFORMATION` | The information is false or misleading |
| `COUNTERFEIT` | It is fake, or copied from someone else's work |
| `OFFENSIVE` | Insults, hate or harassment |
| `SEXUAL_OR_VIOLENT` | Sexual or violent content |
| `PAYMENT_OUTSIDE` | They ask to pay outside MarocSphere |
| `SPAM` | Advertising or spam |
| `OTHER` | Something else: the note is required |

## Endpoints

### `POST /api/account/reports`

Reports one item.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 10 an hour per account, then `429 RATE_LIMITED` with `Retry-After` |
| Side effects | The item appears in the staff's list, with this report. Nothing is hidden by itself, and its owner is told nothing |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `itemType` | string | yes | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `REVIEW`, `MESSAGE`, `POST`, `TRIP`, `TRIP_MESSAGE` | — | What is reported |
| `itemId` | string | yes | not blank | — | Its id |
| `reason` | string | yes | one of [the reasons](#the-reasons) | — | Why |
| `note` | string | with `OTHER` | ≤ 1000 characters | none | More, in the person's own words. Only staff read it |

**Example request**

```http
POST /api/account/reports HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "itemType": "REVIEW",
  "itemId": "6b328fd930005d220d281451",
  "reason": "OFFENSIVE",
  "note": "Il insulte l'artisan."
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.itemType` | string | no | As sent |
| `data.itemId` | string | no | As sent |
| `data.reason` | string | no | As sent |
| `data.note` | string | yes | As sent, without the spaces around it; `null` without a note |
| `data.createdAt` | string (UTC time) | no | When |

```json
{
  "success": true,
  "data": {
    "itemType": "REVIEW",
    "itemId": "6b328fd930005d220d281451",
    "reason": "OFFENSIVE",
    "note": "Il insulte l'artisan.",
    "createdAt": "2026-12-28T16:35:38.014Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `itemType`, `itemId` or `reason` is missing, the note is too long, or `OTHER` came without a note: `details.fields` names it | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or `itemType` or `reason` has an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in, then back to the page |
| 403 | `AUTH_FORBIDDEN` | The account is neither a client, an artisan nor a guide | "You cannot do this" |
| 404 | `NOT_FOUND` | The person cannot see such an item: it was deleted, hidden or unpublished meanwhile, or it is a message of somebody else or of the support chat | "It is no longer online"; close the dialog |
| 409 | `REPORT_NOT_ALLOWED` | It is their own product, experience, profile, review, message or post | Do not offer "Report" there; otherwise "You cannot report what is yours" |
| 409 | `REPORT_ALREADY_OPEN` | They reported it already and staff have not decided yet | "You already reported this: we are looking at it" |
| 409 | `REPORT_LIMIT_REACHED` | 200 people reported it already and staff have not decided yet | "We are already looking at it" |
| 409 | `CONFLICT` | Many people reported it at the very same moment | Let the person try again |
| 429 | `RATE_LIMITED` | More than 10 reports in an hour, refused ones included | Say how long to wait, from `details.retryAfterSeconds`; keep what was typed |

Example, `409 REPORT_ALREADY_OPEN`:

```json
{
  "success": false,
  "requestId": "27d97830-e4f0-4e67-8fb3-9a7e4196b143",
  "error": {
    "code": "REPORT_ALREADY_OPEN",
    "message": "You already reported this: MarocSphere is looking at it",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the "Report" entry on the items of the table above that belong to this app; one dialog for all of them.
- **States:** sending, sent, error (with a retry); already reported; not signed in.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar): one text per reason, one per error code of
  this page (`REPORT_NOT_ALLOWED`, `REPORT_ALREADY_OPEN`, `REPORT_LIMIT_REACHED`), the two outcomes of the notification, and
  the shared error texts of [basics.md](basics.md). Suggested names: `REPORT.REASON.<CODE>`, `REPORT.ERROR.<CODE>` and `REPORT.<KEY>`.
- **Rules to respect:** do not offer "Report" on the person's own items, on the messages they sent, nor in the support chat. Say in the
  dialog that MarocSphere's team will be able to read the whole conversation when a message is reported. Never promise that
  the item will be removed.

## What changed for existing screens

2026-12-30 (P6.1): one more `itemType`, `POST`, on the landing site only. Nothing breaks.

2026-12-30 (D-212): two more, `TRIP` and `TRIP_MESSAGE`, on the landing site only. Nothing breaks.
