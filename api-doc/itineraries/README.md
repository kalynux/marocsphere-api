# Itineraries

Step 3.8. Source: `modules/itineraries/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

A client plans a trip: **days in order, each a list of stops**. A stop is a
[landmark](../landmarks/README.md), an experience, an artisan, a guide, or a free note (D-60). The
client builds and edits it. A trip the [AI assistant](../assistant/README.md#trip-drafts) drafts
is saved the same way when the client accepts it, marked `generatedByAi` (Step 3.9).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/itineraries?page=&limit=` | CLIENT | Mine, the most recently changed first |
| `GET /api/client/itineraries/{id}` | CLIENT | One |
| `POST /api/client/itineraries` | CLIENT | Create |
| `PUT /api/client/itineraries/{id}` | CLIENT | Save: the whole itinerary as it is now |
| `DELETE /api/client/itineraries/{id}` | CLIENT | Delete |

Another client's itinerary answers `404`. At most 100 itineraries per client
(`409 ITINERARY_LIMIT_REACHED`).

---

## Saving

`POST` and `PUT` take the **whole itinerary**. To add, move or remove a day or a stop, change the
lists and send everything back. The order of `days` and of each day's `stops` is the order shown.

```json
{
  "title": "Quatre jours entre Marrakech et Fès",
  "startDate": "2027-03-01",
  "notes": "Premier voyage au Maroc.",
  "days": [
    {
      "city": "Marrakech",
      "note": "Arrivée le matin",
      "stops": [
        { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "time": "10:00" },
        { "kind": "EXPERIENCE", "refId": "5eed000a0000000000000001", "time": "10:30", "note": "Réservé" },
        { "kind": "NOTE", "title": "Dîner sur une terrasse", "time": "20:00" }
      ]
    },
    {
      "city": "Safi",
      "stops": [ { "kind": "ARTISAN", "refId": "5eed00030000000000000001" } ]
    }
  ]
}
```

| Field | Rule |
|---|---|
| `title` | required, ≤ 120 |
| `startDate` | optional, `YYYY-MM-DD`: day 1 is that date |
| `notes` | ≤ 2000 |
| `days` | up to 30; may be empty while the trip is being started |
| `days[].city` | ≤ 80; `days[].note` ≤ 1000 |
| `days[].stops` | up to 20 per day |
| `stops[].kind` | `LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE` or `NOTE` |
| `stops[].refId` | the target's id; **required** except for `NOTE`, which has none |
| `stops[].title` | **required for a `NOTE`** (its text, ≤ 150); ignored for the others: the API takes the target's name |
| `stops[].time` | optional, `HH:mm` |
| `stops[].note` | optional, ≤ 1000 |

`refId` is the id the public pages use: a landmark's `id`, an experience's `id`, an artisan's or
guide's profile `id`. **A new stop must point at something that exists**: a landmark, or an
experience, artisan or guide on the marketplace. Otherwise it is a `400 VALIDATION_ERROR` keyed by
the stop's path:

```json
"details": { "fields": { "days[0].stops[1].refId": "Nothing on the marketplace has this id" } }
```

**A stop already saved is kept** even when its target is gone: the landmark was deleted, the guide
is no longer listed. Sending it again in a `PUT` is fine. It shows as unavailable (below).

`generatedByAi` cannot be sent: it is `false` for what the client creates, and it stays as it
was when the client edits an itinerary the assistant made.

---

## Reading

```json
{
  "id": "5eed00100000000000000001",
  "title": "Quatre jours entre Marrakech et Fès",
  "startDate": "2027-03-01",
  "endDate": "2027-03-01",
  "notes": "Premier voyage au Maroc.",
  "generatedByAi": false,
  "days": [
    {
      "number": 1,
      "date": "2027-03-01",
      "city": "Marrakech",
      "note": "Arrivée le matin",
      "stops": [
        { "kind": "LANDMARK", "refId": "5eed00080000000000000001", "title": "Place Jemaa el-Fna",
          "time": "10:00", "note": null, "available": true, "latitude": 31.6258, "longitude": -7.9891 },
        { "kind": "EXPERIENCE", "refId": "5eed000a0000000000000001", "title": "Les secrets de la médina",
          "time": "10:30", "note": "Réservé", "available": true, "latitude": null, "longitude": null },
        { "kind": "NOTE", "refId": null, "title": "Dîner sur une terrasse",
          "time": "20:00", "note": null, "available": true, "latitude": null, "longitude": null }
      ]
    }
  ],
  "createdAt": "…",
  "updatedAt": "…"
}
```

- `number` counts from 1. `date` and `endDate` are `null` without a `startDate`.
- `title` of a linked stop is the target's **current** name. Once the target is gone, it is the
  name it had when it was last saved.
- `available`: `false` when the target is gone (deleted landmark, or an experience, artisan or
  guide no longer on the marketplace). Show the stop greyed out, without a link. A `NOTE` is always
  available.
- `latitude` / `longitude`: on available `LANDMARK` stops, to draw the day on a map.
- Links: `LANDMARK` → `/api/public/landmarks/{refId}`, `EXPERIENCE` → `/api/public/experiences/{refId}`,
  `ARTISAN` → `/api/public/artisans/{refId}`, `GUIDE` → `/api/public/guides/{refId}`.

**The list** gives a summary of each:

```json
{ "id": "…", "title": "Quatre jours entre Marrakech et Fès", "startDate": null, "endDate": null,
  "dayCount": 4, "stopCount": 9, "cities": ["Marrakech", "Safi", "Fès"], "generatedByAi": false,
  "createdAt": "…", "updatedAt": "…" }
```

`cities`: the days' cities in order, each once.

Closing a client's account deletes their itineraries.
