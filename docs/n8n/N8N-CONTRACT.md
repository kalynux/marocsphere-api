# n8n workflows: the contract

Step 3.9, D-62. For whoever builds the **assistant** and **pricing** workflows in n8n. The API
calls each workflow once per request, by webhook, and waits for the answer. Until both workflows exist, the platform
can run without them: `AI_PROVIDER=none` calls nothing (D-77).

## Setup

| API setting | n8n side |
|---|---|
| `AI_PROVIDER=n8n` | |
| `AI_ASSISTANT_WEBHOOK_URL` | The assistant workflow's Webhook node, **Production URL** |
| `AI_PRICING_WEBHOOK_URL` | The pricing workflow's Webhook node, **Production URL** |
| `AI_WEBHOOK_SECRET` | Both Webhook nodes: *Authentication → Header Auth*, header name `X-Webhook-Secret`, value = this secret (at least 32 characters, e.g. `openssl rand -hex 32`) |
| `AI_HEALTH_URL` (optional) | n8n's `https://<n8n host>/healthz`, shown in `/api/health/ready` |
| `AI_ASSISTANT_TIMEOUT` (60s), `AI_PRICING_TIMEOUT` (30s) | The workflow must answer within this |

Each Webhook node: method `POST`, *Respond: Using 'Respond to Webhook' node* (or *When last node
finishes*), and the response body as below. Answering a JSON object or a one-item array holding it
are both accepted.

Every request carries `Content-Type: application/json`, the secret, and `X-Request-Id` (the same
value as `requestId` in the body, for tracing). Any non-2xx status, a timeout, or a body that does
not follow this contract counts as a failure: the client sees "unavailable, try again" and nothing
is saved.

The API never sends names, emails or phone numbers. `clientId` is an opaque id. It is `visitor` for someone who writes from WhatsApp. Keep the
webhooks reachable only by the API (same Docker network, or the secret over HTTPS).

---

## Assistant

**Request** (`POST AI_ASSISTANT_WEBHOOK_URL`)

```json
{
  "requestId": "6767c0d2e4b0a1b2c3d4e5f6",
  "conversationId": "6767c0d2e4b0a1b2c3d4e5f0",
  "clientId": "5eed00020000000000000001",
  "message": "Peux-tu m'en faire un itinéraire ?",
  "history": [
    { "role": "user", "content": "Que voir à Marrakech en deux jours ?", "at": "2026-12-01T09:00:00Z" },
    { "role": "assistant", "content": "La place Jemaa el-Fna, la Koutoubia…", "at": "2026-12-01T09:00:04Z" }
  ],
  "lastItinerary": {
    "title": "Deux jours à Marrakech",
    "startDate": "2027-02-01",
    "notes": null,
    "days": [
      {
        "city": "Marrakech",
        "note": "La médina.",
        "stops": [
          { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "title": null, "time": "10:00", "note": null }
        ]
      }
    ]
  }
}
```

- `conversationId` is stable for the whole conversation: use it as the memory / session key.
- `history`: the conversation's last 20 messages, oldest first, **without** `message`. Empty for a
  new conversation.
- `lastItinerary`: the last trip draft of the conversation, as the workflow answered it, however long ago; `null`
  when there is none. The history holds texts only: this is what "change day 2" is about (D-203).

**Response**

```json
{
  "reply": "Voici une proposition sur deux jours…",
  "sources": ["Office national marocain du tourisme"],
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
          { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "title": "Palais de la Bahia", "time": "10:00" },
          { "kind": "NOTE", "title": "Thé à la menthe dans les souks", "time": "15:00" }
        ]
      }
    ]
  }
}
```

