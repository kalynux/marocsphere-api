# AI assistant

Step 3.9. Source: `modules/assistant/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

A client chats with the MarocSphere assistant. The answers come from an **n8n workflow** the API
calls (D-62); its contract is [N8N-CONTRACT.md](./N8N-CONTRACT.md). Until that workflow exists the
API runs with `AI_PROVIDER=fake`, which answers by repeating the message, so frontends can be built
now.

Every exchange is **kept**: the client's message and the reply are saved together once the
assistant has answered. The legacy chat kept nothing and the browser sent the history; now the API
reads the history from the database.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/assistant/conversations?page=&limit=` | CLIENT | Mine, the most recently active first |
| `GET /api/client/assistant/conversations/{id}` | CLIENT | One |
| `POST /api/client/assistant/conversations` | CLIENT | Start an empty one (optional `title`) |
| `PATCH /api/client/assistant/conversations/{id}` | CLIENT | Rename |
| `DELETE /api/client/assistant/conversations/{id}` | CLIENT | Delete it with all its messages |
| `GET /api/client/assistant/conversations/{id}/messages?before=&after=&limit=` | CLIENT | Its messages, oldest first |
| `POST /api/client/assistant/chat` | CLIENT | Send a message and get the reply |
| `POST /api/client/assistant/messages/{id}/itinerary` | CLIENT | Save a reply's trip draft as an itinerary |

Only clients use the assistant (the legacy chat was open to anyone). Another client's conversation
or message answers `404`. When the client's account closes, their conversations are deleted.

---

## Chatting

```http
POST /api/client/assistant/chat
{ "conversationId": "…", "message": "Que voir à Fès en deux jours ?" }
```

| Field | Rule |
|---|---|
| `message` | required, ≤ 4000 characters |
| `conversationId` | optional. Without it a **new conversation** starts with this message |

The call waits for the assistant, which can take up to a minute (`AI_ASSISTANT_TIMEOUT`). Show a
"typing" state, and do not send the next message before the answer.

```json
{
  "data": {
    "conversation": {
      "id": "…", "title": "Que voir à Fès en deux jours ?", "messageCount": 2,
      "lastMessageAt": "2026-12-23T10:00:04Z", "lastMessagePreview": "La médina de Fès el-Bali…",
      "createdAt": "2026-12-23T10:00:00Z"
    },
    "message": { "id": "…", "role": "USER", "body": "Que voir à Fès en deux jours ?", "sources": [],
                 "createdAt": "2026-12-23T10:00:00Z" },
    "reply": {
      "id": "…", "role": "ASSISTANT", "body": "La médina de Fès el-Bali…",
      "sources": ["…"], "intent": "recommendation",
      "itinerary": null, "savedItineraryId": null, "createdAt": "2026-12-23T10:00:04Z"
    }
  }
}
```

- `conversation.title` is **null** until the conversation is named. The first message names it
  (cut at 80 characters) unless the client gave a title first. Show "New conversation" meanwhile.
- `sources`: what the assistant drew on, as the workflow gives it (up to 20 texts). `intent`: the
  workflow's own label for the question (for example `recommendation`, `itinerary`). Both are for
  display or analytics only.
- The assistant gets the conversation's **last 20 messages** with each new one.

| Error | When |
|---|---|
| `400 VALIDATION_ERROR` | `message` empty or too long |
| `404 NOT_FOUND` | `conversationId` is not one of mine |
| `503 ASSISTANT_UNAVAILABLE` | The workflow failed, timed out or answered nothing usable. **Nothing was saved**: keep the text in the input box so the client can send it again |

## Trip drafts

A reply may carry an **`itinerary`**: a trip draft in the shape of
[`POST /api/client/itineraries`](../itineraries/README.md#saving) (title, days, stops). Show it
under the answer with a "Save as itinerary" button:

```http
POST /api/client/assistant/messages/{replyId}/itinerary        → 201, the itinerary
```

The itinerary is created through the same rules as one the client builds: every linked stop must
point at a landmark or at something on the marketplace (else `400 VALIDATION_ERROR` naming the
stop), and at most 100 itineraries (`409 ITINERARY_LIMIT_REACHED`). It is marked
`generatedByAi: true` and the client edits it like any other. The reply then shows
`savedItineraryId` (saving again makes another copy).

| Error | When |
|---|---|
| `409 ASSISTANT_NO_ITINERARY` | The message is the client's own, or a reply without a draft |

A draft the workflow sends in a shape the builder would refuse (an unknown stop kind, too many
days, no title) is dropped and logged; the reply text is still saved.

## Conversations

- `POST /conversations` with `{}` or `{ "title": "Été 2027" }` (≤ 120) → `201`. Sending to `/chat`
  without `conversationId` also starts one, so this is only needed for a "New conversation" button
  that shows an empty page first.
- `PATCH /conversations/{id}` with `{ "title": "…" }` (required, ≤ 120).
- The list item is the `conversation` object above; `lastMessagePreview` is the start of the last
  reply (≤ 120 characters).

## Messages

`GET /conversations/{id}/messages` answers messages **oldest first**, each as the `message` /
`reply` objects above:

- no cursor: the latest `limit` (default 50, at most 100);
- `before={messageId}`: the `limit` messages just before it (scrolling back);
- `after={messageId}`: those after it.

## Seed

client1 has one conversation, "Deux jours à Marrakech": two exchanges, the last reply with a
two-day draft at three seeded landmarks and a note.
