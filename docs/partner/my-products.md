# My products

> For: partner-dash (artisans). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A product is a craft piece. It can be **sold** online, be the subject of a **workshop** that people book,
or both. It starts as a draft; the artisan publishes it when it is ready, and can take it out again.

**Screens that need it:** product list, product form, image manager.

## The flow

1. The list → [`GET /api/artisan/products`](#get-apiartisanproducts), with a filter on `status`.
2. A new product → [`POST /api/artisan/products`](#post-apiartisanproducts) → a draft.
3. They add images → [`POST /api/artisan/products/{id}/images`](#post-apiartisanproductsidimages), order them and choose the cover.
4. `publishProblems` is empty → [`POST /api/artisan/products/{id}/publish`](#post-apiartisanproductsidpublish) → visitors see it. Otherwise show the problems beside the button.
5. They edit → [`PUT /api/artisan/products/{id}`](#put-apiartisanproductsid) with the **whole** product. Take it out → [`POST /api/artisan/products/{id}/unpublish`](#post-apiartisanproductsidunpublish).
6. A workshop also needs its opening hours: [availability.md](availability.md). The sustainability form: [sustainability.md](sustainability.md).

## Rules

- An option that is `enabled` must be complete; a disabled one may stay half filled in.
- Publishing needs at least one enabled option. An image is not required.
- A published product must stay publishable: take it out before switching off both options.
- An artisan who **ships abroad** (`exportEligible` in [artisan-profile.md](artisan-profile.md)) needs the customs data of a
  product to publish it, and to save it while it is published, when its sale is on. A product with a workshop only needs none.
- Prices are in centimes of MAD.
- While the account is suspended, its products are hidden from visitors.
- **Hidden by MarocSphere:** staff can hide a product, whatever its `status`; `hiddenAt` is then set and
  `hiddenReason` says why. Visitors no longer see it. The artisan can still edit it, take it out or delete it, but
  not publish it, and editing does not bring it back: only MarocSphere can show it again. It then has the `status`
  the artisan left. Bookings and orders already made or being paid go on. To discuss it: [support-chat.md](support-chat.md).

## Customs data

A parcel that leaves Morocco needs, for each product, an **HS code** (the international number that classifies goods), what
it is and its main material **in English**, and its country of origin. They are printed on the commercial invoice
([my-orders.md](my-orders.md)).

- It may be saved half filled in: `publishProblems` then names what is missing. Empty texts count as not filled in, and a
  country alone is not kept: `sale.customs` is then `null`.
- The server checks the shape of the code, not that it is the right one. The artisan is responsible for it.
- An artisan who sells in Morocco only may leave it empty.
- **An artisan who starts to ship abroad** keeps their published products on the marketplace, for sale in Morocco. A client
  abroad cannot order the ones without customs data. Their `publishProblems` is then filled although `status` is
  `PUBLISHED`, and the next save of its form (`PUT`; images and sustainability are not concerned) is refused until the customs data is complete, or the product is taken out.
- An order keeps a copy: a change made later does not touch the orders already placed.

## A product

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `description` | string | yes | Description |
| `category` | string | no | Category. One of `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `materials` | string array | no | Materials |
| `manufacturingProcess` | string | yes | How it is made |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` (on the marketplace, unless MarocSphere hid it or the account is suspended: see `onMarketplace`) or `UNPUBLISHED` (taken out) |
| `publishedAt` | string (UTC time) | yes | When it last went on the marketplace |
| `sale` | object | yes | The sale option; `null` when it was never sent |
| `sale.enabled` | boolean | no | Whether it is sold online |
| `sale.price` | integer | yes | Price in centimes |
| `sale.currency` | string | yes | Always `MAD` |
| `sale.stock` | integer | yes | Pieces left |
| `sale.weightGrams` | integer | yes | Weight of the parcel |
| `sale.lengthCm` | integer | yes | Parcel length |
| `sale.widthCm` | integer | yes | Parcel width |
| `sale.heightCm` | integer | yes | Parcel height |
| `sale.customs` | object | yes | What customs ask for a parcel abroad; `null` when nothing was filled in |
| `sale.customs.hsCode` | string | yes | The HS code, digits only; `null` when not filled in |
| `sale.customs.description` | string | yes | What the product is, in English; `null` when not filled in |
| `sale.customs.material` | string | yes | The main material, in English; `null` when not filled in |
| `sale.customs.countryOfOrigin` | string | no | Where it was made (ISO 3166) |
| `workshop` | object | yes | The workshop option; `null` when it was never sent |
| `workshop.enabled` | boolean | no | Whether it can be booked |
| `workshop.pricePerPerson` | integer | yes | Price per person in centimes |
| `workshop.currency` | string | yes | Always `MAD` |
| `workshop.durationMinutes` | integer | yes | Length of one session |
| `workshop.maxParticipants` | integer | yes | Seats per session |
| `workshop.minNoticeHours` | integer | yes | How long before a session it can still be booked, in hours |
| `workshop.description` | string | yes | What happens during the session |
| `workshop.meetingAddress` | object | yes | Where it takes place |
| `workshop.meetingAddress.id` | string | yes | The address's id; `null` on a pick-up or meeting address |
| `workshop.meetingAddress.fullName` | string | yes | Who receives the parcel, or whom to ask for |
| `workshop.meetingAddress.phone` | string | yes | Their phone number |
| `workshop.meetingAddress.line1` | string | yes | Street and number |
| `workshop.meetingAddress.line2` | string | yes | Second line |
| `workshop.meetingAddress.city` | string | no | City |
| `workshop.meetingAddress.postalCode` | string | yes | Postal code |
| `workshop.meetingAddress.countryCode` | string | no | Country, ISO 3166 code (`MA`, `FR`) |
| `workshop.meetingAddress.isDefault` | boolean | yes | Whether it is the default; `null` on a pick-up or meeting address |
| `images[]` | array of objects | no | The images, in display order |
| `images[].id` | string | no | The image's id |
| `images[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `images[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `images[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `sustainability` | object | yes | The sustainability form and score; `null` until it is filled in |
| `sustainability.materials` | object | no | The materials |
| `sustainability.materials.mainMaterial` | string | yes | Main material |
| `sustainability.materials.rawMaterialSource` | string | no | Where the raw material comes from. One of `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` |
| `sustainability.materials.materialSource` | string | no | Where the other materials come from. One of `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` |
| `sustainability.materials.usesNaturalDyes` | boolean | no | Natural dyes |
| `sustainability.materials.usesRecycledMaterials` | boolean | no | Recycled materials |
| `sustainability.materials.usesOrganicMaterials` | boolean | no | Organic materials |
| `sustainability.materials.recycledMaterialPercent` | integer | yes | Share of recycled material, in percent |
| `sustainability.materials.localSourcingPercent` | integer | yes | Share sourced locally, in percent |
| `sustainability.materials.productWeightKg` | number | yes | Weight of the piece in kg |
| `sustainability.production` | object | no | The production |
| `sustainability.production.productionType` | string | no | How it is made. One of `HANDMADE`, `MIXED`, `MACHINE_ASSISTED` |
| `sustainability.production.productionHours` | number | yes | Hours of work |
| `sustainability.production.energySource` | string | no | Energy used. One of `SOLAR`, `WIND`, `HYDRO`, `MIXED`, `FOSSIL` |
| `sustainability.production.usesRenewableEnergy` | boolean | no | Renewable energy |
| `sustainability.production.waterRecycling` | boolean | no | Water is recycled |
| `sustainability.production.waterUsageLiters` | number | yes | Water used, the artisan's own figure |
| `sustainability.production.wasteRecycledPercent` | integer | yes | Share of the waste recycled, in percent |
| `sustainability.production.recyclesWaste` | boolean | no | Waste is recycled |
| `sustainability.logistics` | object | no | The packing and transport |
| `sustainability.logistics.packagingType` | string | no | Packaging. One of `ECO_FRIENDLY`, `RECYCLED`, `STANDARD`, `PLASTIC_HEAVY` |
| `sustainability.logistics.transportDistanceKm` | number | yes | Distance the materials travel, in km |
| `sustainability.logistics.usesLocalSuppliers` | boolean | no | Local suppliers |
| `sustainability.logistics.usesRecycledMaterialsPractice` | boolean | no | Recycled materials in packing and transport |
| `sustainability.computed` | object | no | What the server worked out from the form |
| `sustainability.computed.score` | number | no | 0 to 100 |
| `sustainability.computed.badge` | string | no | From the score: `NONE` below 15, `BRONZE` from 15, `SILVER` from 30, `GOLD` from 50, `PLATINUM` from 70, `MASTER_ARTISAN` from 85 |
| `sustainability.computed.carbonFootprintKg` | number | no | Estimated CO₂, in kg |
| `sustainability.computed.waterUsageLiters` | number | no | Water used, in litres: the artisan's figure or an estimate |
| `sustainability.computed.materialCo2` | number | no | Part of the CO₂ due to materials |
| `sustainability.computed.productionCo2` | number | no | Part due to production |
| `sustainability.computed.transportCo2` | number | no | Part due to transport |
| `sustainability.computed.packagingCo2` | number | no | Part due to packaging |
| `sustainability.computed.assessedAt` | string (UTC time) | no | When the score was worked out |
| `publishProblems` | string array | no | What is missing to publish it, in English sentences; empty when nothing is. It does not say that MarocSphere hides it: see `hiddenAt` |
| `hiddenAt` | string (UTC time) | yes | Since when MarocSphere hides it; `null` when it does not |
| `hiddenReason` | string | yes | Why, as staff wrote it: show it as it is, there is no translation |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2e446030a1b2a0d4b9fddc",
  "name": "Tajine en terre cuite",
  "description": "Émaillé à la main à Safi.",
  "category": "POTTERY_CERAMICS",
  "materials": ["argile", "émail naturel"],
  "manufacturingProcess": "Tourné, séché une semaine, cuit deux fois.",
  "status": "PUBLISHED",
  "publishedAt": "2026-12-25T10:24:33.328Z",
  "sale": {
    "enabled": true,
    "price": 45000,
    "currency": "MAD",
    "stock": 12,
    "weightGrams": 2500,
    "lengthCm": 35,
    "widthCm": 35,
    "heightCm": 30,
    "customs": {
      "hsCode": "69120023",
      "description": "Glazed earthenware cooking pot (tajine)",
      "material": "Clay",
      "countryOfOrigin": "MA"
    }
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 30000,
    "currency": "MAD",
    "durationMinutes": 180,
    "maxParticipants": 6,
    "minNoticeHours": 48,
    "description": "Tournez votre propre tajine.",
    "meetingAddress": {
      "id": null,
      "fullName": "Atelier Safi",
      "phone": "+212 600 000 002",
      "line1": "Colline des potiers",
      "line2": null,
      "city": "Safi",
      "postalCode": "46000",
      "countryCode": "MA",
      "isDefault": null
    }
  },
  "images": [
    {
      "id": "6b2e446130a1b2a0d4b9fddf",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
      }
    }
  ],
  "coverUrl": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
  "coverSizes": {
    "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
    "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
    "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
  },
  "sustainability": {
    "materials": {
      "mainMaterial": "argile",
      "rawMaterialSource": "LOCAL",
      "materialSource": "LOCAL",
      "usesNaturalDyes": true,
      "usesRecycledMaterials": false,
      "usesOrganicMaterials": true,
      "recycledMaterialPercent": 0,
      "localSourcingPercent": 90,
      "productWeightKg": 2.5
    },
    "production": {
      "productionType": "HANDMADE",
      "productionHours": 6,
      "energySource": "SOLAR",
      "usesRenewableEnergy": true,
      "waterRecycling": true,
      "waterUsageLiters": null,
      "wasteRecycledPercent": 80,
      "recyclesWaste": true
    },
    "logistics": {
      "packagingType": "ECO_FRIENDLY",
      "transportDistanceKm": 40,
      "usesLocalSuppliers": true,
      "usesRecycledMaterialsPractice": true
    },
    "computed": {
      "score": 91.5,
      "badge": "MASTER_ARTISAN",
      "carbonFootprintKg": 5.8,
      "waterUsageLiters": 255,
      "materialCo2": 3.6,
      "productionCo2": 1.8,
      "transportCo2": 0,
      "packagingCo2": 0.4,
      "assessedAt": "2026-12-25T10:24:33.294Z"
    }
  },
  "publishProblems": [],
  "hiddenAt": null,
  "hiddenReason": null,
  "createdAt": "2026-12-25T10:24:32.843Z",
  "updatedAt": "2026-12-25T10:24:33.361Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/artisan/products`](#get-apiartisanproducts) | My products, newest first, drafts included. |
| [`POST /api/artisan/products`](#post-apiartisanproducts) | Creates a draft. |
| [`GET /api/artisan/products/{id}`](#get-apiartisanproductsid) | One of my products. |
| [`PUT /api/artisan/products/{id}`](#put-apiartisanproductsid) | Saves the whole product: a field left out is cleared. |
| [`DELETE /api/artisan/products/{id}`](#delete-apiartisanproductsid) | Deletes a product. |
| [`POST /api/artisan/products/{id}/publish`](#post-apiartisanproductsidpublish) | Puts it on the marketplace. |
| [`POST /api/artisan/products/{id}/unpublish`](#post-apiartisanproductsidunpublish) | Takes it out of the marketplace. |
| [`GET /api/artisan/products/{id}/images`](#get-apiartisanproductsidimages) | The images of one product, in display order. |
| [`POST /api/artisan/products/{id}/images`](#post-apiartisanproductsidimages) | Uploads an image. |
| [`PUT /api/artisan/products/{id}/images/order`](#put-apiartisanproductsidimagesorder) | Puts the images in a new order. |
| [`PUT /api/artisan/products/{id}/images/{imageId}`](#put-apiartisanproductsidimagesimageid) | Replaces an image's file; it keeps its id, its place and its cover flag. |
| [`PUT /api/artisan/products/{id}/images/{imageId}/cover`](#put-apiartisanproductsidimagesimageidcover) | Makes an image the cover, the one shown on cards. |
| [`DELETE /api/artisan/products/{id}/images/{imageId}`](#delete-apiartisanproductsidimagesimageid) | Removes an image. |

### `GET /api/artisan/products`

My products, newest first, drafts included.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | none | `DRAFT`, `PUBLISHED`, `UNPUBLISHED` | One status |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/artisan/products?status=PUBLISHED&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a product](#a-product) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00090000000000000001",
      "name": "Tajine émaillé de Safi",
      "category": "POTTERY_CERAMICS",
      "status": "PUBLISHED",
      "publishedAt": "2026-12-01T11:00:00Z",
      "coverUrl": null,
      "coverSizes": null,
      "publishProblems": [],
      "…": "the other fields, as above"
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

**Paging and sorting:** paged with `page` and `limit`; newest first.

### `POST /api/artisan/products`

Creates a draft.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None: visitors do not see it |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 120 characters | — | Name |
| `description` | string | no | ≤ 5 000 characters | none | Description |
| `category` | string | yes | `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` | — | Category |
| `materials` | string array | no | ≤ 10 entries; each ≤ 60 characters | none | Materials |
| `manufacturingProcess` | string | no | ≤ 2 000 characters | none | How it is made |
| `sale` | object | no | — | none | Selling the piece online |
| `sale.enabled` | boolean | yes | — | — | Whether it is sold online. Off, the other fields may stay incomplete |
| `sale.price` | integer | yes when `enabled` | 100 to 100 000 000 | none | Price in centimes |
| `sale.stock` | integer | yes when `enabled` | 0 to 100 000 | none | Pieces left; at `0` the product stays listed as out of stock |
| `sale.weightGrams` | integer | yes when `enabled` | 1 to 70 000 | none | Weight of the parcel. The carrier charges the larger of it and the volume weight, length × width × height (cm) ÷ 5: 40 × 30 × 20 cm counts as 4 800 g |
| `sale.lengthCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel length |
| `sale.widthCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel width |
| `sale.heightCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel height |
| `sale.customs` | object | no | — | none | What customs ask for a parcel abroad: see [Customs data](#customs-data). Leaving it out removes it |
| `sale.customs.hsCode` | string | no | 6 to 10 digits; dots and spaces are accepted and removed, ≤ 20 characters with them | none | The HS code |
| `sale.customs.description` | string | no | ≤ 150 characters, Latin letters only (Arabic, Cyrillic… are refused) | none | What the product is, in English |
| `sale.customs.material` | string | no | ≤ 60 characters, Latin letters only (Arabic, Cyrillic… are refused) | none | The main material, in English |
| `sale.customs.countryOfOrigin` | string | no | 2 capital letters (ISO 3166) | `MA` | Where it was made |
| `workshop` | object | no | — | none | Making it with the artisan |
| `workshop.enabled` | boolean | yes | — | — | Whether it can be booked. Off, the other fields may stay incomplete |
| `workshop.pricePerPerson` | integer | yes when `enabled` | 100 to 10 000 000 | none | Price per person in centimes |
| `workshop.durationMinutes` | integer | yes when `enabled` | 15 to 720 | none | Length of one session |
| `workshop.maxParticipants` | integer | yes when `enabled` | 1 to 50 | none | Seats per session |
| `workshop.minNoticeHours` | integer | no | 0 to 168 | `24` | How long before a session it can still be booked, in hours |
| `workshop.description` | string | no | ≤ 2 000 characters | none | What happens during the session |
| `workshop.meetingAddress` | object | yes when `enabled` | `countryCode` must be `MA` | none | Where it takes place |
| `workshop.meetingAddress.fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `workshop.meetingAddress.phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `workshop.meetingAddress.line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `workshop.meetingAddress.line2` | string | no | ≤ 200 characters | none | Second line |
| `workshop.meetingAddress.city` | string | yes | not blank, ≤ 100 characters | — | City |
| `workshop.meetingAddress.postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `workshop.meetingAddress.countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `workshop.meetingAddress.isDefault` | boolean | no | — | none | Make it the default address |

**Example request**

```http
POST /api/artisan/products HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "name": "Tajine en terre cuite",
  "description": "Émaillé à la main à Safi.",
  "category": "POTTERY_CERAMICS",
  "materials": ["argile", "émail naturel"],
  "manufacturingProcess": "Tourné, séché une semaine, cuit deux fois.",
  "sale": {
    "enabled": true,
    "price": 45000,
    "stock": 12,
    "weightGrams": 2500,
    "lengthCm": 35,
    "widthCm": 35,
    "heightCm": 30,
    "customs": {
      "hsCode": "69120023",
      "description": "Glazed earthenware cooking pot (tajine)",
      "material": "Clay",
      "countryOfOrigin": "MA"
    }
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 30000,
    "durationMinutes": 180,
    "maxParticipants": 6,
    "minNoticeHours": 48,
    "description": "Tournez votre propre tajine.",
    "meetingAddress": {
      "fullName": "Atelier Safi",
      "phone": "+212 600 000 002",
      "line1": "Colline des potiers",
      "city": "Safi",
      "postalCode": "46000",
      "countryCode": "MA"
    }
  }
}
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fddc",
    "name": "Tajine en terre cuite",
    "description": "Émaillé à la main à Safi.",
    "category": "POTTERY_CERAMICS",
    "materials": ["argile", "émail naturel"],
    "manufacturingProcess": "Tourné, séché une semaine, cuit deux fois.",
    "status": "DRAFT",
    "publishedAt": null,
    "sale": {
      "enabled": true,
      "price": 45000,
      "currency": "MAD",
      "stock": 12,
      "weightGrams": 2500,
      "lengthCm": 35,
      "widthCm": 35,
      "heightCm": 30,
      "customs": {
        "hsCode": "69120023",
        "description": "Glazed earthenware cooking pot (tajine)",
        "material": "Clay",
        "countryOfOrigin": "MA"
      }
    },
    "workshop": {
      "enabled": true,
      "pricePerPerson": 30000,
      "currency": "MAD",
      "durationMinutes": 180,
      "maxParticipants": 6,
      "minNoticeHours": 48,
      "description": "Tournez votre propre tajine.",
      "meetingAddress": {
        "id": null,
        "fullName": "Atelier Safi",
        "phone": "+212 600 000 002",
        "line1": "Colline des potiers",
        "line2": null,
        "city": "Safi",
        "postalCode": "46000",
        "countryCode": "MA",
        "isDefault": null
      }
    },
    "images": [],
    "coverUrl": null,
    "coverSizes": null,
    "sustainability": null,
    "publishProblems": [],
    "hiddenAt": null,
    "hiddenReason": null,
    "createdAt": "2026-12-25T10:24:32.843Z",
    "updatedAt": "2026-12-25T10:24:32.843Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | A field is missing or wrong, for example `sale.weightGrams` when `sale.enabled`: `details.fields` names each one | Show each message under its field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "6ab8d659-f595-4ccf-8201-0612c7d76cd7",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": {
      "fields": {
        "sale.stock": "Stock is required to sell the product",
        "sale.weightGrams": "Weight is required to ship the product",
        "sale.lengthCm": "The box size is required to ship the product",
        "sale.widthCm": "The box size is required to ship the product",
        "sale.heightCm": "The box size is required to ship the product"
      }
    }
  }
}
```

**Paging and sorting:** not a list.

### `GET /api/artisan/products/{id}`

One of my products.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
GET /api/artisan/products/6b2e446030a1b2a0d4b9fddc HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fddc",
    "name": "Tajine en terre cuite",
    "status": "PUBLISHED",
    "publishProblems": [],
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |

**Paging and sorting:** not a list.

### `PUT /api/artisan/products/{id}`

Saves the whole product: a field left out is cleared. Images and sustainability are not touched.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see the change at once; orders and bookings already made keep their price. A new `category` works out the sustainability score again |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `name` | string | yes | not blank, ≤ 120 characters | — | Name |
| `description` | string | no | ≤ 5 000 characters | none | Description |
| `category` | string | yes | `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` | — | Category |
| `materials` | string array | no | ≤ 10 entries; each ≤ 60 characters | none | Materials |
| `manufacturingProcess` | string | no | ≤ 2 000 characters | none | How it is made |
| `sale` | object | no | — | none | Selling the piece online |
| `sale.enabled` | boolean | yes | — | — | Whether it is sold online. Off, the other fields may stay incomplete |
| `sale.price` | integer | yes when `enabled` | 100 to 100 000 000 | none | Price in centimes |
| `sale.stock` | integer | yes when `enabled` | 0 to 100 000 | none | Pieces left; at `0` the product stays listed as out of stock |
| `sale.weightGrams` | integer | yes when `enabled` | 1 to 70 000 | none | Weight of the parcel. The carrier charges the larger of it and the volume weight, length × width × height (cm) ÷ 5: 40 × 30 × 20 cm counts as 4 800 g |
| `sale.lengthCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel length |
| `sale.widthCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel width |
| `sale.heightCm` | integer | yes when `enabled` | 1 to 300 | none | Parcel height |
| `sale.customs` | object | no | — | none | What customs ask for a parcel abroad: see [Customs data](#customs-data). Leaving it out removes it |
| `sale.customs.hsCode` | string | no | 6 to 10 digits; dots and spaces are accepted and removed, ≤ 20 characters with them | none | The HS code |
| `sale.customs.description` | string | no | ≤ 150 characters, Latin letters only (Arabic, Cyrillic… are refused) | none | What the product is, in English |
| `sale.customs.material` | string | no | ≤ 60 characters, Latin letters only (Arabic, Cyrillic… are refused) | none | The main material, in English |
| `sale.customs.countryOfOrigin` | string | no | 2 capital letters (ISO 3166) | `MA` | Where it was made |
| `workshop` | object | no | — | none | Making it with the artisan |
| `workshop.enabled` | boolean | yes | — | — | Whether it can be booked. Off, the other fields may stay incomplete |
| `workshop.pricePerPerson` | integer | yes when `enabled` | 100 to 10 000 000 | none | Price per person in centimes |
| `workshop.durationMinutes` | integer | yes when `enabled` | 15 to 720 | none | Length of one session |
| `workshop.maxParticipants` | integer | yes when `enabled` | 1 to 50 | none | Seats per session |
| `workshop.minNoticeHours` | integer | no | 0 to 168 | `24` | How long before a session it can still be booked, in hours |
| `workshop.description` | string | no | ≤ 2 000 characters | none | What happens during the session |
| `workshop.meetingAddress` | object | yes when `enabled` | `countryCode` must be `MA` | none | Where it takes place |
| `workshop.meetingAddress.fullName` | string | yes | not blank, ≤ 100 characters | — | Who receives the parcel, or whom to ask for |
| `workshop.meetingAddress.phone` | string | yes | not blank, ≤ 30 characters | — | The carrier calls it |
| `workshop.meetingAddress.line1` | string | yes | not blank, ≤ 200 characters | — | Street and number |
| `workshop.meetingAddress.line2` | string | no | ≤ 200 characters | none | Second line |
| `workshop.meetingAddress.city` | string | yes | not blank, ≤ 100 characters | — | City |
| `workshop.meetingAddress.postalCode` | string | no | ≤ 20 characters | none | Postal code |
| `workshop.meetingAddress.countryCode` | string | yes | not blank, 2 capital letters (ISO 3166) | — | Country |
| `workshop.meetingAddress.isDefault` | boolean | no | — | none | Make it the default address |

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
  "name": "Tajine en terre cuite",
  "description": "Émaillé à la main à Safi.",
  "category": "POTTERY_CERAMICS",
  "materials": ["argile", "émail naturel"],
  "manufacturingProcess": "Tourné, séché une semaine, cuit deux fois.",
  "sale": {
    "enabled": true,
    "price": 45000,
    "stock": 12,
    "weightGrams": 2500,
    "lengthCm": 35,
    "widthCm": 35,
    "heightCm": 30,
    "customs": {
      "hsCode": "69120023",
      "description": "Glazed earthenware cooking pot (tajine)",
      "material": "Clay",
      "countryOfOrigin": "MA"
    }
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 30000,
    "durationMinutes": 180,
    "maxParticipants": 6,
    "minNoticeHours": 48,
    "description": "Tournez votre propre tajine.",
    "meetingAddress": {
      "fullName": "Atelier Safi",
      "phone": "+212 600 000 002",
      "line1": "Colline des potiers",
      "city": "Safi",
      "postalCode": "46000",
      "countryCode": "MA"
    }
  }
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fddc",
    "name": "Tajine en terre cuite",
    "status": "PUBLISHED",
    "publishProblems": [],
    "updatedAt": "2026-12-25T10:24:33.361Z",
    "…": "the other fields, as above"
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
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `PRODUCT_NOT_PUBLISHABLE` | It is published and this change would leave no option enabled, or its customs data incomplete while the artisan ships abroad: `details.problems` lists what is missing. Nothing was saved | Show what is missing: complete it, or "Take it out of the marketplace first" |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `DELETE /api/artisan/products/{id}`

Deletes a product. It cannot be undone.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It leaves the marketplace; its image files are deleted; past orders keep their copy of the name and price |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
DELETE /api/artisan/products/6b2e446030a1b2a0d4b9fddd HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Product deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Product deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `POST /api/artisan/products/{id}/publish`

Puts it on the marketplace. Publishing twice changes nothing.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors see it at once |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body:** none.

**Example request**

```http
POST /api/artisan/products/6b2e446030a1b2a0d4b9fddc/publish HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |
| `message` | string | no | `"Product published"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fddc",
    "name": "Tajine en terre cuite",
    "status": "PUBLISHED",
    "publishedAt": "2026-12-25T10:24:33.328Z",
    "publishProblems": [],
    "…": "the other fields, as above"
  },
  "message": "Product published"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 403 | `EMAIL_NOT_VERIFIED` | The person has not confirmed their email address yet: nothing was done | "Confirm your address first", with "Send again" ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `PRODUCT_HIDDEN` | MarocSphere hides it, even if its `status` is already `PUBLISHED` | Show `hiddenReason` and a link to the support chat |
| 409 | `PRODUCT_NOT_PUBLISHABLE` | Something is missing: `details.problems` lists it, as `publishProblems` does | List what is missing |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

Example, `409 PRODUCT_HIDDEN`:

```json
{
  "success": false,
  "requestId": "08f3c99a-ee65-4013-9cf1-bda481779dba",
  "error": {
    "code": "PRODUCT_HIDDEN",
    "message": "MarocSphere hid this product: it cannot be published until it is shown again",
    "statusCode": 409
  }
}
```

Example, `409 PRODUCT_NOT_PUBLISHABLE`:

```json
{
  "success": false,
  "requestId": "29790a3b-baf8-4979-bfab-aa55a55b9a93",
  "error": {
    "code": "PRODUCT_NOT_PUBLISHABLE",
    "message": "The product is missing what a published product needs",
    "statusCode": 409,
    "details": { "problems": ["Enable the sale, the workshop, or both"] }
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/artisan/products/{id}/unpublish`

Takes it out of the marketplace. It can be published again.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors no longer see it; bookings and orders already made stay |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body:** none.

**Example request**

```http
POST /api/artisan/products/6b2e446030a1b2a0d4b9fddc/unpublish HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |
| `message` | string | no | `"Product unpublished"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446030a1b2a0d4b9fddc",
    "name": "Tajine en terre cuite",
    "status": "UNPUBLISHED",
    "publishedAt": "2026-12-25T10:24:33.328Z",
    "publishProblems": [],
    "…": "the other fields, as above"
  },
  "message": "Product unpublished"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `CONFLICT` | It was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `GET /api/artisan/products/{id}/images`

The images of one product, in display order.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
GET /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fdde",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/faa8eeff-67a2-428c-a1d9-c35e82d440af.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/17eeddc8-51af-42ff-969d-cd4d02390efa.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp", "width": 1600, "height": 1200 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fddf",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |

**Paging and sorting:** a short list, not paged.

### `POST /api/artisan/products/{id}/images`

Uploads an image. It goes to the end of the list.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 60 photo uploads in 10 minutes per account ([basics.md](basics.md#limits)) |
| Side effects | The first image becomes the cover |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `cover` | boolean | no | `false` | `true`, `false` | Make the new image the cover |

**Body** (`multipart/form-data`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `file` | file | yes | JPEG, PNG or WebP, ≤ 10 MB, ≤ 50 million pixels (25 for a progressive JPEG); the type is read from the content | — | The photo, as the phone took it: the API turns it the right way up and makes the three sizes ([photos.md](photos.md)) |

Do not set the `Content-Type` header yourself: the browser adds the boundary.

```js
const form = new FormData();
form.append('file', input.files[0]);
```

**Example request**

```http
POST /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images?cover=true HTTP/1.1
Host: api.marocsphere.com
Content-Type: multipart/form-data; boundary=…

(the file, in the field `file`)
```

**Success: `201 Created`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The new image |
| `data.id` | string | no | The image's id |
| `data.url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data.cover` | boolean | no | Whether it is the cover, shown on cards |
| `data.sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fdde",
    "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp",
    "cover": true,
    "sizes": {
      "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/faa8eeff-67a2-428c-a1d9-c35e82d440af.webp", "width": 480, "height": 360 },
      "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/17eeddc8-51af-42ff-969d-cd4d02390efa.webp", "width": 960, "height": 720 },
      "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp", "width": 1600, "height": 1200 }
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | No `file`, or an empty one: `details.fields.file` | "Choose an image" |
| 400 | `UPLOAD_NOT_AN_IMAGE` | The file is not a JPEG, PNG or WebP image (read from its content) | Say which types are accepted |
| 400 | `UPLOAD_IMAGE_UNREADABLE` | An image, but damaged, cut, animated (WebP) or in colours for print (CMYK) | "This photo cannot be read. Save it again as a JPEG, or choose another one" |
| 400 | `UPLOAD_IMAGE_TOO_MANY_PIXELS` | More than 50 million pixels (25 million for a progressive JPEG). `details`: `width`, `height`, `maxMegapixels` | "This photo is too large (… × …). Make it smaller, or choose another one" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |
| 409 | `PRODUCT_IMAGE_LIMIT_REACHED` | The product already has 10 images | Say the limit; hide the upload button at 10 |
| 413 | `UPLOAD_TOO_LARGE` | The file is over 10 MB | Say the limit; best checked before sending |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not `multipart/form-data` | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many uploads | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |
| 503 | `UPLOAD_BUSY` | Too many photos arrived at once and this one did not get its turn within 45 seconds: nothing changed | "Many photos are being sent. Try again in a minute" |
| 503 | `STORAGE_UNAVAILABLE` | The file store did not answer: nothing changed | "Try again" |

Example, `400 UPLOAD_NOT_AN_IMAGE`:

```json
{
  "success": false,
  "requestId": "d2713f8f-3dae-426d-a520-c4fdbeb1e00e",
  "error": {
    "code": "UPLOAD_NOT_AN_IMAGE",
    "message": "The file must be a JPEG, PNG or WebP image",
    "statusCode": 400
  }
}
```

**Paging and sorting:** not a list.

### `PUT /api/artisan/products/{id}/images/order`

Puts the images in a new order.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `imageIds` | string array | yes | — | — | Every image id of the item, each exactly once, in the new order |

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images/order HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "imageIds": ["6b2e446130a1b2a0d4b9fddf", "6b2e446130a1b2a0d4b9fdde"] }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | array of objects | no | The images in their new order |
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fddf",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fdde",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/faa8eeff-67a2-428c-a1d9-c35e82d440af.webp", "width": 480, "height": 360 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/17eeddc8-51af-42ff-969d-cd4d02390efa.webp", "width": 960, "height": 720 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/aaa51258-96cb-47b6-a07d-28832707be36.webp", "width": 1600, "height": 1200 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | The list is not every image id exactly once: `details.fields.imageIds` | Reload the images |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine | "This product no longer exists", back to the list |
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** a short list, not paged.

### `PUT /api/artisan/products/{id}/images/{imageId}`

Replaces an image's file; it keeps its id, its place and its cover flag.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 60 photo uploads in 10 minutes per account ([basics.md](basics.md#limits)) |
| Side effects | The old file is deleted; the `url` changes |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |
| `imageId` | string (24 hex characters) | The image |

**Body** (`multipart/form-data`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `file` | file | yes | JPEG, PNG or WebP, ≤ 10 MB, ≤ 50 million pixels (25 for a progressive JPEG); the type is read from the content | — | The photo, as the phone took it: the API turns it the right way up and makes the three sizes ([photos.md](photos.md)) |

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images/6b2e446130a1b2a0d4b9fdde HTTP/1.1
Host: api.marocsphere.com
Content-Type: multipart/form-data; boundary=…

(the file, in the field `file`)
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The image, with its new `url` |
| `data.id` | string | no | The image's id |
| `data.url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data.cover` | boolean | no | Whether it is the cover, shown on cards |
| `data.sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": {
    "id": "6b2e446130a1b2a0d4b9fdde",
    "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/8bdc194a-9e58-46f1-bc8e-0a204fdc6e1e.webp",
    "cover": true,
    "sizes": {
      "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/348fbbba-ac9f-4a03-a5d1-276fcfb9c5f5.webp", "width": 480, "height": 320 },
      "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/bf985888-8b66-4366-91ad-72f13713c7d6.webp", "width": 960, "height": 640 },
      "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/8bdc194a-9e58-46f1-bc8e-0a204fdc6e1e.webp", "width": 1600, "height": 1067 }
    }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | No `file`, or an empty one: `details.fields.file` | "Choose an image" |
| 400 | `UPLOAD_NOT_AN_IMAGE` | The file is not a JPEG, PNG or WebP image (read from its content) | Say which types are accepted |
| 400 | `UPLOAD_IMAGE_UNREADABLE` | An image, but damaged, cut, animated (WebP) or in colours for print (CMYK) | "This photo cannot be read. Save it again as a JPEG, or choose another one" |
| 400 | `UPLOAD_IMAGE_TOO_MANY_PIXELS` | More than 50 million pixels (25 million for a progressive JPEG). `details`: `width`, `height`, `maxMegapixels` | "This photo is too large (… × …). Make it smaller, or choose another one" |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |
| 413 | `UPLOAD_TOO_LARGE` | The file is over 10 MB | Say the limit; best checked before sending |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not `multipart/form-data` | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many uploads | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |
| 503 | `UPLOAD_BUSY` | Too many photos arrived at once and this one did not get its turn within 45 seconds: nothing changed | "Many photos are being sent. Try again in a minute" |
| 503 | `STORAGE_UNAVAILABLE` | The file store did not answer: nothing changed | "Try again" |

**Paging and sorting:** not a list.

### `PUT /api/artisan/products/{id}/images/{imageId}/cover`

Makes an image the cover, the one shown on cards.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | The previous cover loses the flag |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |
| `imageId` | string (24 hex characters) | The image |

**Body:** none.

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images/6b2e446130a1b2a0d4b9fddf/cover HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | array of objects | no | All the images |
| `data[].id` | string | no | The image's id |
| `data[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `data[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `data[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446130a1b2a0d4b9fddf",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
      "cover": true,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
      }
    },
    {
      "id": "6b2e446130a1b2a0d4b9fdde",
      "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/8bdc194a-9e58-46f1-bc8e-0a204fdc6e1e.webp",
      "cover": false,
      "sizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/348fbbba-ac9f-4a03-a5d1-276fcfb9c5f5.webp", "width": 480, "height": 320 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/bf985888-8b66-4366-91ad-72f13713c7d6.webp", "width": 960, "height": 640 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/8bdc194a-9e58-46f1-bc8e-0a204fdc6e1e.webp", "width": 1600, "height": 1067 }
      }
    }
  ]
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** a short list, not paged.

### `DELETE /api/artisan/products/{id}/images/{imageId}`

Removes an image.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Its file is deleted; when it was the cover, the first image left becomes the cover |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |
| `imageId` | string (24 hex characters) | The image |

**Example request**

```http
DELETE /api/artisan/products/6b2e446030a1b2a0d4b9fddc/images/6b2e446130a1b2a0d4b9fdde HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | `"Image deleted"`: a note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Image deleted" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product of mine, or no such image in it | Reload the images |
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list, the form with its two options, the image manager (upload, order, cover, replace, remove).
- **States:** loading, empty, error (with a retry), success; a photo being sent (a few seconds each: show it, and send several one after the other); no product yet, draft with what is missing, published, taken out, hidden by MarocSphere, 10 images reached.
- **Hidden by MarocSphere** (`hiddenAt` is set): on the list, a mark on the line; on its page, "Hidden by MarocSphere since …" with
  `hiddenReason`, and the publish button disabled. The two notifications: [notifications.md](notifications.md).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): one text per error code of this feature (`PRODUCT_IMAGE_LIMIT_REACHED`, `PRODUCT_NOT_PUBLISHABLE`, `PRODUCT_HIDDEN`, `UPLOAD_NOT_AN_IMAGE`, `UPLOAD_IMAGE_UNREADABLE`, `UPLOAD_IMAGE_TOO_MANY_PIXELS`, `UPLOAD_BUSY`), and the texts of the
  screens, including one text per category and status; `publishProblems` is in English: show your own text. Suggested names: `PRODUCT.ERROR.<CODE>` and `PRODUCT.<KEY>`.
- **Customs data:** four fields under the sale option, shown as required when the artisan ships abroad, with a help text and
  examples per category (for pottery: `6912.00`, "Glazed earthenware cooking pot", "Clay"), and a reminder to check the code with
  the customs office. On the list, a mark on a published product whose `publishProblems` is not empty: "Not sold abroad:
  customs data missing". When the artisan switches on "I ship abroad" in their profile, tell them so.
- **Rules to respect:** type prices in dirhams and send centimes; send the whole product on save, `sale.customs` included; ask before deleting.

## What changed for existing screens

Since P5.2 (2026-12-29), each photo has three `sizes`, and the cover `coverSizes`: show `card` in the list and the image manager
([photos.md](photos.md)). An upload lasts a few seconds more, and three new errors exist: `UPLOAD_BUSY`, `UPLOAD_IMAGE_UNREADABLE`,
`UPLOAD_IMAGE_TOO_MANY_PIXELS`. The photo as it was sent is no longer published. Today's code keeps working.

Since P2.2 (2026-12-29), `sale.customs` exists. **Breaking for an artisan who ships abroad:** they can no longer publish a
product, nor save a published one, without it. A form that does not send `sale.customs` erases it. Put the new form online
before this version of the API, or with it.

Since P2.8 (2026-12-28), `ratingAverage` and `ratingCount` are gone: they were always `0`, products have no rating of their own.

Two new fields, `hiddenAt` and `hiddenReason`, and one new error when publishing, `PRODUCT_HIDDEN` (P1.9). Today's
code keeps working; until the screens show them, a hidden product looks published while visitors do not see it.