| Field | Rule |
|---|---|
| `reply` | **required**, non-empty text. Cut at 20 000 characters |
| `sources` | optional list of texts (titles or URLs); up to 20 kept, each cut at 500 |
| `intent` | optional short label (≤ 100), e.g. `recommendation`, `itinerary`, `price` |
| `itinerary` | optional trip draft, exactly the body of `POST /api/client/itineraries` ([itineraries](../client/itineraries.md#post-apiclientitineraries)) |
| `places` | optional list of points for the map, up to 60: `kind` (a stop's kind, or `MAP` for a place of OpenStreetMap), `refId` (none on `MAP`), `name`, `city`, `latitude`, `longitude`, `day` (from 1, or `null`), `verified`. A point that cannot be read is left out; an `ARTISAN`'s or a `GUIDE`'s is replaced by the one of their profile, and left out when they show none |
| `products` | optional list of ids of marketplace products the reply proposes, up to 6 (`GET /api/public/products`). The client sees each one's card as it is now; one that is not on the marketplace is left out |
| `links` | optional list of what the site can open from the reply, up to 8: `kind` and `refId`. `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `COOPERATIVE` and `GROUP` (an interest group), `DEPARTURE` and `TRAVEL_GROUP` take the id of a real one; `PASSPORT` takes the number of an object; `PAGE` takes the code of one of the client's own pages: `BOOKINGS`, `ORDERS`, `CART`, `FAVORITES`, `MESSAGES`, `SUPPORT`, `ITINERARIES`, `COMMUNITY`, `POSTS`, `PROFILE`, `DEPARTURES`, `MY_DEPARTURES`, `TRAVEL_GROUPS`, `COOPERATIVES`, `PARTNERS`. The API adds the names as they are now and leaves out what cannot be opened |

**The itinerary draft.** Stops are `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE` (each needs the
`refId` of a real one) or `NOTE` (a `title`, no `refId`). Up to 30 days, 20 stops a day, `time` as
`HH:mm`. To find ids, the workflow calls the public API:

- landmarks: `GET /api/public/landmarks?q=&zone=&category=` ([landmarks](../client/landmarks.md));
- experiences: `GET /api/public/experiences`; artisans: `GET /api/public/artisans`; guides:
  `GET /api/public/guides` ([experiences](../client/experiences.md),
  [artisans and guides](../client/artisans-and-guides.md)).

A draft that breaks these rules in shape is dropped (the reply is kept). A stop pointing at an id
that does not exist is only refused when the client saves the draft, so check ids before sending.

---

## Pricing

**Request** (`POST AI_PRICING_WEBHOOK_URL`)

```json
{
  "requestId": "6767c0d2e4b0a1b2c3d4e5f7",
  "city": "Marrakech",
  "category": "Hebergement",
  "item": "Hotel (3 stars)",
  "tier": "Standard",
  "referencePrice": 12000,
  "currency": "MAD",
  "months": ["2027-01", "2027-02", "2027-03"]
}
```

- `city`, `category`, `item`, `tier`: one of the [fixed lists](#the-fixed-lists) below.
- `referencePrice`: the national reference price **in centimes** (12000 = 120.00 MAD).
- `months`: every month of the period, in order (1 to 36).

**Response**

```json
{
  "predictions": [
    { "month": "2027-01", "price": 45000, "confidence": 0.82, "region": "Marrakech-Safi" },
    { "month": "2027-02", "price": 43800, "confidence": 0.8, "region": "Marrakech-Safi" }
  ]
}
```

| Field | Rule |
|---|---|
| `predictions` | **required** list (may be empty) |
| `month` | `yyyy-MM`, one of the requested months |
| `price` | predicted price **in centimes** of MAD (decimals are rounded) |
| `confidence` | optional, 0 to 1 |
| `region` | optional text |

A month left out shows as "no prediction" on the dashboard.

### The fixed lists

They are the legacy model's values, kept in `modules/pricing/` (`PricingCatalog`). The API sends them as they are.

- **Cities** (29): Marrakech, Agadir, Fès, Rabat, Casablanca, Essaouira, Tanger, Chefchaouen,
  Ouarzazate, Meknès, Kénitra, Tétouan, Nador, Oujda, Béni Mellal, Safi, El Jadida, Ifrane, Midelt,
  Errachidia, Tinghir, Goulmima, Taroudant, Tiznit, Sidi Ifni, Merzouga, Zagora, Dakhla, Laâyoune.
- **Categories**:

  | `name` | `items` |
  |---|---|
  | `Restauration` | `Meal, Inexpensive Restaurant` · `Meal for 2, Mid-range Restaurant, Three-course` |
  | `Hebergement` | `Hotel (3 stars)` · `Hotel (5 stars)` |
  | `Transport` | `Taxi Start` · `Taxi 1km` |
  | `Tourisme & Loisirs` | `Entrance Fee` |
  | `Shopping` | `Local Crafts` |

- **Tiers**: `Standard`, `Luxury`.
