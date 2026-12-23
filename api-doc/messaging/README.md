# Messaging and support conversations

Step 3.7. Source: `modules/messaging/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md). Support agents' accounts: [../support/README.md](../support/README.md).

Two kinds of conversation share one shape:

- **`DIRECT`**: a client and an artisan or guide. One conversation per pair, kept for good.
- **`SUPPORT`**: a client, artisan or guide and the MarocSphere support team. At most one
  **open** per user; once an agent closes it, the user opens a new one.

There is no push: poll for new messages with `after` (see [Reading messages](#reading-messages))
and watch the `MESSAGE_RECEIVED` [notification](../notifications/README.md).

---

## Direct conversations

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/conversations?page=&limit=` | CLIENT | Mine, most recent activity first |
| `POST /api/client/conversations` | CLIENT | Find or start the one with an artisan or guide |
| `GET /api/client/conversations/{id}` | CLIENT | One |
| `GET /api/client/conversations/{id}/messages?before=&after=&limit=` | CLIENT | Its messages; marks it read |
| `POST /api/client/conversations/{id}/messages` | CLIENT | Write |
| `GET /api/artisan/conversations…` and `/api/guide/conversations…` | ARTISAN, GUIDE | The same five, from the provider's side |

### Who may start one (D-58)

- **A client** may write to any artisan or guide **on the marketplace** (a guide listed, an
  artisan enabled):

  ```json
  POST /api/client/conversations
  { "providerType": "GUIDE", "providerId": "5eed00040000000000000001" }
  ```

- **An artisan or guide** may write first only to a client **who booked them** (any reservation
  of one of their offerings, whatever became of it), or, for an artisan, **who paid an order from
  them** (3.13). Otherwise they wait for the client and
  answer:

  ```json
  POST /api/guide/conversations
  { "clientId": "5eed00020000000000000001" }
  ```

  `clientId` is the client's profile id, as in a booking's `client.id`.

`POST` answers **`201`** when it started the conversation and **`200`** when it already existed
(it never makes a second one). Nothing is sent until the first message. Once a conversation
exists, either side may reopen it, even if the provider has since left the marketplace.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | `providerType` missing or not `ARTISAN` / `GUIDE`, an id that is not an id |
| `404 NOT_FOUND` | No such artisan, guide or client, or the artisan or guide is not on the marketplace |
| `409 MESSAGING_NOT_ALLOWED` | The provider tried to start one with a client who never booked them (nor ordered from the artisan) |

### A conversation

```json
{
  "id": "5eed000e0000000000000001",
  "type": "DIRECT",
  "with": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Alaoui" },
  "lastMessagePreview": "Parfait, à samedi !",
  "lastMessageAt": "2026-12-22T09:14:00Z",
  "lastMessageMine": false,
  "unread": 1,
  "open": true,
  "closedAt": null,
  "createdAt": "2026-12-21T17:40:00Z"
}
```

- `with` is the other side: `type` `ARTISAN`, `GUIDE` or `CLIENT`, and their **profile** id (the
  one the public pages and bookings use). `name` is `null` once their account is closed.
- `unread` counts the messages **I** have not read. It goes back to `0` when I read the
  messages (`GET …/messages`) or write.
- `lastMessagePreview`: the latest message on one line, cut at 120 characters with `…`; `null`
  before the first message. `lastMessageMine`: I wrote it.
- `open` is always `true` for a direct conversation; `closedAt` is for support.
- The list is ordered by the latest activity (a message, or the start).

---

## Support, for the user

Clients, artisans and guides (other roles: `403 AUTH_FORBIDDEN`):

| Endpoint | What |
|---|---|
| `POST /api/account/support/conversations` | My open support conversation, or a new one: `201` new, `200` found |
| `GET /api/account/support/conversations/{id}` | One of mine, open or closed |
| `GET /api/account/support/conversations/{id}/messages?before=&after=&limit=` | Its messages; marks it read |
| `POST /api/account/support/conversations/{id}/messages` | Write |

A "Contact support" button calls `POST` (no body) and opens what it answers. The conversation
looks like a direct one, with `type: "SUPPORT"` and `with.type: "SUPPORT"`. `with.id` and
`with.name` stay `null` until an agent answers, then show that agent. When an agent closes it,
`open` becomes `false` and `closedAt` is set. Writing then answers
`409 SUPPORT_CONVERSATION_CLOSED`: call `POST` again to start a new one.

