# The support inbox

> For: admin-dash (support agents). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients, artisans and guides write to MarocSphere; the support agents answer from one shared inbox. The
first agent who answers takes the conversation, and only they write in it afterwards. The inbox belongs to
the role `SUPPORT`: no other staff can open it, whatever their permissions.

**Screens that need it:** inbox with three tabs (queue, mine, closed), one conversation.

## The flow

1. The inbox opens → [`GET /api/support/conversations`](#get-apisupportconversations) with `view=QUEUE`, `MINE` or `CLOSED`.
2. An agent opens one → [`GET /api/support/conversations/{id}/messages`](#get-apisupportconversationsidmessages) → the messages; the page polls with `after`.
3. They answer → [`POST /api/support/conversations/{id}/messages`](#post-apisupportconversationsidmessages) → the conversation is theirs.
4. Someone was faster (`SUPPORT_CONVERSATION_TAKEN`) → reload, and show who has it.
5. It is solved → [`POST /api/support/conversations/{id}/close`](#post-apisupportconversationsidclose) → the person is told.

## Unread messages

`unread` counts what the person wrote and support has not read. Reading clears it only for the agent who has
the conversation, or while nobody has it: a colleague who looks does not hide it from its owner.

## A support conversation

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `requester` | object | no | Who asks |
| `requester.role` | string | no | `CLIENT`, `ARTISAN` or `GUIDE` |
| `requester.userId` | string | no | Their account id |
| `requester.name` | string | yes | Name; `null` once the account is closed |
| `requester.email` | string | yes | Email address |
| `agent` | object | yes | The agent who took it; `null` while it is in the queue |
| `agent.id` | string | no | The agent's profile id |
| `agent.userId` | string | no | Their account id |
| `agent.name` | string | yes | Name; `null` once the account is closed |
| `lastMessagePreview` | string | yes | Start of the last message (120 characters) |
| `lastMessageAt` | string (UTC time) | yes | When it was sent |
| `lastMessageFromSupport` | boolean | no | Whether support sent it |
| `unread` | integer | no | Messages of the requester support has not read |
| `open` | boolean | no | `false` once closed |
| `closedAt` | string (UTC time) | yes | When it was closed |
| `createdAt` | string (UTC time) | no | When it was started |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe4d",
  "requester": {
    "role": "CLIENT",
    "userId": "6b2e445f30a1b2a0d4b9fdd3",
    "name": "Amina Tazi",
    "email": "amina.tazi@example.com"
  },
  "agent": null,
  "lastMessagePreview": "Bonjour, je n’arrive pas à modifier ma réservation.",
  "lastMessageAt": "2026-12-25T10:24:43.391Z",
  "lastMessageFromSupport": false,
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
| `mine` | boolean | no | Whether support sent it, whichever agent wrote it |
| `body` | string | no | The text |
| `createdAt` | string (UTC time) | no | When it was sent |

```json
{
  "id": "6b2e446b30a1b2a0d4b9fe4e",
  "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
  "senderRole": "CLIENT",
  "senderName": "Amina Tazi",
  "mine": false,
  "body": "Bonjour, je n’arrive pas à modifier ma réservation.",
  "createdAt": "2026-12-25T10:24:43.391Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/support/conversations`](#get-apisupportconversations) | One tab of the inbox. |
| [`GET /api/support/conversations/{id}`](#get-apisupportconversationsid) | Any support conversation, taken or not. |
| [`GET /api/support/conversations/{id}/messages`](#get-apisupportconversationsidmessages) | Its messages. |
| [`POST /api/support/conversations/{id}/messages`](#post-apisupportconversationsidmessages) | Answers; takes the conversation if nobody has it. |
| [`POST /api/support/conversations/{id}/close`](#post-apisupportconversationsidclose) | Closes it: the agent who has it, or any agent while nobody has it. |

### `GET /api/support/conversations`

One tab of the inbox.

| | |
|---|---|
| Who may call it | A signed-in `SUPPORT` agent |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `view` | string (one of) | no | `MINE` | `QUEUE` (open, not taken, with a message), `MINE` (open, taken by me), `CLOSED` (closed, and I had it or closed it) | The tab |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/support/conversations?view=QUEUE&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a support conversation](#a-support-conversation) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446b30a1b2a0d4b9fe4d",
      "requester": {
        "role": "CLIENT",
        "userId": "6b2e445f30a1b2a0d4b9fdd3",
        "name": "Amina Tazi",
        "email": "amina.tazi@example.com"
      },
      "agent": null,
      "lastMessagePreview": "Bonjour, je n’arrive pas à modifier ma réservation.",
      "lastMessageAt": "2026-12-25T10:24:43.391Z",
      "lastMessageFromSupport": false,
      "unread": 1,
      "open": true,
      "closedAt": null,
      "createdAt": "2026-12-25T10:24:43.357Z"
    }
  ],
  "meta": { "total": 2, "page": 1, "limit": 1, "pages": 2 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` is below 1, or `limit` is not 1 to 100 | A bug in the app: show a generic error |
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |

**Paging and sorting:** paged; most recent activity first.

### `GET /api/support/conversations/{id}`

Any support conversation, taken or not.

| | |
|---|---|
| Who may call it | A signed-in `SUPPORT` agent |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Example request**

```http
GET /api/support/conversations/6b2e446b30a1b2a0d4b9fe4d HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support conversation](#a-support-conversation) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4d",
    "requester": {
      "role": "CLIENT",
      "userId": "6b2e445f30a1b2a0d4b9fdd3",
      "name": "Amina Tazi",
      "email": "amina.tazi@example.com"
    },
    "agent": null,
    "lastMessagePreview": "Bonjour, je n’arrive pas à modifier ma réservation.",
    "lastMessageAt": "2026-12-25T10:24:43.391Z",
    "lastMessageFromSupport": false,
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
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such support conversation | Back to the inbox |

**Paging and sorting:** not a list.

### `GET /api/support/conversations/{id}/messages`

Its messages.

| | |
|---|---|
| Who may call it | A signed-in `SUPPORT` agent |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Marks it read, when I have it or nobody has |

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
GET /api/support/conversations/6b2e446b30a1b2a0d4b9fe4d/messages HTTP/1.1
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
      "mine": false,
      "body": "Bonjour, je n’arrive pas à modifier ma réservation.",
      "createdAt": "2026-12-25T10:24:43.391Z"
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
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such support conversation | Back to the inbox |

**Paging and sorting:** oldest first. Without a cursor, the latest `limit` messages. Fewer than `limit` messages from `before` means the start is reached. No `meta`.

### `POST /api/support/conversations/{id}/messages`

Answers; takes the conversation if nobody has it.

| | |
|---|---|
| Who may call it | A signed-in `SUPPORT` agent |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person is notified, unless they already have an unread message in it |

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
POST /api/support/conversations/6b2e446b30a1b2a0d4b9fe4d/messages HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "body": "Bonjour Amina, de quelle réservation s’agit-il ?" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a message](#a-message) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4f",
    "conversationId": "6b2e446b30a1b2a0d4b9fe4d",
    "senderRole": "SUPPORT",
    "senderName": "Salma Support",
    "mine": true,
    "body": "Bonjour Amina, de quelle réservation s’agit-il ?",
    "createdAt": "2026-12-25T10:24:43.538Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A field is missing or wrong: `details.fields` names each one | Show each message under its field |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such support conversation | Back to the inbox |
| 409 | `SUPPORT_CONVERSATION_TAKEN` | Another agent has it | Reload it, show their name |
| 409 | `SUPPORT_CONVERSATION_CLOSED` | It is closed | Reload it, hide the box |
| 409 | `ACCOUNT_CLOSED` | The person closed their account | Say so, and hide the box |

**Paging and sorting:** not a list.

### `POST /api/support/conversations/{id}/close`

Closes it: the agent who has it, or any agent while nobody has it.

| | |
|---|---|
| Who may call it | A signed-in `SUPPORT` agent |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The person is notified; writing again starts a new conversation |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Body:** none.

**Example request**

```http
POST /api/support/conversations/6b2e446b30a1b2a0d4b9fe4d/close HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a support conversation](#a-support-conversation) |
| `message` | string | no | `"Conversation closed"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4d",
    "requester": {
      "role": "CLIENT",
      "userId": "6b2e445f30a1b2a0d4b9fdd3",
      "name": "Amina Tazi",
      "email": "amina.tazi@example.com"
    },
    "agent": {
      "id": "5eed00060000000000000001",
      "userId": "5eed00010000000000000003",
      "name": "Salma Support"
    },
    "lastMessagePreview": "Bonjour Amina, de quelle réservation s’agit-il ?",
    "lastMessageAt": "2026-12-25T10:24:43.538Z",
    "lastMessageFromSupport": true,
    "unread": 0,
    "open": false,
    "closedAt": "2026-12-25T10:24:43.640Z",
    "createdAt": "2026-12-25T10:24:43.357Z"
  },
  "message": "Conversation closed"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such support conversation | Back to the inbox |
| 409 | `SUPPORT_CONVERSATION_TAKEN` | Another agent has it | Reload it, show their name |
| 409 | `SUPPORT_CONVERSATION_CLOSED` | Already closed | Reload it |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the three tabs, the conversation with who asks.
- **States:** loading, empty, error (with a retry), success; empty queue, taken by a colleague, closed.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `SUPPORT_CONVERSATION_CLOSED`, `SUPPORT_CONVERSATION_TAKEN`), and the texts of the
  screens. Suggested names: `SUPPORT_INBOX.ERROR.<CODE>` and `SUPPORT_INBOX.<KEY>`.
- **Rules to respect:** show the inbox only to the role `SUPPORT`; keep the text until the server answered `201`; ask for the queue about every minute.

## What changed for existing screens

Nothing: this document describes the API as it already is.
