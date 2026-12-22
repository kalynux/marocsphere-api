# Experiences — a guide's tours, classes and walks

Step 3.4. Source: `modules/experiences/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

An **experience** is something a guide offers to a small group: a médina walk, a cooking class,
a hike. Each person pays a fixed price for a session of a fixed length, and the people in one
session share its seats (ADR-002 D-1). The guide's other offer, the private tour by the hour, is
on the [guide's page](../guides/README.md). Availability and bookings: [../bookings/README.md](../bookings/README.md)
(Step 3.5).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/guide/experiences?status=&page=&limit=` | GUIDE | My experiences, newest first, drafts included |
| `POST /api/guide/experiences` | GUIDE | Create a draft (`201`) |
| `GET /api/guide/experiences/{id}` | GUIDE | One of my experiences |
| `PUT /api/guide/experiences/{id}` | GUIDE | Replace it |
| `DELETE /api/guide/experiences/{id}` | GUIDE | Delete it |
| `POST /api/guide/experiences/{id}/publish`, `/unpublish` | GUIDE | Show it in the marketplace, or take it out |
| `GET /api/guide/experiences/{id}/images` | GUIDE | The images, in display order |
| `POST /api/guide/experiences/{id}/images?cover=` | GUIDE | Upload an image (`201`, multipart) |
| `PUT /api/guide/experiences/{id}/images/order` | GUIDE | Reorder the images |
| `PUT /api/guide/experiences/{id}/images/{imageId}` | GUIDE | Replace an image's file (multipart) |
| `DELETE /api/guide/experiences/{id}/images/{imageId}` | GUIDE | Remove an image |
| `PUT /api/guide/experiences/{id}/images/{imageId}/cover` | GUIDE | Make it the cover |
| `GET /api/public/experiences?q=&category=&city=&language=&minPrice=&maxPrice=&sort=&page=&limit=` | anyone | The marketplace |
| `GET /api/public/experiences/{id}` | anyone | An experience's page |
| `GET /api/public/guides/{id}/experiences?sort=&page=&limit=` | anyone | One guide's published experiences |

A guide only ever sees their own experiences: another guide's experience id answers `404`, as if
it did not exist.

