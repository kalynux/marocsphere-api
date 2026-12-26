# Contacting support

> For: the landing site (clients) and partner-dash (artisans, guides). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client, an artisan or a guide writes to MarocSphere's support team in a chat. They have one open
conversation at a time; once support closes it, a new one can be started. There is no list of past
support conversations: keep an `id` to show a closed one again.

**Screens that need it:** "Contact support" button, the support chat.

## The flow

1. The person presses "Contact support" → [`POST /api/account/support/conversations`](#post-apiaccountsupportconversations) → their open conversation, or a new one.
2. The chat opens → [`GET /api/account/support/conversations/{id}/messages`](#get-apiaccountsupportconversationsidmessages) → the messages; the app polls with `after` every few seconds while the page is open.
3. They write → [`POST /api/account/support/conversations/{id}/messages`](#post-apiaccountsupportconversationsidmessages) → the message appears.
4. Support closes the conversation (`open` is `false`, and a `SUPPORT_CONVERSATION_CLOSED` notification arrives) → the chat shows "closed" and a button that starts a new one with step 1.

## The conversation

As the person sees it. `with` is the support team: its `id` and `name` stay `null` until an agent answers.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `type` | string | no | `DIRECT` or `SUPPORT` |
| `with` | object | no | Who is on the other side |
| `with.type` | string | no | `CLIENT`, `ARTISAN`, `GUIDE` or `SUPPORT` |
| `with.id` | string | yes | Their profile id; `null` for support before an agent answers |
| `with.name` | string | yes | Name; `null` once their account is closed, or for support before an agent answers |
| `lastMessagePreview` | string | yes | Start of the last message (120 characters); `null` before the first |
| `lastMessageAt` | string (UTC time) | yes | When it was sent |
| `lastMessageMine` | boolean | no | Whether I sent it |
| `unread` | integer | no | Messages I have not read |
| `open` | boolean | no | `false` once support closed it; always `true` for a direct conversation |
| `closedAt` | string (UTC time) | yes | When support closed it |
| `createdAt` | string (UTC time) | no | When it was started |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe4d",
  "type": "SUPPORT",
  "with": { "type": "SUPPORT", "id": "5eed00060000000000000001", "name": "Salma Support" },
  "lastMessagePreview": "Bonjour Amina, de quelle réservation s’agit-il ?",
  "lastMessageAt": "2026-12-25T10:24:43.538Z",
  "lastMessageMine": false,
  "unread": 1,
  "open": true,
  "closedAt": null,
  "createdAt": "2026-12-25T10:24:43.357Z"
}
```

## A message

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `conversationId` | string | no | The conversation |
| `senderRole` | string | no | The sender's role: `CLIENT`, `ARTISAN`, `GUIDE` or `SUPPORT` |
| `senderName` | string | yes | The sender's name; `null` once their account is closed |
| `mine` | boolean | no | Whether my side sent it |
| `body` | string | no | The text |
| `createdAt` | string (UTC time) | no | When it was sent |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe4e",
  "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
  "senderRole": "CLIENT",
  "senderName": "Amina Tazi",
  "mine": true,
  "body": "Bonjour, je n’arrive pas à modifier ma réservation.",
  "createdAt": "2026-12-25T10:24:43.391Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/account/support/conversations`](#post-apiaccountsupportconversations) | My open support conversation, or a new one: `201` when it was started, `200` when it already existed. |
| [`GET /api/account/support/conversations/{id}`](#get-apiaccountsupportconversationsid) | One of my support conversations, open or closed. |
| [`GET /api/account/support/conversations/{id}/messages`](#get-apiaccountsupportconversationsidmessages) | Its messages. |
| [`POST /api/account/support/conversations/{id}/messages`](#post-apiaccountsupportconversationsidmessages) | Writes to support. |

### `POST /api/account/support/conversations`

My open support conversation, or a new one: `201` when it was started, `200` when it already existed.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 5 new support conversations an hour per account; finding the open one is free ([basics.md](basics.md#limits)) |
| Side effects | None: support sees the conversation once it holds a message |

**Body:** none.

**Example request**

```http
POST /api/account/support/conversations HTTP/1.1
Host: api.marocsphere.com
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the conversation](#the-conversation) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4d",
    "type": "SUPPORT",
    "with": { "type": "SUPPORT", "id": null, "name": null },
    "lastMessagePreview": null,
    "lastMessageAt": null,
    "lastMessageMine": false,
    "unread": 0,
    "open": true,
    "closedAt": null,
    "createdAt": "2026-12-25T10:24:43.357Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Another role (staff do not contact support here) | "You cannot do this" |
| 409 | `CONFLICT` | Two requests started one at the same moment | Send it again |
| 429 | `RATE_LIMITED` | Too many new support conversations | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** not a list.

### `GET /api/account/support/conversations/{id}`

One of my support conversations, open or closed.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE`, for their own |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Example request**

```http
GET /api/account/support/conversations/6b2e446b30a1b2a0d4b9fe4d HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the conversation](#the-conversation) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4d",
    "type": "SUPPORT",
    "with": { "type": "SUPPORT", "id": "5eed00060000000000000001", "name": "Salma Support" },
    "lastMessagePreview": "Bonjour Amina, de quelle réservation s’agit-il ?",
    "lastMessageAt": "2026-12-25T10:24:43.538Z",
    "lastMessageMine": false,
    "unread": 1,
    "open": true,
    "closedAt": null,
    "createdAt": "2026-12-25T10:24:43.357Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 404 | `NOT_FOUND` | No such conversation of mine | Start again with a new one |

**Paging and sorting:** not a list.

### `GET /api/account/support/conversations/{id}/messages`

Its messages.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE`, for their own |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Marks the conversation read for me |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `before` | string | no | none | a message id of this conversation; not with `after` | The messages just before it: scroll back with the id of the first one shown |
| `after` | string | no | none | a message id of this conversation; not with `before` | The messages after it: poll with the id of the last one shown |
| `limit` | integer | no | 50 | 1 to 100 | Most messages to answer |

**Example request**

```http
GET /api/account/support/conversations/6b2e446b30a1b2a0d4b9fe4d/messages HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a message](#a-message) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446b30a1b2a0d4b9fe4e",
      "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
      "senderRole": "CLIENT",
      "senderName": "Amina Tazi",
      "mine": true,
      "body": "Bonjour, je n’arrive pas à modifier ma réservation.",
      "createdAt": "2026-12-25T10:24:43.391Z"
    },
    {
      "id": "6b2e446b30a1b2a0d4b9fe4f",
      "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
      "senderRole": "SUPPORT",
      "senderName": "Salma Support",
      "mine": false,
      "body": "Bonjour Amina, de quelle réservation s’agit-il ?",
      "createdAt": "2026-12-25T10:24:43.538Z"
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `before` and `after` together, a cursor that is not a message of this conversation, or `limit` out of range | Reload the conversation from the start |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 404 | `NOT_FOUND` | No such conversation of mine | Start again with a new one |

**Paging and sorting:** oldest first. Without a cursor, the latest `limit` messages. Fewer than `limit` messages from `before` means the start is reached. No `meta`.

### `POST /api/account/support/conversations/{id}/messages`

Writes to support.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT`, `ARTISAN` or `GUIDE`, for their own |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 20 messages a minute per account, support chat included ([basics.md](basics.md#limits)) |
| Side effects | The conversation enters the support team's queue, or goes to the agent who has it |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `body` | string | yes | not blank, ≤ 4 000 characters | — | The message; spaces around it are removed |

**Example request**

```http
POST /api/account/support/conversations/6b2e446b30a1b2a0d4b9fe4d/messages HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "body": "Bonjour, je n’arrive pas à modifier ma réservation." }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a message](#a-message) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4e",
    "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
    "senderRole": "CLIENT",
    "senderName": "Amina Tazi",
    "mine": true,
    "body": "Bonjour, je n’arrive pas à modifier ma réservation.",
    "createdAt": "2026-12-25T10:24:43.391Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 404 | `NOT_FOUND` | No such conversation of mine | Start again with a new one |
| 409 | `SUPPORT_CONVERSATION_CLOSED` | Support closed it | Offer to start a new one; keep the text |
| 429 | `RATE_LIMITED` | Too many messages | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)); keep the text in the box |

Example, `409 SUPPORT_CONVERSATION_CLOSED`:

```json
{
  "success": false,
  "requestId": "0538e425-4975-48fd-8947-433e76d1b504",
  "error": {
    "code": "SUPPORT_CONVERSATION_CLOSED",
    "message": "This conversation is closed: open a new one to write again",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the button and the chat.
- **States:** loading, empty, error (with a retry), success; no message yet, closed.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`SUPPORT_CONVERSATION_CLOSED`), and the texts of the
  screens. Suggested names: `SUPPORT.ERROR.<CODE>` and `SUPPORT.<KEY>`.
- **Rules to respect:** poll only while the chat is on the screen; keep the text in the box until the server answered `201`.

## What changed for existing screens

Nothing: this document describes the API as it already is.
