# The AI assistant

> For: the landing site (clients). Added 2026-12-25 (P1.0), last changed 2026-12-27 (P1.14).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client asks the MarocSphere assistant about their trip. Every exchange is kept. A reply may carry a
trip draft that the client saves as an itinerary with one button. Until the real assistant is connected,
the answers are canned: `simulated` holds `ASSISTANT` ([basics.md](basics.md)). The owner can also turn it off:
`disabled` holds `ASSISTANT`, and the site hides it.

**Screens that need it:** assistant page, floating chat.

## The flow

1. The client asks → [`POST /api/client/assistant/chat`](#post-apiclientassistantchat) → the reply, up to a minute later. Without a `conversationId`, a new conversation starts.
2. The list of conversations → [`GET /api/client/assistant/conversations`](#get-apiclientassistantconversations); one opens → [`GET /api/client/assistant/conversations/{id}/messages`](#get-apiclientassistantconversationsidmessages).
3. A reply has an `itinerary` → "Save this trip" → [`POST /api/client/assistant/messages/{id}/itinerary`](#post-apiclientassistantmessagesiditinerary) → the itinerary opens ([itineraries.md](itineraries.md)).
4. They rename → [`PATCH /api/client/assistant/conversations/{id}`](#patch-apiclientassistantconversationsid), or delete → [`DELETE /api/client/assistant/conversations/{id}`](#delete-apiclientassistantconversationsid).
5. The assistant does not answer (`ASSISTANT_UNAVAILABLE`) → nothing was saved: keep the text in the box.

## When the assistant is off

`disabled` holds `ASSISTANT` in `GET /api/public/platform` ([basics.md](basics.md)). Then:

- hide the chat, the list of conversations and every button that opens them; the rest of the client's home (map,
  bookings, itineraries) stays;
- do not call the routes of this page: they all answer `503 ASSISTANT_DISABLED`, reading or deleting an old
  conversation included. Nothing is deleted: the conversations are back when the assistant is;
- the itineraries saved from the assistant are ordinary itineraries: they stay ([itineraries.md](itineraries.md)).

Example, `503 ASSISTANT_DISABLED`:

```json
{
  "success": false,
  "requestId": "eb0a6645-e536-4277-a663-14d0fba5a5be",
  "error": {
    "code": "ASSISTANT_DISABLED",
    "message": "The assistant is turned off",
    "statusCode": 503
  }
}
```

## Trip drafts

`itinerary` has the shape the itinerary form sends: a title, days and stops ([itineraries.md](itineraries.md)).
Saving it follows the same rules, and marks the itinerary `generatedByAi`. Saving again makes another copy.

The assistant knows the last draft of the conversation: the client can write "change day 2", and the reply carries the
whole trip again, as a new draft. The app sends nothing more.

## A conversation with the assistant

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | yes | Name; `null` until the first message: show "New conversation" |
| `messageCount` | integer | no | Number of messages, both sides |
| `lastMessageAt` | string (UTC time) | yes | When the last one was sent |
| `lastMessagePreview` | string | yes | Start of the last reply (120 characters) |
| `createdAt` | string (UTC time) | no | When it was started |

```json
{
  "id": "6b2e446c30a1b2a0d4b9fe54",
  "title": "Que voir à Fès en deux jours ?",
  "messageCount": 2,
  "lastMessageAt": "2026-12-25T10:24:44.299Z",
  "lastMessagePreview": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
  "createdAt": "2026-12-25T10:24:44.298Z"
}
```

## A message

The example is a reply with a trip draft.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `role` | string | no | `USER` (the client) or `ASSISTANT` |
| `body` | string | no | The text |
| `sources` | string array | no | What the assistant drew on, as texts; empty for the client's messages |
| `intent` | string | yes | The assistant's own label for the question, for statistics only |
| `itinerary` | object | yes | A trip draft, on a reply that proposes one ([trip draft](#trip-drafts)) |
| `itinerary.title` | string | no | Title |
| `itinerary.startDate` | string (`yyyy-MM-dd`) | yes | Date of the first day |
| `itinerary.notes` | string | yes | Notes on the whole trip |
| `itinerary.days[]` | array of objects | yes | The days, in order |
| `itinerary.days[].city` | string | yes | City of the day |
| `itinerary.days[].note` | string | yes | Note on the day |
| `itinerary.days[].stops[]` | array of objects | yes | The stops, in order |
| `itinerary.days[].stops[].kind` | string | no | What the stop is; `NOTE` is a free text |
| `itinerary.days[].stops[].refId` | string | yes | The id of its target; `null` for a `NOTE` |
| `itinerary.days[].stops[].title` | string | yes | The text of a `NOTE`; a linked stop may have none |
| `itinerary.days[].stops[].time` | string | yes | `HH:mm` |
| `itinerary.days[].stops[].note` | string | yes | A note on the stop |
| `places` | array | no | The points of the reply for the map, in the order to follow: `kind`, `refId`, `name`, `city`, `latitude`, `longitude`, `day` (of the itinerary, from 1, or null), `verified` (false: found on OpenStreetMap, not checked), `directions` and `hours` (an artisan's or a guide's own words, or null). An artisan's or a guide's point is there only while they show it, in old replies too. Empty when there are none |
| `products` | array | no | The products the reply proposes, each as a [marketplace card](products.md): today's price and stock, link to its page with `id`. One that left the marketplace is gone, from old replies too. Empty when there are none |
| `links` | array | no | What the reply can open, as buttons, in order: `kind`, `refId`, `name`, `city`, `group`. For `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `COOPERATIVE`, `DEPARTURE` and `TRAVEL_GROUP`: the item's page, by `refId`; for `PASSPORT`, by its number (D-217). For `GROUP`: the group's page, by `group.slug`, with `group.name` in the three languages. For `PAGE`: the client's own page whose code is `refId` (`BOOKINGS`, `ORDERS`, `CART`, `FAVORITES`, `MESSAGES`, `SUPPORT`, `ITINERARIES`, `COMMUNITY`, `POSTS`, `PROFILE`, `DEPARTURES`, `MY_DEPARTURES`, `TRAVEL_GROUPS`, `COOPERATIVES`, `PARTNERS`: how to work with MarocSphere), under your own words; ignore a code you do not know. What left the site is gone, from old replies too. Empty when there are none |
| `savedItineraryId` | string | yes | The itinerary it was last saved as |
| `createdAt` | string (UTC time) | no | When it was sent |

```json
{
  "id": "5eed00120000000000000004",
  "role": "ASSISTANT",
  "body": "Voici une proposition sur deux jours : la médina et la Koutoubia le premier jour, le jardin Majorelle le second. Vous pouvez l'enregistrer comme itinéraire.",
  "sources": ["MarocSphere"],
  "intent": "itinerary",
  "itinerary": {
    "title": "Deux jours à Marrakech",
    "startDate": null,
    "notes": null,
    "days": [
      {
        "city": "Marrakech",
        "note": "La médina.",
        "stops": [
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000001",
            "title": "Place Jemaa el-Fna",
            "time": "10:00",
            "note": null
          },
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000002",
            "title": "Mosquée Koutoubia",
            "time": "16:00",
            "note": null
          }
        ]
      },
      {
        "city": "Marrakech",
        "note": null,
        "stops": [
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000004",
            "title": "Jardin Majorelle",
            "time": "09:30",
            "note": null
          },
          {
            "kind": "NOTE",
            "refId": null,
            "title": "Thé à la menthe dans les souks",
            "time": "15:00",
            "note": null
          }
        ]
      }
    ]
  },
  "savedItineraryId": null,
  "createdAt": "2026-12-25T10:24:28.053Z"
}
```

## The saved itinerary

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `startDate` | string (`yyyy-MM-dd`) | yes | Date of the first day |
| `endDate` | string (`yyyy-MM-dd`) | yes | Date of the last day; `null` without a `startDate` |
| `notes` | string | yes | Notes on the whole trip |
| `generatedByAi` | boolean | no | Whether the assistant drafted it |
| `days[]` | array of objects | no | The days, in order |
| `days[].number` | integer | no | From 1 |
| `days[].date` | string (`yyyy-MM-dd`) | yes | Its date; `null` without a `startDate` |
| `days[].city` | string | yes | City of the day |
| `days[].note` | string | yes | Note on the day |
| `days[].stops[]` | array of objects | no | The stops, in order |
| `days[].stops[].kind` | string | no | What the stop is; `NOTE` is a free text |
| `days[].stops[].refId` | string | yes | The id of its target; `null` for a `NOTE` |
| `days[].stops[].title` | string | no | The target's current name (its last known name once it is gone), or the note's text |
| `days[].stops[].time` | string | yes | `HH:mm` |
| `days[].stops[].note` | string | yes | A note on the stop |
| `days[].stops[].available` | boolean | no | `false` when the target is gone: show it greyed, without a link |
| `days[].stops[].latitude` | number | yes | For an available landmark |
| `days[].stops[].longitude` | number | yes | For an available landmark |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/client/assistant/chat`](#post-apiclientassistantchat) | Sends a message and waits for the reply, which can take up to a minute. |
| [`GET /api/client/assistant/conversations`](#get-apiclientassistantconversations) | My conversations, the most recently active first. |
| [`POST /api/client/assistant/conversations`](#post-apiclientassistantconversations) | Starts an empty conversation. |
| [`GET /api/client/assistant/conversations/{id}`](#get-apiclientassistantconversationsid) | One of my conversations. |
| [`PATCH /api/client/assistant/conversations/{id}`](#patch-apiclientassistantconversationsid) | Renames a conversation. |
| [`DELETE /api/client/assistant/conversations/{id}`](#delete-apiclientassistantconversationsid) | Deletes a conversation and all its messages. |
| [`GET /api/client/assistant/conversations/{id}/messages`](#get-apiclientassistantconversationsidmessages) | Its messages. |
| [`POST /api/client/assistant/messages/{id}/itinerary`](#post-apiclientassistantmessagesiditinerary) | Saves a reply's trip draft as an itinerary. |

### `POST /api/client/assistant/chat`

Sends a message and waits for the reply, which can take up to a minute.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 10 a minute and 10 a day per account ([basics.md](basics.md#limits)) |
| Side effects | Saves the message and the reply together; the first message names the conversation (first 80 characters) |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `conversationId` | string | no | — | a new conversation | The conversation to go on with |
| `message` | string | yes | not blank, ≤ 4 000 characters | — | The question |

**Example request**

```http
POST /api/client/assistant/chat HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "message": "Que voir à Fès en deux jours ?" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.conversation` | object | no | The conversation as it is now ([a conversation with the assistant](#a-conversation-with-the-assistant)) |
| `data.message` | object | no | The client's message ([a message](#a-message)) |
| `data.reply` | object | no | The assistant's reply ([a message](#a-message)) |

```json
{
  "success": true,
  "data": {
    "conversation": {
      "id": "6b2e446c30a1b2a0d4b9fe54",
      "title": "Que voir à Fès en deux jours ?",
      "messageCount": 2,
      "lastMessageAt": "2026-12-25T10:24:44.299Z",
      "lastMessagePreview": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
      "createdAt": "2026-12-25T10:24:44.298Z"
    },
    "message": {
      "id": "6b2e446c30a1b2a0d4b9fe56",
      "role": "USER",
      "body": "Que voir à Fès en deux jours ?",
      "sources": [],
      "intent": null,
      "itinerary": null,
      "savedItineraryId": null,
      "createdAt": "2026-12-25T10:24:44.298Z"
    },
    "reply": {
      "id": "6b2e446c30a1b2a0d4b9fe57",
      "role": "ASSISTANT",
      "body": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
      "sources": ["fake"],
      "intent": "fake",
      "itinerary": null,
      "savedItineraryId": null,
      "createdAt": "2026-12-25T10:24:44.299Z"
    }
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
| 404 | `NOT_FOUND` | `conversationId` is not one of mine | Start a new conversation with the same text |
| 429 | `RATE_LIMITED` | More than 10 messages in a minute, or 10 in a day: nothing was sent | Keep the text in the box and say how long to wait, from `details.retryAfterSeconds` (hours, for the day); give the emergency numbers ([basics.md](basics.md#limits)) |
| 503 | `ASSISTANT_UNAVAILABLE` | The assistant failed or took too long: nothing was saved | Keep the text in the box, "Try again" |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** not a list.

### `GET /api/client/assistant/conversations`

My conversations, the most recently active first.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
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
GET /api/client/assistant/conversations?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a conversation with the assistant](#a-conversation-with-the-assistant) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446c30a1b2a0d4b9fe54",
      "title": "Que voir à Fès en deux jours ?",
      "messageCount": 2,
      "lastMessageAt": "2026-12-25T10:24:44.299Z",
      "lastMessagePreview": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
      "createdAt": "2026-12-25T10:24:44.298Z"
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
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** paged; most recently active first.

### `POST /api/client/assistant/conversations`

Starts an empty conversation. Only needed for a "New conversation" button: the chat starts one by itself.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Body** (`application/json`, optional)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | no | ≤ 120 characters | none | Name of the conversation; without one, the first message names it |

**Example request**

```http
POST /api/client/assistant/conversations HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "title": "Été 2027" }
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a conversation with the assistant](#a-conversation-with-the-assistant) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446c30a1b2a0d4b9fe53",
    "title": "Été 2027",
    "messageCount": 0,
    "lastMessageAt": null,
    "lastMessagePreview": null,
    "createdAt": "2026-12-25T10:24:44.206Z"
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
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** not a list.

### `GET /api/client/assistant/conversations/{id}`

One of my conversations.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Example request**

```http
GET /api/client/assistant/conversations/6b2e446c30a1b2a0d4b9fe54 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a conversation with the assistant](#a-conversation-with-the-assistant) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446c30a1b2a0d4b9fe54",
    "title": "Que voir à Fès en deux jours ?",
    "messageCount": 2,
    "lastMessageAt": "2026-12-25T10:24:44.299Z",
    "lastMessagePreview": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
    "createdAt": "2026-12-25T10:24:44.298Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the list |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** not a list.

### `PATCH /api/client/assistant/conversations/{id}`

Renames a conversation.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `title` | string | yes | not blank, ≤ 120 characters | — | New name |

**Example request**

```http
PATCH /api/client/assistant/conversations/6b2e446c30a1b2a0d4b9fe53 HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "title": "Voyage de printemps" }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a conversation with the assistant](#a-conversation-with-the-assistant) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446c30a1b2a0d4b9fe53",
    "title": "Voyage de printemps",
    "messageCount": 0,
    "lastMessageAt": null,
    "lastMessagePreview": null,
    "createdAt": "2026-12-25T10:24:44.206Z"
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
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the list |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** not a list.

### `DELETE /api/client/assistant/conversations/{id}`

Deletes a conversation and all its messages.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Itineraries saved from it stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The conversation |

**Example request**

```http
DELETE /api/client/assistant/conversations/6b2e446c30a1b2a0d4b9fe53 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Conversation deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Conversation deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the list |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** not a list.

### `GET /api/client/assistant/conversations/{id}/messages`

Its messages.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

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
GET /api/client/assistant/conversations/6b2e446c30a1b2a0d4b9fe54/messages?limit=2 HTTP/1.1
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
      "id": "6b2e446c30a1b2a0d4b9fe56",
      "role": "USER",
      "body": "Que voir à Fès en deux jours ?",
      "sources": [],
      "intent": null,
      "itinerary": null,
      "savedItineraryId": null,
      "createdAt": "2026-12-25T10:24:44.298Z"
    },
    {
      "id": "6b2e446c30a1b2a0d4b9fe57",
      "role": "ASSISTANT",
      "body": "Fake assistant: you said \"Que voir à Fès en deux jours ?\" (0 earlier messages in this conversation).",
      "sources": ["fake"],
      "intent": "fake",
      "itinerary": null,
      "savedItineraryId": null,
      "createdAt": "2026-12-25T10:24:44.299Z"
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
| 404 | `NOT_FOUND` | No such conversation of mine | Back to the list |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

**Paging and sorting:** oldest first. Without a cursor, the latest `limit` messages. Fewer than `limit` messages from `before` means the start is reached. No `meta`.

### `POST /api/client/assistant/messages/{id}/itinerary`

Saves a reply's trip draft as an itinerary.

| | |
|---|---|
| Who may call it | A signed-in `CLIENT` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Creates the itinerary; the reply's `savedItineraryId` points at it |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The reply (`reply.id`) |

**Body:** none.

**Example request**

```http
POST /api/client/assistant/messages/5eed00120000000000000004/itinerary HTTP/1.1
Host: api.marocsphere.com
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the saved itinerary](#the-saved-itinerary) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446c30a1b2a0d4b9fe58",
    "title": "Deux jours à Marrakech",
    "startDate": null,
    "endDate": null,
    "notes": null,
    "generatedByAi": true,
    "days": [
      {
        "number": 1,
        "date": null,
        "city": "Marrakech",
        "note": "La médina.",
        "stops": [
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000001",
            "title": "Place Jemaa el-Fna",
            "time": "10:00",
            "note": null,
            "available": true,
            "latitude": 31.6258,
            "longitude": -7.9891
          },
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000002",
            "title": "Mosquée Koutoubia",
            "time": "16:00",
            "note": null,
            "available": true,
            "latitude": 31.6237,
            "longitude": -7.9937
          }
        ]
      },
      {
        "number": 2,
        "date": null,
        "city": "Marrakech",
        "note": null,
        "stops": [
          {
            "kind": "LANDMARK",
            "refId": "5eed00080000000000000004",
            "title": "Jardin Majorelle",
            "time": "09:30",
            "note": null,
            "available": true,
            "latitude": 31.6417,
            "longitude": -8.0033
          },
          {
            "kind": "NOTE",
            "refId": null,
            "title": "Thé à la menthe dans les souks",
            "time": "15:00",
            "note": null,
            "available": true,
            "latitude": null,
            "longitude": null
          }
        ]
      }
    ],
    "createdAt": "2026-12-25T10:24:44.570Z",
    "updatedAt": "2026-12-25T10:24:44.570Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A stop of the draft is no longer on the marketplace: `details.fields` names it | "This trip can no longer be saved as it is" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such message of mine | A not-found state, with a way back |
| 409 | `ASSISTANT_NO_ITINERARY` | The message has no trip draft | Hide the button |
| 409 | `ITINERARY_LIMIT_REACHED` | Already 100 itineraries | Ask to delete some |
| 503 | `ASSISTANT_DISABLED` | The owner turned the assistant off ([when it is off](#when-the-assistant-is-off)) | Hide the assistant, no "Try again" |

Example, `409 ASSISTANT_NO_ITINERARY`:

```json
{
  "success": false,
  "requestId": "5f35b7db-5b5e-4cfb-b5fb-b0163df47786",
  "error": {
    "code": "ASSISTANT_NO_ITINERARY",
    "message": "This reply has no itinerary to save",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the chat, the list of conversations, the draft under a reply with its "Save" button.
- **States:** loading, empty, error (with a retry), success; the assistant is writing (up to a minute), no conversation yet; the assistant is off (nothing of it shows).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`ASSISTANT_DISABLED`, `ASSISTANT_NO_ITINERARY`, `ASSISTANT_UNAVAILABLE`, `ITINERARY_LIMIT_REACHED`), and the texts of the
  screens. Suggested names: `ASSISTANT.ERROR.<CODE>` and `ASSISTANT.<KEY>`.
- **Rules to respect:** do not send a second message before the reply; when `simulated` holds `ASSISTANT`, say that the answers are examples.

## What changed for existing screens

The client's home shows the assistant all the time today: read `disabled` first, and hide it when it holds `ASSISTANT`.
Without this change the page keeps working, but shows an assistant that never answers.