There is no list of past support conversations. Keep the `id` to show a closed one again.

---

## Support, for the agents

A **shared inbox** (D-58): every agent sees the open requests nobody has taken. **The first agent
to answer takes it**, and only they write in it afterwards.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/support/conversations?view=&page=&limit=` | SUPPORT | A list, most recent activity first |
| `GET /api/support/conversations/{id}` | SUPPORT | Any one |
| `GET /api/support/conversations/{id}/messages?before=&after=&limit=` | SUPPORT | Its messages |
| `POST /api/support/conversations/{id}/messages` | SUPPORT | Answer: takes it if nobody has |
| `POST /api/support/conversations/{id}/close` | SUPPORT | Close it |

`view`:

| `view` | Lists |
|---|---|
| `QUEUE` | Open, nobody has taken it, with at least one message (opening the chat alone is not a question) |
| `MINE` (default) | Open, taken by me |
| `CLOSED` | Closed, and I had it or closed it |

```json
{
  "id": "5eed000e0000000000000002",
  "requester": { "role": "CLIENT", "userId": "5eed00010000000000000005", "name": "Sara Idrissi", "email": "client2@example.com" },
  "agent": null,
  "lastMessagePreview": "Bonjour, je n'arrive pas à modifier ma réservation…",
  "lastMessageAt": "2026-12-22T08:02:00Z",
  "lastMessageFromSupport": false,
  "unread": 1,
  "open": true,
  "closedAt": null,
  "createdAt": "2026-12-22T08:02:00Z"
}
```

- `agent` (`id`, `userId`, `name`) is who took it; `null` while it is in the queue.
- `unread` counts the requester's messages that support has not read. Reading the messages clears
  it only for the agent who has the conversation, or while nobody has it, so a colleague looking
  does not hide it from its owner.
- Any agent may read any conversation, taken or not.
- **Closing**: the agent who has it, or any agent while nobody has it (spam, a duplicate). The
  requester gets a `SUPPORT_CONVERSATION_CLOSED` notification.
- An agent who is suspended or whose account is closed gives their open conversations back to the
  queue. A user who closes their account has their open conversation closed.

| Status | When |
|---|---|
| `409 SUPPORT_CONVERSATION_TAKEN` | Another agent has it (writing or closing) |
| `409 SUPPORT_CONVERSATION_CLOSED` | It is closed |
| `409 ACCOUNT_CLOSED` | The requester closed their account |

---

## Reading messages

The same for every `…/messages` route above.

```json
{
  "id": "5eed000f0000000000000003",
  "conversationId": "5eed000e0000000000000001",
  "senderRole": "GUIDE",
  "senderName": "Hassan Alaoui",
  "mine": false,
  "body": "Parfait, à samedi !",
  "createdAt": "2026-12-22T09:14:00Z"
}
```

`mine`: I sent it. For agents, `mine` means sent by support, whichever agent wrote it.
`senderName` is the sender's current name, `null` once their account is closed.

**Always oldest first**, at most `limit` (1–100, default 50):

| Query | Gives |
|---|---|
| (none) | The latest `limit` messages: open the conversation with this |
| `after=<message id>` | The ones after it, oldest first: **poll** with the id of the last one shown |
| `before=<message id>` | The `limit` just before it: **scroll back** with the id of the first one shown |

A page with fewer than `limit` messages from `before` means the start is reached. `before` and
`after` together, or an id that is not a message of this conversation, is a
`400 VALIDATION_ERROR` on that field. These lists carry no `meta`.

Reading marks the conversation read for my side (see the support rule above).

## Writing

```json
POST …/messages
{ "body": "Bonjour, est-ce que la visite est possible en anglais ?" }
```

`201` with the message as above. `body`: 1–4000 characters once trimmed. Writing to someone whose
account is closed answers `409 ACCOUNT_CLOSED`. A suspended person still receives messages and
reads them once reactivated.

**Notifications.** The recipient gets one `MESSAGE_RECEIVED` notification when a message arrives
and they had nothing unread in that conversation. The messages that follow before they read add
none, so a burst of messages does not flood the bell. Messages from support show as
*Le support MarocSphere*. A request in the support queue notifies no one: agents watch the
`QUEUE` list.
