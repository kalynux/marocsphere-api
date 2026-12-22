# Catalog — products, images, sustainability

Step 3.3. Source: `modules/catalog/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

A **product** is a craft piece made by an artisan. It may be **sold** (shipped to the buyer), it
may be the subject of a **workshop** (people book a session to make it with the artisan), or both
(ADR-002 D-1). Workshop bookings and their weekly availability: [../bookings/README.md](../bookings/README.md)
(Step 3.5). Orders arrive once the cart, payments and shipping exist (Steps 3.11–3.13).

| Endpoint | Who | What |
|---|---|---|
| `GET /api/artisan/products?status=&page=&limit=` | ARTISAN | My products, newest first, drafts included |
| `POST /api/artisan/products` | ARTISAN | Create a draft (`201`) |
| `GET /api/artisan/products/{id}` | ARTISAN | One of my products |
| `PUT /api/artisan/products/{id}` | ARTISAN | Replace it |
| `DELETE /api/artisan/products/{id}` | ARTISAN | Delete it |
| `POST /api/artisan/products/{id}/publish`, `/unpublish` | ARTISAN | Show it in the marketplace, or take it out |
| `PUT /api/artisan/products/{id}/sustainability` | ARTISAN | Fill in the sustainability form; the score is computed |
| `GET /api/artisan/products/{id}/images` | ARTISAN | The images, in display order |
| `POST /api/artisan/products/{id}/images?cover=` | ARTISAN | Upload an image (`201`, multipart) |
| `PUT /api/artisan/products/{id}/images/order` | ARTISAN | Reorder the images |
| `PUT /api/artisan/products/{id}/images/{imageId}` | ARTISAN | Replace an image's file (multipart) |
| `DELETE /api/artisan/products/{id}/images/{imageId}` | ARTISAN | Remove an image |
| `PUT /api/artisan/products/{id}/images/{imageId}/cover` | ARTISAN | Make it the cover |
| `GET /api/artisan/sustainability/dashboard` | ARTISAN | My sustainability totals |
| `GET /api/public/products?q=&category=&offering=&minPrice=&maxPrice=&sort=&page=&limit=` | anyone | The marketplace |
| `GET /api/public/products/{id}` | anyone | A product's page |
| `GET /api/public/artisans/{id}/products?sort=&page=&limit=` | anyone | One artisan's published products |
| `GET /api/public/artisans/{id}/sustainability` | anyone | One artisan's sustainability totals |

An artisan only ever sees their own products: another artisan's product id answers `404`, as if
it did not exist.

---

## Money

Every price is an integer in **centimes** (minor units) of MAD, with `currency: "MAD"`:
`45000` is 450.00 MAD (ADR-001). The frontend converts for display (EUR, USD); the API never
takes or returns another currency.

---

## Creating and changing a product

`POST` and `PUT` take the same body. A `PUT` replaces the whole product: a field left out is
cleared. Images and sustainability are not part of it; they have their own routes.

```json
{
  "name": "Tajine en terre cuite",
  "description": "Glazed by hand in Safi",
  "category": "POTTERY_CERAMICS",
  "materials": ["clay", "natural glaze"],
  "manufacturingProcess": "Thrown, dried for a week, fired twice",
  "sale": {
    "enabled": true,
    "price": 45000, "stock": 12,
    "weightGrams": 2500, "lengthCm": 35, "widthCm": 35, "heightCm": 30
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 30000, "durationMinutes": 180, "maxParticipants": 6, "minNoticeHours": 48,
    "description": "Throw your own tajine, glaze it, and take it home once fired",
    "meetingAddress": {
      "fullName": "Atelier Safi", "phone": "+212 600 000 002", "line1": "Colline des potiers",
      "city": "Safi", "postalCode": "46000", "countryCode": "MA"
    }
  }
}
```

| Field | Rules |
|---|---|
| `name` | required, ≤ 120 |
| `description` | optional, ≤ 5000 |
| `category` | required: `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `materials` | optional, ≤ 10 entries of ≤ 60 |
| `manufacturingProcess` | optional, ≤ 2000 |
| `sale` | optional. `enabled` is required in it |
| `sale.price` | 100 (1.00 MAD) to 100 000 000 |
| `sale.stock` | 0 to 100 000. At 0 the product stays listed, with `inStock: false` |
| `sale.weightGrams` | 1 to 70 000 (the carrier needs it) |
| `sale.lengthCm`, `widthCm`, `heightCm` | 1 to 300: the parcel's size |
| `workshop` | optional. `enabled` is required in it |
| `workshop.pricePerPerson` | 100 to 10 000 000 |
| `workshop.durationMinutes` | 15 to 720 |
| `workshop.maxParticipants` | 1 to 50 per session |
| `workshop.minNoticeHours` | 0 to 168, default 24: how long before a session it can still be booked |
| `workshop.description` | optional, ≤ 2000: what happens during the session |
| `workshop.meetingAddress` | where it takes place: the fields of a [client address](../clients/README.md#addresses), and **`countryCode` must be `MA`** |

**An enabled option must be complete.** With `sale.enabled: true`, every `sale` field is
required; with `workshop.enabled: true`, `pricePerPerson`, `durationMinutes`, `maxParticipants`
and `meetingAddress` are. Each gap is one entry in `details.fields` (`sale.weightGrams`,
`workshop.meetingAddress`, …). A disabled option may be left half filled in: the artisan can
prepare it and switch it on later.

Changing the `category` of an assessed product recomputes its sustainability score, because the
category is part of the formula.

### The answer: my product

```json
{
  "id": "…",
  "name": "Tajine en terre cuite", "description": "…", "category": "POTTERY_CERAMICS",
  "materials": ["clay", "natural glaze"], "manufacturingProcess": "…",
  "status": "DRAFT", "publishedAt": null,
  "sale": { "enabled": true, "price": 45000, "currency": "MAD", "stock": 12, "weightGrams": 2500, "lengthCm": 35, "widthCm": 35, "heightCm": 30 },
  "workshop": { "enabled": true, "pricePerPerson": 30000, "currency": "MAD", "durationMinutes": 180, "maxParticipants": 6, "minNoticeHours": 48, "description": "…", "meetingAddress": { "…": "…" } },
  "images": [ { "id": "…", "url": "https://images.marocsphere.com/products/…/….jpg", "cover": true } ],
  "coverUrl": "https://images.marocsphere.com/products/…/….jpg",
  "sustainability": null,
  "publishProblems": [],
  "ratingAverage": 0, "ratingCount": 0,
  "createdAt": "…", "updatedAt": "…"
}
```

- `sale` and `workshop` are `null` when they were never sent.
- `publishProblems` says why the product cannot be published yet; it is empty when it can be.
  Show it next to the publish button.
- `coverUrl` is `null` when there is no image.

---

## Publishing

`status` is `DRAFT` (new, never published), `PUBLISHED` (in the marketplace) or `UNPUBLISHED`
(taken out by the artisan). `GET /api/artisan/products?status=PUBLISHED` filters on it.

- **Publish** needs at least one enabled option. Otherwise:
  `409 PRODUCT_NOT_PUBLISHABLE` with `details.problems`, the same sentences as
  `publishProblems`. An image is not required.
- Publishing a product that is already published changes nothing. `publishedAt` is set when it
  goes (back) into the marketplace, and the marketplace's "newest" order uses it.
- **Unpublish** takes it out of the marketplace at once. It can be published again.
- A published product **must stay publishable**: a `PUT` that disables both options answers
  `409 PRODUCT_NOT_PUBLISHABLE`. Unpublish it first.
- **Delete** removes the product from every list and deletes its image files. It cannot be
  undone. (The record is kept, hidden, for past orders.)
- If the artisan's account is suspended or closed, their products leave the marketplace at
  once; reactivation brings the published ones back. Their own list is not affected.

If two tabs change the same product at the same moment, the second answers
`409 CONFLICT` ("The product changed meanwhile"): reload and try again.

---

## Images

At most **10** per product. The list order is the display order; one image is the **cover**,
shown on cards. Experiences follow the same rules ([../experiences/README.md](../experiences/README.md#images)).

**Uploading** is a `multipart/form-data` request with the file in the field **`file`**:

```js
const form = new FormData();
form.append('file', input.files[0]);
await fetch(`/api/artisan/products/${id}/images?cover=false`, {
  method: 'POST', body: form, credentials: 'include',
}); // do not set Content-Type: the browser adds the boundary
```

- JPEG, PNG or WebP, at most **10 MB**. The type is read from the file's bytes, not from its
  name or the browser's content type: a renamed PDF is refused.
- The image goes to the end of the list. The first image of a product becomes the cover;
  `cover=true` makes the new one the cover.
- The answer is the new image: `{ "id": "…", "url": "…", "cover": true }`.

**Replacing** (`PUT …/images/{imageId}`, same multipart field) keeps the image's id, place and
cover flag, with a new `url`: the old file is deleted.

**Removing** an image deletes its file. If it was the cover, the first remaining image becomes
the cover.

**Reordering** takes every image id of the product, each exactly once, in the new order:

```json
{ "imageIds": ["…3", "…1", "…2"] }
```

It answers the list in its new order. **Cover** (`PUT …/{imageId}/cover`) answers the list too.

Image URLs are permanent and cached for a year: a replaced image gets a new URL rather than
changing behind the old one. Do not build URLs yourself; use the `url` the API gives.

| Status | When |
|---|---|
| `400 VALIDATION_ERROR` | No `file` part, an empty file (`fields.file`), or a reorder list that is not every id once (`fields.imageIds`) |
| `400 UPLOAD_NOT_AN_IMAGE` | The file is not a JPEG, PNG or WebP |
| `404 NOT_FOUND` | No such product of mine, or no such image in it |
| `409 PRODUCT_IMAGE_LIMIT_REACHED` | The product already has 10 images |
| `413 UPLOAD_TOO_LARGE` | The file is over 10 MB |
| `503 STORAGE_UNAVAILABLE` | The image store did not answer: try again |

---

## Sustainability

The artisan fills in a form about the product's materials, production and logistics. The server
computes a **score** (0 to 100), a **badge** and estimates of the carbon footprint and the water
used. The formulas are the legacy ones.

`PUT /api/artisan/products/{id}/sustainability` creates or replaces the form:

```json
{
  "materials": {
    "mainMaterial": "clay",
    "rawMaterialSource": "LOCAL",
    "materialSource": "LOCAL",
    "usesNaturalDyes": true, "usesRecycledMaterials": false, "usesOrganicMaterials": true,
    "recycledMaterialPercent": 0, "localSourcingPercent": 90,
    "productWeightKg": 2.5
  },
  "production": {
    "productionType": "HANDMADE", "productionHours": 6,
    "energySource": "SOLAR", "usesRenewableEnergy": true,
    "waterRecycling": true, "waterUsageLiters": null,
    "wasteRecycledPercent": 80, "recyclesWaste": true
  },
  "logistics": {
    "packagingType": "ECO_FRIENDLY", "transportDistanceKm": 40,
    "usesLocalSuppliers": true, "usesRecycledMaterialsPractice": true
  }
}
```

| Field | Values |
|---|---|
| `materials.rawMaterialSource` | **required**: `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` |
| `materials.materialSource` | same values, default `LOCAL` |
| `production.energySource` | **required**: `SOLAR`, `WIND`, `HYDRO`, `MIXED`, `FOSSIL` |
| `production.productionType` | `HANDMADE` (default), `MIXED`, `MACHINE_ASSISTED` |
| `logistics.packagingType` | **required**: `ECO_FRIENDLY`, `RECYCLED`, `STANDARD`, `PLASTIC_HEAVY` |
| percentages | 0 to 100 |
| `productWeightKg` | 0 to 1000; `productionHours` 0 to 10 000; `waterUsageLiters` 0 to 1 000 000; `transportDistanceKm` 0 to 50 000 |
| yes/no fields | optional, default `false` |

`waterUsageLiters` is the artisan's own figure; left out, the server estimates it.

The answer, also in the product's `sustainability`, is the form plus `computed`:

```json
"computed": {
  "score": 87.3, "badge": "MASTER_ARTISAN",
  "carbonFootprintKg": 6.2, "waterUsageLiters": 595.0,
  "materialCo2": 3.6, "productionCo2": 2.0, "transportCo2": 0.0, "packagingCo2": 0.4,
  "assessedAt": "…"
}
```

Badges by score: `NONE` below 15, `BRONZE` from 15, `SILVER` from 30, `GOLD` from 50,
`PLATINUM` from 70, `MASTER_ARTISAN` from 85. Gold and above count as **eco-friendly**.

### Totals

`GET /api/public/artisans/{id}/sustainability` answers the artisan's totals over their
published, assessed products: the ones a visitor can see. `GET /api/artisan/sustainability/dashboard`
answers the same totals over all of my assessed products, drafts and unpublished ones included,
with `totalProducts` (assessed or not) and the number of products per badge:

```json
{
  "totalProducts": 5,
  "summary": {
    "productsAssessed": 3, "averageScore": 44.7, "overallBadge": "SILVER",
    "totalCarbonSavedKg": 21.4, "totalWaterSavedLiters": 1310.0,
    "ecoInnovationCount": 2, "ecoFriendlyProducts": 1,
    "totalEstimatedCo2": 14.6, "avgCo2PerProduct": 4.9,
    "localMaterialPercent": 60, "recycledMaterialPercent": 10, "renewableEnergyPercent": 33
  },
  "badgeCounts": { "NONE": 0, "BRONZE": 1, "SILVER": 1, "GOLD": 0, "PLATINUM": 1, "MASTER_ARTISAN": 0 }
}
```

"Saved" figures compare each product with a baseline mass-produced item (12 kg CO₂, 850 L of
water). `ecoInnovationCount` counts the products using natural dyes, recycled or organic
materials. The totals are computed on each call, so they are never out of date. An artisan with
no assessed product gets zeros and `overallBadge: "NONE"`.

---

## The marketplace

Only published products of enabled artisans. No stock count beyond what a buyer needs, no
parcel size, and a workshop shows its **city** only: the full meeting address is given to the
people who book, once the artisan confirms ([bookings](../bookings/README.md)).

`GET /api/public/products` answers cards:

```json
{
  "id": "…", "name": "Tajine en terre cuite", "category": "POTTERY_CERAMICS",
  "coverUrl": "https://images.marocsphere.com/…",
  "sale": { "price": 45000, "currency": "MAD", "stock": 12, "inStock": true },
  "workshop": { "pricePerPerson": 30000, "currency": "MAD", "durationMinutes": 180, "maxParticipants": 6, "minNoticeHours": 48, "description": "…", "city": "Safi" },
  "sustainabilityBadge": "PLATINUM",
  "artisan": { "id": "…", "firstName": "Nadia", "lastName": "Berrada", "city": "Safi", "cooperativeName": null },
  "ratingAverage": 0, "ratingCount": 0,
  "publishedAt": "…"
}
```

`sale` or `workshop` is `null` when the option is not enabled. `sustainabilityBadge` is `null`
when the product is not assessed. `GET /api/public/products/{id}` adds `description`,
`materials`, `manufacturingProcess`, every image and the whole `sustainability`; a draft, an
unpublished or deleted product, or one of a suspended artisan answers `404`.

| Parameter | Effect |
|---|---|
| `q` | Words in the name or the description. Whole words, any of them; the name counts more |
| `category` | One category |
| `offering` | `SALE` or `WORKSHOP`: only products with that option |
| `minPrice`, `maxPrice` | In centimes, inclusive. They use the sale price, or the workshop's price per person with `offering=WORKSHOP`, and keep only products with that option |
| `sort` | `newest` (default), `price_asc`, `price_desc`, `rating`. Prices as for `minPrice`. Another value is a `VALIDATION_ERROR` on `sort` |

Products have no rating of their own (D-56, Step 3.6): `ratingAverage` / `ratingCount` stay `0`, so
`sort=rating` currently lists the most recently created first.
Whether to drop it or sort by the artisan's rating is open.

With `q` and no `sort`, the best matches come first.

`GET /api/public/artisans/{id}/products` lists one artisan's products (`{id}` is the artisan's
profile id, as on the [artisan's page](../artisans/README.md)), with the same `sort`. An unknown
or suspended artisan answers `404`, here and on `…/sustainability`.
