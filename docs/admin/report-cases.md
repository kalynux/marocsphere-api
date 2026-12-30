# Reported items

> For: admin-dash (staff with `REPORTS_VIEW`; deciding needs `REPORTS_HANDLE`). Added 2026-12-29 (P3.4), last changed 2026-12-30 (P6.1).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients, artisans and guides report products, experiences, artisans, guides, reviews, messages and the travellers' posts. Every report on one item is
in one **case**. Staff open the case, look, and decide **once for everybody who reported it**: dismiss, hide the item, or
suspend the account of its owner. Each person who reported it is then told, in the app, that action was taken or that no problem
was found, never which action. The owner is never told that there were reports, nor by whom.

A decision cannot be changed here. A hidden item is shown again from its own page ([listing-moderation.md](listing-moderation.md),
[review-moderation.md](review-moderation.md)), and an account is reactivated from its page. If the item is reported again later, it gets a new case.

**Screens that need it:** the list of reported items, with a tab for the decided ones; the page of one case.

## The flow

1. The page opens → [`GET /api/admin/report-cases`](#get-apiadminreport-cases) → the open cases, the one that waits longest first.
2. Staff open one → [`GET /api/admin/report-cases/{id}`](#get-apiadminreport-casesid) → the item as it was reported, its owner, each report.
3. For a message → [`GET /api/admin/report-cases/{id}/messages`](#get-apiadminreport-casesidmessages) → the conversation around it.
4. They decide, one of:
   - nothing wrong → [`POST …/{id}/dismiss`](#post-apiadminreport-casesiddismiss);
   - a product, an experience, a review or a post → [`POST …/{id}/hide`](#post-apiadminreport-casesidhide);
   - the person behind it → [`POST …/{id}/suspend`](#post-apiadminreport-casesidsuspend).
5. The case leaves the open list and appears in the decided ones. If a colleague decided first (`409 REPORT_CASE_DECIDED`), read the case again and show their decision.

## Who may do what

| To | Permissions needed | By default |
|---|---|---|
| See the list and a case | `REPORTS_VIEW` | `SUPPORT`, `ADMIN`, `ADMIN_DATA` and above |
| Read a reported message and its conversation | `REPORTED_CONVERSATIONS_VIEW` | `SUPPORT`, `ADMIN` and above |
| Dismiss | `REPORTS_HANDLE` | `SUPPORT`, `ADMIN` and above |
| Hide a review | `REPORTS_HANDLE` and `REVIEWS_MODERATE` | `SUPPORT`, `ADMIN` and above |
| Hide a post | `REPORTS_HANDLE` and `COMMUNITY_MODERATE` | `SUPPORT`, `ADMIN` and above |
| Hide a product or an experience | `REPORTS_HANDLE` and `CATALOG_MODERATE` | `ADMIN` and above |
| Suspend the account | `REPORTS_HANDLE` and `ACCOUNTS_SUSPEND` | `SUPPORT`, `ADMIN` and above |

## Values

| `itemType` | The item | `itemId` opens | Can be hidden |
|---|---|---|---|
| `PRODUCT` | A product | [the product](listing-moderation.md) | yes |
| `EXPERIENCE` | An experience | [the experience](listing-moderation.md) | yes |
| `ARTISAN` | An artisan's public page | [the artisan](artisan-accounts.md) | no |
| `GUIDE` | A guide's public page | [the guide](guide-accounts.md) | no |
| `REVIEW` | A review of an artisan or a guide | [the review](review-moderation.md) | yes |
| `MESSAGE` | A message between a client and an artisan or a guide | the conversation, on this page only | no |
| `POST` | A traveller's post | [the post](community-management.md) | yes |
| `TRIP` | A travel group | [the group](travel-groups.md) | yes |
| `TRIP_MESSAGE` | One message of a travel group's private discussion | nothing: only the reported copy is read, with `REPORTED_CONVERSATIONS_VIEW` | yes |

| `reason` | The person says |
|---|---|
| `SCAM` | It is a scam |
| `FALSE_INFORMATION` | The information is false or misleading |
| `COUNTERFEIT` | It is fake, or copied from someone else's work |
| `OFFENSIVE` | Insults, hate or harassment |
| `SEXUAL_OR_VIOLENT` | Sexual or violent content |
| `PAYMENT_OUTSIDE` | They ask to pay outside MarocSphere |
| `SPAM` | Advertising or spam |
| `OTHER` | Something else: the note says what |

| `itemState` | Where the item stands now |
|---|---|
| `ON_SITE` | Visitors see it |
| `OFF_SITE` | Its owner unpublished it, or the account or the page of its artisan or guide is not shown |
| `HIDDEN` | Staff hid it, from here or from its own page; or, a post only, its reports did, until staff decide. Dismissing the case then shows it again |
| `DELETED` | Its owner deleted it: hiding it only closes the case |

| `decision.action` | What was done | What the people who reported are told |
|---|---|---|
| `DISMISSED` | Nothing | No problem was found |
| `HIDDEN` | The item was hidden, or its owner had deleted it already | Action was taken |
| `SUSPENDED` | The account of its owner was suspended, or was suspended or closed already | Action was taken |

**What is kept.** Twelve months after the decision, the copies of the item, the notes of the people who reported and the reason of
the decision are erased, and `erasedAt` is set. Who reported, their `reason` and the decision stay.

## A case

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `itemType` | string | no | [What was reported](#values) |
| `itemId` | string | no | Its id |
| `itemState` | string | yes | [Where it stands now](#values); `null` for a message |
| `owner` | object | no | Who made the item: the account a suspension is about |
| `owner.userId` | string | no | Their account id |
| `owner.role` | string | yes | `CLIENT`, `ARTISAN` or `GUIDE` |
| `owner.profileId` | string | yes | The id that opens their page: [client](client-accounts.md), [artisan](artisan-accounts.md), [guide](guide-accounts.md) |
| `owner.name` | string | yes | Name; `null` once the account is closed |
| `owner.email` | string | yes | Email address |
| `owner.status` | string | yes | `ENABLED`, `SUSPENDED` or `CLOSED` |
| `copies[]` | array | no | The item's words **as they were reported**, oldest first: one entry for each version that was reported. Empty when there was no text, when `textWithheld` is `true`, or once erased |
| `copies[].title` | string | yes | Products and experiences: the name |
| `copies[].text` | string | yes | The comment, the message, or every text of the page in one, with an empty line between them: a product's description, materials, making and workshop; an experience's description, programme, meeting point, what is included and not; an artisan's or a guide's presentation, and the guide's specialties |
| `copies[].rating` | integer | yes | Reviews: 1 to 5 |
| `textWithheld` | boolean | no | `true`: this is a private message and you do not have `REPORTED_CONVERSATIONS_VIEW` |
| `reportCount` | integer | no | How many people reported it (at most 200) |
| `reports[]` | array | no | Each report, oldest first |
| `reports[].reporter.userId` | string | no | Who reported: their account id |
| `reports[].reporter.role` | string | no | `CLIENT`, `ARTISAN` or `GUIDE` |
| `reports[].reporter.name` | string | yes | Name; `null` once the account is closed |
| `reports[].reporter.email` | string | yes | Email address |
| `reports[].reason` | string | no | [Why](#values) |
| `reports[].note` | string | yes | Their own words; `null` without a note, or once erased |
| `reports[].createdAt` | string (UTC time) | no | When |
| `firstReportedAt` | string (UTC time) | no | The first report |
| `lastReportedAt` | string (UTC time) | no | The latest report |
| `open` | boolean | no | `true` until staff decide |
| `decision` | object | yes | `null` while it is open |
| `decision.action` | string | no | [What was done](#values) |
| `decision.reason` | string | yes | As it was typed; `null` without one, or once erased |
| `decision.byUserId` | string | no | The staff member's account id |
| `decision.at` | string (UTC time) | no | When |
| `erasedAt` | string (UTC time) | yes | When the texts were erased |

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/report-cases`](#get-apiadminreport-cases) | The cases, open or decided. |
| [`GET /api/admin/report-cases/{id}`](#get-apiadminreport-casesid) | One case with its reports. |
| [`GET /api/admin/report-cases/{id}/messages`](#get-apiadminreport-casesidmessages) | The conversation of a reported message. |
| [`POST /api/admin/report-cases/{id}/dismiss`](#post-apiadminreport-casesiddismiss) | Nothing wrong. |
| [`POST /api/admin/report-cases/{id}/hide`](#post-apiadminreport-casesidhide) | Hides the product, the experience or the review. |
| [`POST /api/admin/report-cases/{id}/suspend`](#post-apiadminreport-casesidsuspend) | Suspends the account of the item's owner. |

### `GET /api/admin/report-cases`

The open cases, or the decided ones.

| | |
|---|---|
| Who may call it | Staff with the permission `REPORTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `open` | boolean | no | `true` | `true`, `false` | The open ones, or the decided ones |
| `itemType` | string | no | none | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `REVIEW`, `MESSAGE`, `POST`, `TRIP`, `TRIP_MESSAGE` | Only this kind |
| `reason` | string | no | none | one of [the reasons](#values) | Cases with at least one report for this reason |
| `ownerUserId` | string | no | none | an account id | Every case about what one person made |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/report-cases?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | The case |
| `data[].itemType` | string | no | [What was reported](#values) |
| `data[].itemId` | string | no | Its id |
| `data[].title` | string | yes | The name of the product or the experience; `null` for the others, and once erased |
| `data[].owner` | object | no | Who made it: `userId`, `role`, `name` and `status`, as in [a case](#a-case) |
| `data[].reportCount` | integer | no | How many people reported it |
| `data[].reasons` | string array | no | Their reasons, each once |
| `data[].firstReportedAt` | string (UTC time) | no | The first report |
| `data[].lastReportedAt` | string (UTC time) | no | The latest report |
| `data[].open` | boolean | no | `true` until staff decide |
| `data[].decision` | object | yes | As in [a case](#a-case); `null` while it is open |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)); with `open=true`, `total` is the number to show on the menu entry |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b328fda11a826086a844bc6",
      "itemType": "REVIEW",
      "itemId": "6b328fd930005d220d281451",
      "title": null,
      "owner": {
        "userId": "6b328fd930005d220d28144d",
        "role": "CLIENT",
        "name": "Karim Alaoui",
        "status": "ENABLED"
      },
      "reportCount": 1,
      "reasons": [
        "OFFENSIVE"
      ],
      "firstReportedAt": "2026-12-28T16:35:38.014Z",
      "lastReportedAt": "2026-12-28T16:35:38.014Z",
      "open": true,
      "decision": null
    }
  ],
  "meta": {
    "total": 2,
    "page": 1,
    "limit": 1,
    "pages": 2
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `ownerUserId` is not an id, or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged with `page` and `limit`. Open: the oldest first report first. Decided: the latest decision first.

### `GET /api/admin/report-cases/{id}`

One case with its reports.

| | |
|---|---|
| Who may call it | Staff with the permission `REPORTS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | For a reported message shown with its text, an entry in the [audit log](audit-log.md) at each call; otherwise none |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The case |

**Example request**

```http
GET /api/admin/report-cases/6b328fda11a826086a844bc6 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | [A case](#a-case) |

```json
{
  "success": true,
  "data": {
    "id": "6b328fda11a826086a844bc6",
    "itemType": "REVIEW",
    "itemId": "6b328fd930005d220d281451",
    "itemState": "ON_SITE",
    "owner": {
      "userId": "6b328fd930005d220d28144d",
      "role": "CLIENT",
      "profileId": "6b328fd930005d220d28144e",
      "name": "Karim Alaoui",
      "email": "karim.alaoui@example.com",
      "status": "ENABLED"
    },
    "copies": [
      {
        "title": null,
        "text": "Un voleur, une insulte à la profession.",
        "rating": 1
      }
    ],
    "textWithheld": false,
    "reportCount": 1,
    "reports": [
      {
        "reporter": {
          "userId": "6b328fd830005d220d281443",
          "role": "CLIENT",
          "name": "Amina Tazi",
          "email": "amina.tazi@example.com"
        },
        "reason": "OFFENSIVE",
        "note": "Il insulte l'artisan.",
        "createdAt": "2026-12-28T16:35:38.014Z"
      }
    ],
    "firstReportedAt": "2026-12-28T16:35:38.014Z",
    "lastReportedAt": "2026-12-28T16:35:38.014Z",
    "open": true,
    "decision": null,
    "erasedAt": null
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such case | Back to the list |

**Paging and sorting:** not a list.

### `GET /api/admin/report-cases/{id}/messages`

The conversation of a reported message, as its two people see it. Only while the case is open.

| | |
|---|---|
| Who may call it | Staff with the permission `REPORTED_CONVERSATIONS_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | **An entry in the [audit log](audit-log.md) for each call.** Nothing is marked as read, and the two people are not told |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The case |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `before` | string | no | none | a message id of this conversation; not with `after` | The messages just before it |
| `after` | string | no | none | a message id of this conversation; not with `before` | The messages after it |
| `limit` | integer | no | 50 | 1 to 100 | Most messages to answer |

Without a cursor, the answer is the latest messages. The reported one may be older: its id is the case's `itemId`, so
`before={itemId}` and `after={itemId}` give what surrounds it.

**Example request**

```http
GET /api/admin/report-cases/6b328fdb11a826086a844bca/messages?limit=2 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | The message |
| `data[].senderRole` | string | no | `CLIENT`, `ARTISAN` or `GUIDE` |
| `data[].senderUserId` | string | no | Their account id |
| `data[].senderName` | string | yes | Name; `null` once the account is closed |
| `data[].body` | string | no | The text |
| `data[].reported` | boolean | no | `true` on the message this case is about |
| `data[].createdAt` | string (UTC time) | no | When it was sent |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b328fda30005d220d281453",
      "senderRole": "CLIENT",
      "senderUserId": "6b328fd830005d220d281443",
      "senderName": "Amina Tazi",
      "body": "Bonjour, quel est le prix pour quatre personnes ?",
      "reported": false,
      "createdAt": "2026-12-28T16:35:38.574Z"
    },
    {
      "id": "6b328fda30005d220d281455",
      "senderRole": "GUIDE",
      "senderUserId": "6b328fd730005d220d28143f",
      "senderName": "Hassan Idrissi",
      "body": "Payez-moi en espèces, sans le site.",
      "reported": true,
      "createdAt": "2026-12-28T16:35:38.878Z"
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `before` and `after` together, a cursor that is not a message of this conversation, or `limit` out of range | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such case, or it is not about a message | Back to the list |
| 409 | `REPORT_CASE_DECIDED` | The case is decided: its conversation is closed to staff | Read the case again; show the decision instead of the conversation |

**Paging and sorting:** oldest first, with `before` and `after`. Fewer than `limit` messages from `before` means the start is reached. No `meta`.

### `POST /api/admin/report-cases/{id}/dismiss`

Nothing is wrong with the item: closes the case.

| | |
|---|---|
| Who may call it | Staff with the permission `REPORTS_HANDLE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Everyone who reported it gets the notification `REPORT_DECIDED` with `NO_PROBLEM_FOUND`, unless their account is closed; an entry in the audit log |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The case |

**Body** (`application/json`; may be left out)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why. Only staff read it |

**Example request**

```http
POST /api/admin/report-cases/6b328fdb11a826086a844bca/dismiss HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a case](#a-case) |
| `message` | string | no | `"Reports dismissed"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b328fdb11a826086a844bca",
    "itemType": "MESSAGE",
    "itemId": "6b328fda30005d220d281455",
    "itemState": null,
    "owner": {
      "userId": "6b328fd730005d220d28143f",
      "role": "GUIDE",
      "profileId": "6b328fd730005d220d281440",
      "name": "Hassan Idrissi",
      "email": "hassan.idrissi@example.com",
      "status": "ENABLED"
    },
    "copies": [
      {
        "title": null,
        "text": "Payez-moi en espèces, sans le site.",
        "rating": null
      }
    ],
    "textWithheld": false,
    "reportCount": 1,
    "reports": [
      {
        "reporter": {
          "userId": "6b328fd830005d220d281443",
          "role": "CLIENT",
          "name": "Amina Tazi",
          "email": "amina.tazi@example.com"
        },
        "reason": "PAYMENT_OUTSIDE",
        "note": null,
        "createdAt": "2026-12-28T16:35:39.008Z"
      }
    ],
    "firstReportedAt": "2026-12-28T16:35:39.008Z",
    "lastReportedAt": "2026-12-28T16:35:39.008Z",
    "open": false,
    "decision": {
      "action": "DISMISSED",
      "reason": null,
      "byUserId": "6b328fd930005d220d281449",
      "at": "2026-12-28T16:35:39.824Z"
    },
    "erasedAt": null
  },
  "message": "Reports dismissed"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `reason` is too long: `details.fields.reason` | Show it under the field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such case | Back to the list |
| 409 | `REPORT_CASE_DECIDED` | It is decided already | Read the case again and show its decision |
| 409 | `CONFLICT` | It changed at the same moment | Let the person try again |

**Paging and sorting:** not a list.

### `POST /api/admin/report-cases/{id}/hide`

Hides the product, the experience or the review, and closes the case. It is the same as hiding it from its own page, which is
also where it is shown again.

| | |
|---|---|
| Who may call it | Staff with the permission `REPORTS_HANDLE`, and `CATALOG_MODERATE` for a product or an experience `REVIEWS_MODERATE` for a review or `COMMUNITY_MODERATE` for a post |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The item leaves the site at once. The artisan or guide of a listing gets a notification and an email **with the reason as typed**; the author of a review reads it in their list of reviews. Everyone who reported it gets `REPORT_DECIDED` with `ACTION_TAKEN`, unless their account is closed; an entry in the audit log. When its owner deleted the item meanwhile, there is nothing to hide: the case is closed and the people who reported are told the same |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The case |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: the item's author reads it as it is written. Never say who reported it |

**Example request**

```http
POST /api/admin/report-cases/6b328fda11a826086a844bc6/hide HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Propos insultants." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a case](#a-case) |
| `message` | string | no | `"Item hidden"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b328fda11a826086a844bc6",
    "itemType": "REVIEW",
    "itemId": "6b328fd930005d220d281451",
    "itemState": "HIDDEN",
    "owner": {
      "userId": "6b328fd930005d220d28144d",
      "role": "CLIENT",
      "profileId": "6b328fd930005d220d28144e",
      "name": "Karim Alaoui",
      "email": "karim.alaoui@example.com",
      "status": "ENABLED"
    },
    "copies": [
      {
        "title": null,
        "text": "Un voleur, une insulte à la profession.",
        "rating": 1
      }
    ],
    "textWithheld": false,
    "reportCount": 1,
    "reports": [
      {
        "reporter": {
          "userId": "6b328fd830005d220d281443",
          "role": "CLIENT",
          "name": "Amina Tazi",
          "email": "amina.tazi@example.com"
        },
        "reason": "OFFENSIVE",
        "note": "Il insulte l'artisan.",
        "createdAt": "2026-12-28T16:35:38.014Z"
      }
    ],
    "firstReportedAt": "2026-12-28T16:35:38.014Z",
    "lastReportedAt": "2026-12-28T16:35:38.014Z",
    "open": false,
    "decision": {
      "action": "HIDDEN",
      "reason": "Propos insultants.",
      "byUserId": "6b328fd930005d220d281449",
      "at": "2026-12-28T16:35:39.497Z"
    },
    "erasedAt": null
  },
  "message": "Item hidden"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `reason` is missing, blank or too long: `details.fields.reason` | Show it under the field |
| 400 | `REQUEST_MALFORMED` | The body is missing or is not valid JSON | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | A permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; for `CATALOG_MODERATE`, say that an admin must decide |
| 404 | `NOT_FOUND` | No such case | Back to the list |
| 409 | `REPORT_NOT_HIDEABLE` | An artisan, a guide or a message | Do not offer "hide" there: only the account can be suspended |
| 409 | `REPORT_CASE_DECIDED` | It is decided already | Read the case again and show its decision |
| 409 | `CONFLICT` | The item changed at the same moment (an edit, a sale) | Let the person try again |

Example, `409 REPORT_CASE_DECIDED`:

```json
{
  "success": false,
  "requestId": "f64ba59c-b4c9-4114-9f6e-f6f25ccff446",
  "error": {
    "code": "REPORT_CASE_DECIDED",
    "message": "This case is already decided",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/report-cases/{id}/suspend`

Suspends the account of the item's owner, and closes the case. It is the same as suspending it from its own page, which is also
where it is reactivated.

| | |
|---|---|
| Who may call it | Staff with the permissions `REPORTS_HANDLE` and `ACCOUNTS_SUSPEND` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person is signed out everywhere at once, and what an artisan or a guide sells leaves the marketplace. Everyone who reported the item gets `REPORT_DECIDED` with `ACTION_TAKEN`, unless their account is closed; an entry in the audit log. An account suspended or closed already stays as it is, with the date and the reason it has: only the case is closed. Other open cases about the same person stay open. **A review stays on the site when its author is suspended**: to remove it, hide it instead, then suspend the client from [their page](client-accounts.md) |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The case |

**Body** (`application/json`; may be left out)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | no | ≤ 500 characters | none | Why. Only staff read it, here and on the account's page |

**Example request**

```http
POST /api/admin/report-cases/6b328fdb11a826086a844bcb/suspend HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Demande un paiement hors du site." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a case](#a-case) |
| `message` | string | no | `"Account suspended"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b328fdb11a826086a844bcb",
    "itemType": "GUIDE",
    "itemId": "6b328fd730005d220d281440",
    "itemState": "OFF_SITE",
    "owner": {
      "userId": "6b328fd730005d220d28143f",
      "role": "GUIDE",
      "profileId": "6b328fd730005d220d281440",
      "name": "Hassan Idrissi",
      "email": "hassan.idrissi@example.com",
      "status": "SUSPENDED"
    },
    "copies": [],
    "textWithheld": false,
    "reportCount": 1,
    "reports": [
      {
        "reporter": {
          "userId": "6b328fd830005d220d281443",
          "role": "CLIENT",
          "name": "Amina Tazi",
          "email": "amina.tazi@example.com"
        },
        "reason": "OFFENSIVE",
        "note": "Please look",
        "createdAt": "2026-12-28T16:35:39.882Z"
      }
    ],
    "firstReportedAt": "2026-12-28T16:35:39.882Z",
    "lastReportedAt": "2026-12-28T16:35:39.882Z",
    "open": false,
    "decision": {
      "action": "SUSPENDED",
      "reason": "Demande un paiement hors du site.",
      "byUserId": "6b328fd930005d220d281449",
      "at": "2026-12-28T16:35:39.948Z"
    },
    "erasedAt": null
  },
  "message": "Account suspended"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `reason` is too long: `details.fields.reason` | Show it under the field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | A permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such case | Back to the list |
| 409 | `REPORT_CASE_DECIDED` | It is decided already | Read the case again and show its decision |
| 409 | `CONFLICT` | The account changed at the same moment | Let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its two tabs (open, decided) and its filters; the page of a case: the copies, the item's state with a link
  to its page, the owner with a link to theirs and to every case about them (`ownerUserId`), the reports, the conversation of a
  message, the buttons; one dialog per decision. The number of open cases on the menu entry.
- **States:** loading, empty ("nothing to look at"), error (with a retry), success; decided; text withheld; text erased; no text at all.
- **Permissions:** the menu entry needs `REPORTS_VIEW`; the conversation needs `REPORTED_CONVERSATIONS_VIEW`; the buttons follow
  [who may do what](#who-may-do-what) ([staff-and-permissions.md](staff-and-permissions.md)).
- **Translation keys** (admin-dash fr, en): one text per item type, reason, state and action, one per error code of this page
  (`REPORT_CASE_DECIDED`, `REPORT_NOT_HIDEABLE`), and the shared error texts of [basics.md](basics.md). Suggested names:
  `REPORT_CASE.ERROR.<CODE>` and `REPORT_CASE.<KEY>`.
- **Rules to respect:** load the conversation only when the person asks for it, and do not reload the page of a message case by itself,
  because each reading is recorded: say so on the page. Say next to the reason of "hide" that the author reads it. Ask before suspending. Show `copies` next to a
  link to the item of today, so that staff see what changed; do not compare the two texts in the app.

## What changed for existing screens

Nothing breaks: this is new. The [audit log](audit-log.md) now also holds readings of a reported message and its conversation, with the method `GET`.