Prices are integers in **centimes** of MAD, with `currency: "MAD"`: `30000` is 300.00 MAD (as for
[products](../catalog/README.md#money)).

---

## Creating and changing an experience

`POST` and `PUT` take the same body. A `PUT` replaces the whole experience: a field left out is
cleared. Images have their own routes.

```json
{
  "title": "Les secrets de la médina",
  "description": "Souks, fondouks and hidden workshops of the old town",
  "category": "CULTURAL",
  "city": "Marrakech",
  "meetingPoint": "In front of Café de France, Jemaa el-Fna square",
  "durationMinutes": 180,
  "languages": ["fr", "en"],
  "included": ["Mint tea", "Entry to the Ben Youssef madrasa"],
  "notIncluded": ["Shopping in the souks"],
  "program": "Jemaa el-Fna\nDyers' souk\nBen Youssef madrasa\nTea on a terrace",
  "maxParticipants": 8,
  "pricePerPerson": 30000,
  "minNoticeHours": 24
}
```

| Field | Rules |
|---|---|
| `title` | required, ≤ 120 |
| `category` | required: `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `description` | optional, ≤ 5000 |
| `city` | ≤ 80. Needed to publish |
| `meetingPoint` | ≤ 300: where the group meets, in the guide's words. Needed to publish. **Shown to visitors**, so a public place, not a home address |
| `durationMinutes` | 15 to 720. Needed to publish |
| `languages` | ≤ 10 tags like `fr`, `en`, `ar`, `es`: the languages the experience is given in |
| `included`, `notIncluded` | ≤ 20 entries of ≤ 200 each |
| `program` | ≤ 5000: the steps, **one per line** (the page shows each line as a step) |
| `maxParticipants` | 1 to 50 per session. Needed to publish |
| `pricePerPerson` | 100 (1.00 MAD) to 10 000 000. Needed to publish |
| `minNoticeHours` | 0 to 168, default 24: how long before a session it can still be booked |

A **draft** only needs `title` and `category`, so the guide can save and come back. What
publishing still needs is listed in the answer's `publishProblems`.

### The answer: my experience

```json
{
  "id": "…",
  "title": "Les secrets de la médina", "description": "…", "category": "CULTURAL",
  "city": "Marrakech", "meetingPoint": "…", "durationMinutes": 180,
  "languages": ["fr", "en"], "included": ["…"], "notIncluded": ["…"], "program": "…",
  "maxParticipants": 8, "pricePerPerson": 30000, "currency": "MAD", "minNoticeHours": 24,
  "status": "DRAFT", "publishedAt": null,
  "onMarketplace": false,
  "publishProblems": [],
  "images": [ { "id": "…", "url": "https://images.marocsphere.com/experiences/…/….jpg", "cover": true } ],
  "coverUrl": "https://images.marocsphere.com/experiences/…/….jpg",
  "ratingAverage": 0, "ratingCount": 0, "bookingsCount": 0,
  "createdAt": "…", "updatedAt": "…"
}
```

- `publishProblems` says why it cannot be published yet, one sentence per missing part ("Set the
  price per person"); empty when it can be. Show it next to the publish button.
- `onMarketplace` says whether visitors can see it **now**: published, and the guide listed (see
  below). A published experience of a guide who is not certified yet is `false`.
- `bookingsCount` counts the sessions that took place (completed bookings, 3.5); experiences have no rating of
  their own (D-56): `ratingAverage` / `ratingCount` stay `0`, and the guide's rating is the one
  that moves ([reviews](../reviews/README.md)).

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | A field is out of range: `details.fields` (`languages[0]`, `included[2]`, …) |
| `400 REQUEST_MALFORMED` | An unknown `category` |
| `404 NOT_FOUND` | No such experience of mine (or my guide profile is missing) |
| `409 EXPERIENCE_NOT_PUBLISHABLE` | A `PUT` would leave a published experience without what publishing needs |
| `409 CONFLICT` | It changed meanwhile (another tab, or the guide's listing changed): reload and try again |

---

## Publishing

`status` is `DRAFT` (new, never published), `PUBLISHED` or `UNPUBLISHED` (taken out by the
guide), as for products. `GET /api/guide/experiences?status=PUBLISHED` filters on it.

- **Publish** needs `city`, `meetingPoint`, `durationMinutes`, `maxParticipants` and
  `pricePerPerson`. Otherwise: `409 EXPERIENCE_NOT_PUBLISHABLE` with `details.problems`, the same
  sentences as `publishProblems`. An image is not required.
- Publishing one that is already published changes nothing. `publishedAt` is set when it goes
  (back) into the marketplace; "newest" uses it.
- **Unpublish** takes it out at once. It can be published again.
- A published experience **must stay publishable**: unpublish it before clearing one of those
  fields.
- **Delete** removes it from every list and deletes its image files. It cannot be undone.

**Visitors see a guide's experiences only while the guide is listed**: certified by an admin,
switched `available` by the guide, and the account enabled (the same rule as the
[guide marketplace](../guides/README.md)). Suspending, closing or un-certifying the guide, or the
guide switching `available` off, takes all their experiences out at once; the reverse brings the
published ones back. The guide's own list is not affected.

(The legacy app had one `PATCH …/toggle-status`. It is two explicit routes here, as for
products, so a repeated click cannot flip it back.)

---

## Images

The same rules as [product images](../catalog/README.md#images): at most **10**, JPEG, PNG or
WebP up to **10 MB** in the multipart field **`file`**, the type read from the bytes, one cover,
the list order is the display order. The routes answer the same shapes.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | No `file` part, an empty file, or a reorder list that is not every id once |
| `400 UPLOAD_NOT_AN_IMAGE` | Not a JPEG, PNG or WebP |
| `404 NOT_FOUND` | No such experience of mine, or no such image in it |
| `409 EXPERIENCE_IMAGE_LIMIT_REACHED` | It already has 10 images |
| `413 UPLOAD_TOO_LARGE` | Over 10 MB |
| `503 STORAGE_UNAVAILABLE` | The image store did not answer: try again |

---

## The marketplace

`GET /api/public/experiences` answers cards:

```json
{
  "id": "…", "title": "Les secrets de la médina", "category": "CULTURAL", "city": "Marrakech",
  "coverUrl": "https://images.marocsphere.com/…",
  "pricePerPerson": 30000, "currency": "MAD", "durationMinutes": 180, "maxParticipants": 8,
  "languages": ["fr", "en"],
  "guide": { "id": "…", "firstName": "Hassan", "lastName": "Idrissi", "city": "Marrakech", "ratingAverage": 4.8, "ratingCount": 31 },
  "ratingAverage": 0, "ratingCount": 0,
  "publishedAt": "…"
}
```

`GET /api/public/experiences/{id}` adds `description`, `meetingPoint`, `included`,
`notIncluded`, `program`, `minNoticeHours`, every image and `bookingsCount`. A draft, an
unpublished or deleted experience, or one of a guide who is not listed answers `404`.
`guide.id` is the guide's profile id, for `GET /api/public/guides/{id}`.

| Parameter | Effect |
|---|---|
| `q` | Words in the title or the description. Whole words, any of them; the title counts more |
| `category` | One category |
| `city` | The whole city name, ignoring case and accents: `fes` and `FÈS` find `Fès`; `Fe` finds nothing |
| `language` | A tag the experience is given in (`es`) |
| `minPrice`, `maxPrice` | Price per person in centimes, inclusive |
| `sort` | `newest` (default), `price_asc`, `price_desc`, `rating`. Another value is a `VALIDATION_ERROR` on `sort` |

As experiences have no rating of their own (D-56), `sort=rating` currently lists the most
recently created first.
Whether to drop it or sort by the guide's rating is open.

With `q` and no `sort`, the best matches come first.

`GET /api/public/guides/{id}/experiences` lists one guide's experiences with the same `sort`. A
guide who is not listed, or an unknown id, answers `404`, like their page.
