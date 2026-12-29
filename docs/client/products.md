# Products on the marketplace

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Visitors browse the artisans' pieces. A product may be **sold** (shipped to the buyer), be the subject
of a **workshop** (people book a session to make it with the artisan), or both. Only published products
of enabled artisans are there, and MarocSphere can hide one: it is then gone for everyone, at once.

**Screens that need it:** product list, product page, artisan page.

## The flow

1. The visitor opens the list → [`GET /api/public/products`](#get-apipublicproducts) → cards; filters and sort are in the page's address.
2. They open one → [`GET /api/public/products/{id}`](#get-apipublicproductsid) → the product page. A `404` is a real "not found" page.
3. `sale` is there → "Add to cart" ([cart-and-checkout.md](cart-and-checkout.md)). `workshop` is there → "Book" with its free times ([bookings.md](bookings.md)).
4. The artisan's page shows their other pieces → [`GET /api/public/artisans/{id}/products`](#get-apipublicartisansidproducts) and their commitment → [`GET /api/public/artisans/{id}/sustainability`](#get-apipublicartisansidsustainability).

## A product card

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `category` | string | no | Category. One of `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `sale` | object | yes | Buying it online; `null` when it is not sold |
| `sale.price` | integer | no | Price in centimes |
| `sale.currency` | string | no | Always `MAD` |
| `sale.stock` | integer | no | Pieces left |
| `sale.inStock` | boolean | no | `false` when none is left |
| `workshop` | object | yes | The workshop; `null` when there is none |
| `workshop.pricePerPerson` | integer | no | Price per person in centimes |
| `workshop.currency` | string | no | Always `MAD` |
| `workshop.durationMinutes` | integer | no | Length of one session |
| `workshop.maxParticipants` | integer | no | Seats per session |
| `workshop.minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `workshop.description` | string | yes | What happens during the session |
| `workshop.city` | string | yes | Where it takes place; the full address is given once a booking is confirmed |
| `sustainabilityBadge` | string | yes | The sustainability badge; `null` when the product was not assessed. One of `NONE`, `BRONZE`, `SILVER`, `GOLD`, `PLATINUM`, `MASTER_ARTISAN` |
| `artisan` | object | no | Who makes it |
| `artisan.id` | string | no | The artisan's id |
| `artisan.firstName` | string | yes | First name; `null` once the account is closed |
| `artisan.lastName` | string | yes | Last name; `null` once the account is closed |
| `artisan.city` | string | yes | City |
| `artisan.cooperativeName` | string | yes | Their cooperative; `null` when independent |
| `artisan.ratingAverage` | number | no | The artisan's average rating, one decimal; `0` when there is none |
| `artisan.ratingCount` | integer | no | The artisan's number of reviews |
| `publishedAt` | string (UTC time) | no | When it went on the marketplace |

```json
{
  "id": "5eed00090000000000000002",
  "name": "Assiette décorée",
  "category": "POTTERY_CERAMICS",
  "coverUrl": null,
  "coverSizes": null,
  "sale": { "price": 18000, "currency": "MAD", "stock": 30, "inStock": true },
  "workshop": null,
  "sustainabilityBadge": null,
  "artisan": {
    "id": "5eed00030000000000000001",
    "firstName": "Fatima",
    "lastName": "Zahra",
    "city": "Safi",
    "cooperativeName": "Coopérative Poterie de Safi",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "publishedAt": "2026-12-01T12:00:00Z"
}
```

## A product page

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `description` | string | yes | Description |
| `category` | string | no | Category. One of `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `materials` | string array | no | Materials |
| `manufacturingProcess` | string | yes | How it is made |
| `sale` | object | yes | Buying it online; `null` when it is not sold |
| `sale.price` | integer | no | Price in centimes |
| `sale.currency` | string | no | Always `MAD` |
| `sale.stock` | integer | no | Pieces left |
| `sale.inStock` | boolean | no | `false` when none is left |
| `workshop` | object | yes | The workshop; `null` when there is none |
| `workshop.pricePerPerson` | integer | no | Price per person in centimes |
| `workshop.currency` | string | no | Always `MAD` |
| `workshop.durationMinutes` | integer | no | Length of one session |
| `workshop.maxParticipants` | integer | no | Seats per session |
| `workshop.minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `workshop.description` | string | yes | What happens during the session |
| `workshop.city` | string | yes | Where it takes place; the full address is given once a booking is confirmed |
| `images[]` | array of objects | no | The images, in display order |
| `images[].id` | string | no | The image's id |
| `images[].url` | string | no | The permanent address of its largest size: use it as it is, never build one |
| `images[].cover` | boolean | no | Whether it is the cover, shown on cards |
| `images[].sizes` | object | yes | Its three sizes, `card`, `page` and `full`, each with `url`, `width`, `height`: [photos.md](photos.md) |
| `coverUrl` | string | yes | The cover image; `null` without an image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `sustainability` | object | yes | The sustainability form and score; `null` when the product was not assessed |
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
| `artisan` | object | no | Who makes it |
| `artisan.id` | string | no | The artisan's id |
| `artisan.firstName` | string | yes | First name; `null` once the account is closed |
| `artisan.lastName` | string | yes | Last name; `null` once the account is closed |
| `artisan.city` | string | yes | City |
| `artisan.cooperativeName` | string | yes | Their cooperative; `null` when independent |
| `artisan.ratingAverage` | number | no | The artisan's average rating, one decimal; `0` when there is none |
| `artisan.ratingCount` | integer | no | The artisan's number of reviews |
| `publishedAt` | string (UTC time) | no | When it went on the marketplace |

```json
{
  "id": "6b2e446030a1b2a0d4b9fddc",
  "name": "Tajine en terre cuite",
  "description": "Émaillé à la main à Safi.",
  "category": "POTTERY_CERAMICS",
  "materials": ["argile", "émail naturel"],
  "manufacturingProcess": "Tourné, séché une semaine, cuit deux fois.",
  "sale": { "price": 45000, "currency": "MAD", "stock": 12, "inStock": true },
  "workshop": {
    "pricePerPerson": 30000,
    "currency": "MAD",
    "durationMinutes": 180,
    "maxParticipants": 6,
    "minNoticeHours": 48,
    "description": "Tournez votre propre tajine.",
    "city": "Safi"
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
  "artisan": {
    "id": "5eed00030000000000000001",
    "firstName": "Fatima",
    "lastName": "Zahra",
    "city": "Safi",
    "cooperativeName": "Coopérative Poterie de Safi",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "publishedAt": "2026-12-25T10:24:33.479Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/products`](#get-apipublicproducts) | The published products, as cards. |
| [`GET /api/public/products/{id}`](#get-apipublicproductsid) | One published product. |
| [`GET /api/public/artisans/{id}/products`](#get-apipublicartisansidproducts) | One artisan's published products, as cards. |
| [`GET /api/public/artisans/{id}/sustainability`](#get-apipublicartisansidsustainability) | One artisan's sustainability totals, over their assessed products that visitors can see. |

### `GET /api/public/products`

The published products, as cards.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `q` | string | no | none | — | Words in the name or description, any of them |
| `category` | string (one of) | no | none | `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` | One category |
| `offering` | string (one of) | no | none | `SALE`, `WORKSHOP` | Only products to buy, or only those with a workshop |
| `minPrice` | integer | no | none | centimes | Lowest price, included |
| `maxPrice` | integer | no | none | centimes | Highest price, included |
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc` | Order. With `q` and no `sort`, the best matches come first |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/products?offering=SALE&sort=price_asc&limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a product card](#a-product-card) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "5eed00090000000000000002",
      "name": "Assiette décorée",
      "category": "POTTERY_CERAMICS",
      "coverUrl": null,
      "coverSizes": null,
      "sale": { "price": 18000, "currency": "MAD", "stock": 30, "inStock": true },
      "workshop": null,
      "sustainabilityBadge": null,
      "artisan": {
        "id": "5eed00030000000000000001",
        "firstName": "Fatima",
        "lastName": "Zahra",
        "city": "Safi",
        "cooperativeName": "Coopérative Poterie de Safi",
        "ratingAverage": 0,
        "ratingCount": 0
      },
      "publishedAt": "2026-12-01T12:00:00Z"
    }
  ],
  "meta": { "total": 6, "page": 1, "limit": 1, "pages": 6 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "3f830550-e03c-4934-81f0-ce4c52bec679",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": { "fields": { "sort": "sort is newest, price_asc or price_desc" } }
  }
}
```

**Paging and sorting:** paged; `meta.total` is the number of results to show.

**Which price is read:**

| `offering` | Price range (`minPrice`, `maxPrice`) | Price sort |
|---|---|---|
| `SALE` | The sale price | The sale price |
| `WORKSHOP` | The workshop's price per person | The workshop's price per person |
| not sent | Either one: a product is found when its sale price **or** its workshop's price is in the range | The sale price, only products to buy; a price range then reads the sale price too |

### `GET /api/public/products/{id}`

One published product.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
GET /api/public/products/6b2e446030a1b2a0d4b9fddc HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product page](#a-product-page) |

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
    "sale": { "price": 45000, "currency": "MAD", "stock": 12, "inStock": true },
    "workshop": {
      "pricePerPerson": 30000,
      "currency": "MAD",
      "durationMinutes": 180,
      "maxParticipants": 6,
      "minNoticeHours": 48,
      "description": "Tournez votre propre tajine.",
      "city": "Safi"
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
    "artisan": {
      "id": "5eed00030000000000000001",
      "firstName": "Fatima",
      "lastName": "Zahra",
      "city": "Safi",
      "cooperativeName": "Coopérative Poterie de Safi",
      "ratingAverage": 0,
      "ratingCount": 0
    },
    "publishedAt": "2026-12-25T10:24:33.479Z"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | Unknown, not published, deleted, hidden by MarocSphere, or its artisan is suspended | A real "not found" page (HTTP 404 from the server page) |

**Paging and sorting:** not a list.

### `GET /api/public/artisans/{id}/products`

One artisan's published products, as cards.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | 300 calls a minute per internet address, all the public lists, searches and slots together ([basics.md](basics.md#limits)) |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `sort` | string | no | `newest` | `newest`, `price_asc`, `price_desc` | Order |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/public/artisans/5eed00030000000000000001/products?limit=1 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a product card](#a-product-card) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2e446030a1b2a0d4b9fddc",
      "name": "Tajine en terre cuite",
      "category": "POTTERY_CERAMICS",
      "coverUrl": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp",
      "coverSizes": {
        "card": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/74b90965-1e44-41ff-9839-56982fddb3e6.webp", "width": 480, "height": 640 },
        "page": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/f4fc8d4c-5e5c-4457-8741-d05e18badb31.webp", "width": 960, "height": 1280 },
        "full": { "url": "https://images.marocsphere.com/products/6b2e446030a1b2a0d4b9fddc/c046e1f8-81df-4a6a-9f32-0ee7e3d99f68.webp", "width": 1600, "height": 2133 }
      },
      "sale": { "price": 45000, "currency": "MAD", "stock": 12, "inStock": true },
      "workshop": {
        "pricePerPerson": 30000,
        "currency": "MAD",
        "durationMinutes": 180,
        "maxParticipants": 6,
        "minNoticeHours": 48,
        "description": "Tournez votre propre tajine.",
        "city": "Safi"
      },
      "sustainabilityBadge": "MASTER_ARTISAN",
      "artisan": {
        "id": "5eed00030000000000000001",
        "firstName": "Fatima",
        "lastName": "Zahra",
        "city": "Safi",
        "cooperativeName": "Coopérative Poterie de Safi",
        "ratingAverage": 0,
        "ratingCount": 0
      },
      "publishedAt": "2026-12-25T10:24:33.479Z"
    }
  ],
  "meta": { "total": 3, "page": 1, "limit": 1, "pages": 3 }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `sort` is not one of the values, or the paging is out of range | A bug in the app: show a generic error |
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |
| 429 | `RATE_LIMITED` | Too many lists and searches from this internet address | Say how long to wait, from `details.retryAfterSeconds` ([basics.md](basics.md#limits)) |

**Paging and sorting:** paged; `sort` as in the product list.

### `GET /api/public/artisans/{id}/sustainability`

One artisan's sustainability totals, over their assessed products that visitors can see.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The artisan |

**Example request**

```http
GET /api/public/artisans/5eed00030000000000000001/sustainability HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.productsAssessed` | integer | no | Products with a score |
| `data.averageScore` | number | no | Average score |
| `data.overallBadge` | string | no | The badge of the average score; `NONE` without an assessed product |
| `data.totalCarbonSavedKg` | number | no | CO₂ saved against a mass-produced piece (12 kg each), in kg |
| `data.totalWaterSavedLiters` | number | no | Water saved against a mass-produced piece (850 L each), in litres |
| `data.ecoInnovationCount` | integer | no | Products using natural dyes, recycled or organic materials |
| `data.ecoFriendlyProducts` | integer | no | Products with `GOLD` or better |
| `data.totalEstimatedCo2` | number | no | Estimated CO₂ of all of them, in kg |
| `data.avgCo2PerProduct` | number | no | Average CO₂ per product, in kg |
| `data.localMaterialPercent` | number | no | Average share sourced locally, in percent |
| `data.recycledMaterialPercent` | number | no | Average share of recycled material, in percent |
| `data.renewableEnergyPercent` | number | no | Share of products made with renewable energy, in percent |

```json
{
  "success": true,
  "data": {
    "productsAssessed": 2,
    "averageScore": 77.8,
    "overallBadge": "PLATINUM",
    "totalCarbonSavedKg": 10.6,
    "totalWaterSavedLiters": 680,
    "ecoInnovationCount": 2,
    "ecoFriendlyProducts": 2,
    "totalEstimatedCo2": 13.4,
    "avgCo2PerProduct": 6.7,
    "localMaterialPercent": 85,
    "recycledMaterialPercent": 0,
    "renewableEnergyPercent": 50
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | Unknown, or not on the marketplace any more (suspended, closed or not listed) | A real "not found" page (HTTP 404 from the server page) |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the list with its filters, the product page, the products and totals on the artisan's page.
- **States:** loading, empty, error (with a retry), success; no result (offer to clear the filters), out of stock (`sale.inStock` is `false`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per category, per badge and per sustainability value. Suggested names: `PRODUCT.ERROR.<CODE>` and `PRODUCT.<KEY>`.
- **Filters:** category, price range, buy or workshop, sort; all in the page's address, with a "clear filters" button and the number of results. Offer the two price sorts only once "buy" or "workshop" is chosen: a sale price and a price per person do not compare.
- **Rules to respect:** use the image `url` as it is; the stars are the artisan's (`artisan.ratingAverage`): put them beside the artisan's name, never as the product's, and nothing when `artisan.ratingCount` is `0`; when a product has both a sale and a workshop, show both prices; say that a workshop's exact address is given once the booking is confirmed.

## What changed for existing screens

Since P2.8 (2026-12-28):

- `ratingAverage` and `ratingCount` are gone from the product card and the product page (they were always `0`). Remove
  them from the cards, the page and its `aggregateRating` (JSON-LD): the artisan's rating is not the product's, so it
  does not go there. The artisan's own rating is new, in `artisan`.
- `sort=rating` answers `400 VALIDATION_ERROR`.
- A price range without `offering` also finds workshops. It used to leave out every product offered only as a workshop.

Since P1.9 (2026-12-26), MarocSphere can hide a product: its page answers the same `404` as a product that is not
published, and the lists leave it out. Nothing to change in the app.
