# Sustainability

> For: partner-dash (artisans). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

The artisan answers questions about a product's materials, production and transport. The server works out
a score (0 to 100), a badge, and an estimate of the CO₂ and water used. Visitors see the badge.

**Screens that need it:** sustainability form of a product, sustainability dashboard.

## The flow

1. On a product the artisan opens the form, filled in from the product's `sustainability` ([my-products.md](my-products.md)).
2. They save → [`PUT /api/artisan/products/{id}/sustainability`](#put-apiartisanproductsidsustainability) → the score and the badge.
3. The dashboard → [`GET /api/artisan/sustainability/dashboard`](#get-apiartisansustainabilitydashboard) → totals over all their products.

## Badges

| `badge` | Score |
|---|---|
| `NONE` | below 15 |
| `BRONZE` | from 15 |
| `SILVER` | from 30 |
| `GOLD` | from 50 (counted as eco-friendly) |
| `PLATINUM` | from 70 |
| `MASTER_ARTISAN` | from 85 |

## The form and its result

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `materials` | object | no | The materials |
| `materials.mainMaterial` | string | yes | Main material |
| `materials.rawMaterialSource` | string | no | Where the raw material comes from. One of `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` |
| `materials.materialSource` | string | no | Where the other materials come from. One of `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` |
| `materials.usesNaturalDyes` | boolean | no | Natural dyes |
| `materials.usesRecycledMaterials` | boolean | no | Recycled materials |
| `materials.usesOrganicMaterials` | boolean | no | Organic materials |
| `materials.recycledMaterialPercent` | integer | yes | Share of recycled material, in percent |
| `materials.localSourcingPercent` | integer | yes | Share sourced locally, in percent |
| `materials.productWeightKg` | number | yes | Weight of the piece in kg |
| `production` | object | no | The production |
| `production.productionType` | string | no | How it is made. One of `HANDMADE`, `MIXED`, `MACHINE_ASSISTED` |
| `production.productionHours` | number | yes | Hours of work |
| `production.energySource` | string | no | Energy used. One of `SOLAR`, `WIND`, `HYDRO`, `MIXED`, `FOSSIL` |
| `production.usesRenewableEnergy` | boolean | no | Renewable energy |
| `production.waterRecycling` | boolean | no | Water is recycled |
| `production.waterUsageLiters` | number | yes | Water used, the artisan's own figure |
| `production.wasteRecycledPercent` | integer | yes | Share of the waste recycled, in percent |
| `production.recyclesWaste` | boolean | no | Waste is recycled |
| `logistics` | object | no | The packing and transport |
| `logistics.packagingType` | string | no | Packaging. One of `ECO_FRIENDLY`, `RECYCLED`, `STANDARD`, `PLASTIC_HEAVY` |
| `logistics.transportDistanceKm` | number | yes | Distance the materials travel, in km |
| `logistics.usesLocalSuppliers` | boolean | no | Local suppliers |
| `logistics.usesRecycledMaterialsPractice` | boolean | no | Recycled materials in packing and transport |
| `computed` | object | no | What the server worked out from the form |
| `computed.score` | number | no | 0 to 100 |
| `computed.badge` | string | no | From the score: `NONE` below 15, `BRONZE` from 15, `SILVER` from 30, `GOLD` from 50, `PLATINUM` from 70, `MASTER_ARTISAN` from 85 |
| `computed.carbonFootprintKg` | number | no | Estimated CO₂, in kg |
| `computed.waterUsageLiters` | number | no | Water used, in litres: the artisan's figure or an estimate |
| `computed.materialCo2` | number | no | Part of the CO₂ due to materials |
| `computed.productionCo2` | number | no | Part due to production |
| `computed.transportCo2` | number | no | Part due to transport |
| `computed.packagingCo2` | number | no | Part due to packaging |
| `computed.assessedAt` | string (UTC time) | no | When the score was worked out |

```json
{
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
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`PUT /api/artisan/products/{id}/sustainability`](#put-apiartisanproductsidsustainability) | Saves the form, or replaces it, and works out the score. |
| [`GET /api/artisan/sustainability/dashboard`](#get-apiartisansustainabilitydashboard) | My totals over my assessed products, drafts included. |

### `PUT /api/artisan/products/{id}/sustainability`

Saves the form, or replaces it, and works out the score.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | Visitors of a published product see the new badge |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `materials` | object | yes | — | — | The materials |
| `materials.mainMaterial` | string | no | ≤ 80 characters | none | Main material |
| `materials.rawMaterialSource` | string | yes | `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` | — | Where the raw material comes from |
| `materials.materialSource` | string | no | `LOCAL`, `REGIONAL`, `NATIONAL`, `INTERNATIONAL`, `UNKNOWN` | `LOCAL` | Where the other materials come from |
| `materials.usesNaturalDyes` | boolean | no | — | `false` | Natural dyes |
| `materials.usesRecycledMaterials` | boolean | no | — | `false` | Recycled materials |
| `materials.usesOrganicMaterials` | boolean | no | — | `false` | Organic materials |
| `materials.recycledMaterialPercent` | integer | no | 0 to 100 | none | Share of recycled material, in percent |
| `materials.localSourcingPercent` | integer | no | 0 to 100 | none | Share sourced locally, in percent |
| `materials.productWeightKg` | number | no | 0 to 1 000 | none | Weight of the piece in kg |
| `production` | object | yes | — | — | The production |
| `production.productionType` | string | no | `HANDMADE`, `MIXED`, `MACHINE_ASSISTED` | `HANDMADE` | How it is made |
| `production.productionHours` | number | no | 0 to 10 000 | none | Hours of work |
| `production.energySource` | string | yes | `SOLAR`, `WIND`, `HYDRO`, `MIXED`, `FOSSIL` | — | Energy used |
| `production.usesRenewableEnergy` | boolean | no | — | `false` | Renewable energy |
| `production.waterRecycling` | boolean | no | — | `false` | Water is recycled |
| `production.waterUsageLiters` | number | no | 0 to 1 000 000 | none | Water used in litres; left out, the server estimates it |
| `production.wasteRecycledPercent` | integer | no | 0 to 100 | none | Share of the waste recycled, in percent |
| `production.recyclesWaste` | boolean | no | — | `false` | Waste is recycled |
| `logistics` | object | yes | — | — | The packing and transport |
| `logistics.packagingType` | string | yes | `ECO_FRIENDLY`, `RECYCLED`, `STANDARD`, `PLASTIC_HEAVY` | — | Packaging |
| `logistics.transportDistanceKm` | number | no | 0 to 50 000 | none | Distance the materials travel, in km |
| `logistics.usesLocalSuppliers` | boolean | no | — | `false` | Local suppliers |
| `logistics.usesRecycledMaterialsPractice` | boolean | no | — | `false` | Recycled materials in packing and transport |

**Example request**

```http
PUT /api/artisan/products/6b2e446030a1b2a0d4b9fddc/sustainability HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{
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
  }
}
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [the form and its result](#the-form-and-its-result) |

```json
{
  "success": true,
  "data": {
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
| 409 | `CONFLICT` | The product was changed at the same moment elsewhere | Reload it, then let the person try again |

**Paging and sorting:** not a list.

### `GET /api/artisan/sustainability/dashboard`

My totals over my assessed products, drafts included. They are worked out on each call.

| | |
|---|---|
| Who may call it | A signed-in `ARTISAN`, for their own data only |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/artisan/sustainability/dashboard HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.totalProducts` | integer | no | All my products, assessed or not |
| `data.summary` | object | no | The totals over the assessed ones, drafts included |
| `data.summary.productsAssessed` | integer | no | Products with a score |
| `data.summary.averageScore` | number | no | Average score |
| `data.summary.overallBadge` | string | no | The badge of the average score; `NONE` without an assessed product |
| `data.summary.totalCarbonSavedKg` | number | no | CO₂ saved against a mass-produced piece (12 kg each), in kg |
| `data.summary.totalWaterSavedLiters` | number | no | Water saved against a mass-produced piece (850 L each), in litres |
| `data.summary.ecoInnovationCount` | integer | no | Products using natural dyes, recycled or organic materials |
| `data.summary.ecoFriendlyProducts` | integer | no | Products with `GOLD` or better |
| `data.summary.totalEstimatedCo2` | number | no | Estimated CO₂ of all of them, in kg |
| `data.summary.avgCo2PerProduct` | number | no | Average CO₂ per product, in kg |
| `data.summary.localMaterialPercent` | number | no | Average share sourced locally, in percent |
| `data.summary.recycledMaterialPercent` | number | no | Average share of recycled material, in percent |
| `data.summary.renewableEnergyPercent` | number | no | Share of products made with renewable energy, in percent |
| `data.badgeCounts` | object | no | Number of products per badge: one key per badge (`NONE` to `MASTER_ARTISAN`), `0` included |

```json
{
  "success": true,
  "data": {
    "totalProducts": 3,
    "summary": {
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
    },
    "badgeCounts": { "NONE": 0, "BRONZE": 0, "SILVER": 0, "GOLD": 1, "PLATINUM": 0, "MASTER_ARTISAN": 1 }
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | Signed in with another role | Send the person to the app of their role ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | The account has no such profile: it should not happen | A generic error, with a link to support |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the form in three parts, the result, the dashboard.
- **States:** loading, empty, error (with a retry), success; no product assessed yet (zeros and `NONE`).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens, including one text per badge and per answer of the form. Suggested names: `SUSTAINABILITY.ERROR.<CODE>` and `SUSTAINABILITY.<KEY>`.
- **Rules to respect:** send the whole form each time: it replaces the saved one; show the score and the badge the server answers, never work them out in the app; an artisan with no assessed product gets zeros and `NONE`, not an error

## What changed for existing screens

Nothing: this document describes the API as it already is.
