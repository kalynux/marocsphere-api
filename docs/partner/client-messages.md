# Messages with clients

> For: partner-dash (artisans and guides). Added 2026-12-25 (P1.0), last changed 2026-12-26 (P1.10).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients write to artisans and guides, who answer here. An artisan or guide may write first only to a client
who paid for a booking with them, or an order from them. The same addresses exist for guides, with
`/api/guide` instead of `/api/artisan`. Writing to MarocSphere is in [support-chat.md](support-chat.md).

**Screens that need it:** inbox, one conversation, "Write to the client" on a booking or an order.

## The flow

1. The inbox → [`GET /api/artisan/conversations`](#get-apiartisanconversations-and-get-apiguideconversations), with the unread counts.
2. One opens → [`GET /api/artisan/conversations/{id}/messages`](#get-apiartisanconversationsidmessages-and-get-apiguideconversationsidmessages) → the latest messages; the page polls with `after`.
3. They answer → [`POST /api/artisan/conversations/{id}/messages`](#post-apiartisanconversationsidmessages-and-post-apiguideconversationsidmessages).
4. From a booking or an order → [`POST /api/artisan/conversations`](#post-apiartisanconversations-and-post-apiguideconversations) with its `client.id` → the conversation, new or existing.

## A conversation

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
  "id": "5eed000e0000000000000001",
  "type": "DIRECT",
  "with": { "type": "CLIENT", "id": "5eed00020000000000000001", "name": "Sophie Martin" },
  "lastMessagePreview": "Est-ce que la visite est possible en anglais ?",
  "lastMessageAt": "2026-12-25T10:24:43.069Z",
  "lastMessageMine": false,
  "unread": 2,
  "open": true,
  "closedAt": null,
  "createdAt": "2026-12-25T10:24:28.053Z"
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
  "id": "6b2e446b30a1b2a0d4b9fe49",
  "conversationId": "5eed000e0000000000000001",
  "senderRole": "CLIENT",
  "senderName": "Sophie Martin",
  "mine": false,
  "body": "Est-ce que la visite est possible en anglais ?",
  "createdAt": "2026-12-25T10:24:43.069Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/conversations` and `GET /api/guide/conversations`](#get-apiartisanconversations-and-get-apiguideconversations) | My conversations. |
| [`POST /api/artisan/conversations` and `POST /api/guide/conversations`](#post-apiartisanconversations-and-post-apiguideconversations) | Opens my conversation with a client: `201` when it was started, `200` when it already existed. |
| [`GET /api/artisan/conversations/{id}` and `GET /api/guide/conversations/{id}`](#get-apiartisanconversationsid-and-get-apiguideconversationsid) | One of my conversations. |
| [`GET /api/artisan/conversations/{id}/messages` and `GET /api/guide/conversations/{id}/messages`](#get-apiartisanconversationsidmessages-and-get-apiguideconversationsidmessages) | Its messages. |
| [`POST /api/artisan/conversations/{id}/messages` and `POST /api/guide/conversations/{id}/messages`](#post-apiartisanconversationsidmessages-and-post-apiguideconversationsidmessages) | Writes a message. |

### `GET /api/artisan/conversations` and `GET /api/guide/conversations`

My conversations.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/guide/conversations HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a conversation](#a-conversation) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed000e0000000000000001",
      "type": "DIRECT",
      "with": { "type": "CLIENT", "id": "5eed00020000000000000001", "name": "Sophie Martin" },
      "lastMessagePreview": "Est-ce que la visite est possible en anglais ?",
      "lastMessageAt": "2026-12-25T10:24:43.069Z",
      "lastMessageMine": false,
      "unread": 2,
      "open": true,
      "closedAt": null,
      "createdAt": "2026-12-25T10:24:28.053Z"
    }
  ],
  "meta": { "total": 1, "page": 1, "limit": 20, "pages": 1 }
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

### `POST /api/artisan/conversations` and `POST /api/guide/conversations`

Opens my conversation with a client: `201` when it was started, `200` when it already existed.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 30 new conversations an hour per account; finding one that already exists is free ([basics.md](basics.md#limits)) |
| Side effects | None: nothing is sent until the first message |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `clientId` | string | yes | not blank | — | The client's profile id, as in a booking's or an order's `client.id` |

**Example request**

```http
POST /api/artisan/conversations HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "clientId": "5eed00020000000000000001" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a conversation](#a-conversation) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4c",
    "type": "DIRECT",
    "with": { "type": "CLIENT", "id": "5eed00020000000000000001", "name": "Sophie Martin" },
    "lastMessagePreview": null,
    "lastMessageAt": null,
    "lastMessageMine": false,
    "unread": 0,
    "open": true,
    "closedAt": null,
    "createdAt": "2026-12-25T10:24:43.270Z"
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
| 404 | `NOT_FOUND` | No such client | A not-found state, with a way back |
| 409 | `MESSAGING_NOT_ALLOWED` | This client never booked me nor ordered from me | "They must write to you first" |
| 429 | `RATE_LIMITED` | Too many new conversations | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

Example, `409 MESSAGING_NOT_ALLOWED`:

```json
{
  "success": false,
  "requestId": "727303ab-b65a-4070-b5d3-a482b7803d32",
  "error": {
    "code": "MESSAGING_NOT_ALLOWED",
    "message": "You can write first only to a client who booked you or ordered from you; they can write to you",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/artisan/conversations/{id}` and `GET /api/guide/conversations/{id}`

One of my conversations.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Example request**

```http
GET /api/guide/conversations/5eed000e0000000000000001 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a conversation](#a-conversation) |

```json
{
  "success": true,
  "data": {
    "id": "5eed000e0000000000000001",
    "type": "DIRECT",
    "with": { "type": "CLIENT", "id": "5eed00020000000000000001", "name": "Sophie Martin" },
    "lastMessagePreview": "Est-ce que la visite est possible en anglais ?",
    "lastMessageAt": "2026-12-25T10:24:43.069Z",
    "lastMessageMine": false,
    "unread": 2,
    "open": true,
    "closedAt": null,
    "createdAt": "2026-12-25T10:24:28.053Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the inbox |

**Paging and sorting:** not a list.

### `GET /api/artisan/conversations/{id}/messages` and `GET /api/guide/conversations/{id}/messages`

Its messages.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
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
GET /api/guide/conversations/5eed000e0000000000000001/messages?limit=1 HTTP/1.1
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
      "id": "6b2e446b30a1b2a0d4b9fe49",
      "conversationId": "5eed000e0000000000000001",
      "senderRole": "CLIENT",
      "senderName": "Sophie Martin",
      "mine": false,
      "body": "Est-ce que la visite est possible en anglais ?",
      "createdAt": "2026-12-25T10:24:43.069Z"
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
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the inbox |

**Paging and sorting:** oldest first. Without a cursor, the latest `limit` messages. Fewer than `limit` messages from `before` means the start is reached. No `meta`.

### `POST /api/artisan/conversations/{id}/messages` and `POST /api/guide/conversations/{id}/messages`

Writes a message.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN` (`/api/artisan/…`) or `GUIDE` (`/api/guide/…`), for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 20 messages a minute per account, support chat included ([basics.md](basics.md#limits)) |
| Side effects | The client is notified, unless they already have an unread message in it |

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
POST /api/guide/conversations/5eed000e0000000000000001/messages HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "body": "Oui, bien sûr." }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a message](#a-message) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446b30a1b2a0d4b9fe4a",
    "conversationId": "5eed000e0000000000000001",
    "senderRole": "GUIDE",
    "senderName": "Hassan Idrissi",
    "mine": true,
    "body": "Oui, bien sûr.",
    "createdAt": "2026-12-25T10:24:43.212Z"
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
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the inbox |
| 409 | `ACCOUNT_CLOSED` | The client closed their account | Say so, and hide the box |
| 429 | `RATE_LIMITED` | Too many messages | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)); keep the text in the box |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the inbox, the conversation, the button on bookings and orders.
- **States:** loading, empty, error (with a retry), success; no conversation yet.
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ACCOUNT_CLOSED`, `MESSAGING_NOT_ALLOWED`), and the texts of the
  screens. Suggested names: `MESSAGE.ERROR.<CODE>` and `MESSAGE.<KEY>`.
- **Rules to respect:** poll only while the page is on the screen; keep the text until the server answered `201`.

## What changed for existing screens

Nothing: this document describes the API as it already is.
