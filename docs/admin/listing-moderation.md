# Products and experiences: moderation

> For: admin-dash (staff). Added 2026-12-26 (P1.9), last changed 2026-12-29 (P5.2).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff see every product (of the artisans) and every experience (of the guides), drafts included. They can hide
one, with a reason, and show it again. A hidden product or experience leaves the marketplace at once. Its artisan
or guide is told in their app, reads the reason, can correct it or delete it, and cannot publish it: only staff can
show it again.

**Screens that need it:** product list, experience list, one product, one experience, and a link to them from the
page of an artisan ([artisan-accounts.md](artisan-accounts.md)) or a guide ([guide-accounts.md](guide-accounts.md)).

## The flow

1. The person opens a list → [`GET /api/admin/products`](#get-apiadminproducts) or [`GET /api/admin/experiences`](#get-apiadminexperiences), with filters. From an account page: the same list with `artisanId` or `guideId`, the profile id of that account.
2. They open one → [`GET /api/admin/products/{id}`](#get-apiadminproductsid) or [`GET /api/admin/experiences/{id}`](#get-apiadminexperiencesid).
3. It should not be there → a dialog asks for the reason → [`POST /api/admin/products/{id}/hide`](#post-apiadminproductsidhide) or [`POST /api/admin/experiences/{id}/hide`](#post-apiadminexperiencesidhide) → the page shows "hidden", since when and why.
4. The reason is wrong → the same call with the new reason.
5. It is corrected, or was a mistake → [`POST /api/admin/products/{id}/unhide`](#post-apiadminproductsidunhide) or [`POST /api/admin/experiences/{id}/unhide`](#post-apiadminexperiencesidunhide).

## Rules

- Anything that is not deleted can be hidden: a draft, or something its owner took out, too. They then cannot publish it.
- Showing it again gives back the `status` its owner left: if they took it out meanwhile, it does not return to the marketplace until they publish it.
- An edit by its owner never shows it again. There is no "corrected" signal: they write to support.
- Bookings and orders already made or being paid go on. To stop one, cancel it: [bookings-management.md](bookings-management.md), [orders-management.md](orders-management.md).
- A deletion by its owner erases the photos. The rest stays: open it by its id.
- Every hide and every return is in the audit log ([audit-log.md](audit-log.md)): `details.product` (`name`, `reason`) or `details.experience` (`title`, `reason`); no `reason` when it is shown again.

## A product

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `description` | string | yes | Description |
| `category` | string | no | One of `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `materials` | string array | no | Materials |
| `manufacturingProcess` | string | yes | How it is made |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` or `UNPUBLISHED` (taken out by its artisan) |
| `publishedAt` | string (UTC time) | yes | When it was last published |
| `onMarketplace` | boolean | no | Whether visitors see it now: published, not deleted, not hidden, and `artisanEnabled` |
| `artisanEnabled` | boolean | no | Whether the artisan's account is enabled |
| `hiddenAt` | string (UTC time) | yes | Since when staff hide it; `null` when they do not. Changing the reason does not change it |
| `hiddenReason` | string | yes | Why: its artisan reads it |
| `hiddenBy` | string | yes | The account id of the staff member who hid it, or changed the reason last. The artisan never sees it |
| `sale` | object | yes | Buying it online; `null` when never filled in. An option that is not `enabled` may have empty fields |
| `sale.enabled` | boolean | no | Whether it can be bought |
| `sale.price` | integer | yes | Price in centimes |
| `sale.currency` | string | no | Always `MAD` |
| `sale.stock` | integer | yes | Pieces left |
| `sale.weightGrams` | integer | yes | Weight, packed |
| `sale.lengthCm`, `sale.widthCm`, `sale.heightCm` | integer | yes | Size of the box |
| `sale.customs` | object | yes | What customs ask for a parcel abroad; `null` when nothing was filled in |
| `sale.customs.hsCode` | string | yes | The HS code, the international number that classifies goods: 6 to 10 digits |
| `sale.customs.description` | string | yes | What the product is, in English |
| `sale.customs.material` | string | yes | The main material, in English |
| `sale.customs.countryOfOrigin` | string | no | Where it was made (ISO 3166) |
| `workshop` | object | yes | The workshop to book; `null` when never filled in |
| `workshop.enabled` | boolean | no | Whether it can be booked |
| `workshop.pricePerPerson` | integer | yes | Price per person in centimes |
| `workshop.currency` | string | no | Always `MAD` |
| `workshop.durationMinutes` | integer | yes | Length of one session |
| `workshop.maxParticipants` | integer | yes | Seats per session |
| `workshop.minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `workshop.description` | string | yes | What happens there |
| `workshop.meetingAddress` | object | yes | The full address, which visitors do not see: `fullName`, `phone`, `line1`, `line2`, `city`, `postalCode`, `countryCode`; `id` and `isDefault` mean nothing here |
| `images[]` | array of objects | no | The images, in display order: `id`, `url` (use it as it is), `cover` (whether it is the cover), `sizes` ([photos.md](photos.md)). Empty once the product is deleted |
| `coverUrl` | string | yes | The cover image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `sustainability` | object | yes | The artisan's answers and the score worked out from them; `null` when not filled in. `materials`, `production` and `logistics` hold the answers; `computed` holds `score` (0 to 100), `badge`, `carbonFootprintKg`, `waterUsageLiters`, `materialCo2`, `productionCo2`, `transportCo2`, `packagingCo2`, `assessedAt` |
| `publishProblems` | string array | no | What is missing to publish it, in English; empty when nothing is |
| `artisan` | object | yes | Who sells it |
| `artisan.id` | string | no | Their profile id: opens their account page |
| `artisan.firstName`, `artisan.lastName` | string | yes | Their name; `null` once their account is closed |
| `artisan.city` | string | yes | City |
| `artisan.cooperativeName` | string | yes | Their cooperative |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |
| `deletedAt` | string (UTC time) | yes | When its artisan deleted it; `null` otherwise. A deleted product cannot be hidden or shown again |

```json
{
  "id": "6b2f939e56e767994389d73f",
  "name": "Tajine de Safi",
  "description": "Tajine en terre cuite, tourné à la main.",
  "category": "POTTERY_CERAMICS",
  "materials": [
    "argile"
  ],
  "manufacturingProcess": null,
  "status": "PUBLISHED",
  "publishedAt": "2026-12-20T09:30:00Z",
  "onMarketplace": false,
  "artisanEnabled": true,
  "hiddenAt": "2026-12-26T10:14:56.368015300Z",
  "hiddenReason": "Les photos montrent un autre produit.",
  "hiddenBy": "6b2f93a056e767994389d74b",
  "sale": {
    "enabled": true,
    "price": 35000,
    "currency": "MAD",
    "stock": 3,
    "weightGrams": 2500,
    "lengthCm": 30,
    "widthCm": 30,
    "heightCm": 25,
    "customs": null
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 20000,
    "currency": "MAD",
    "durationMinutes": 120,
    "maxParticipants": 4,
    "minNoticeHours": 24,
    "description": "Turn a bowl",
    "meetingAddress": {
      "id": null,
      "fullName": "Atelier Fatima",
      "phone": "+212600000001",
      "line1": "12 rue des potiers",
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
  "artisan": {
    "id": "6b2f939e56e767994389d73e",
    "firstName": "Fatima",
    "lastName": "Alaoui",
    "city": "Safi",
    "cooperativeName": null
  },
  "createdAt": "2026-12-26T10:14:54.744Z",
  "updatedAt": "2026-12-26T10:14:56.368015300Z",
  "deletedAt": null
}
```

## A product in the list

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `name` | string | no | Name |
| `category` | string | no | One of `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` or `UNPUBLISHED` (taken out by its artisan) |
| `publishedAt` | string (UTC time) | yes | When it was last published |
| `onMarketplace` | boolean | no | Whether visitors see it now: published, not deleted, not hidden, and `artisanEnabled` |
| `artisanEnabled` | boolean | no | Whether the artisan's account is enabled |
| `hiddenAt` | string (UTC time) | yes | Since when staff hide it; `null` when they do not. Changing the reason does not change it |
| `hiddenReason` | string | yes | Why: its artisan reads it |
| `hiddenBy` | string | yes | The account id of the staff member who hid it, or changed the reason last. The artisan never sees it |
| `sale`, `workshop` | object | yes | As in [a product](#a-product) |
| `coverUrl` | string | yes | The cover image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `artisan` | object | yes | As in [a product](#a-product) |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2f939e56e767994389d73f",
  "name": "Tajine de Safi",
  "category": "POTTERY_CERAMICS",
  "status": "PUBLISHED",
  "publishedAt": "2026-12-20T09:30:00Z",
  "onMarketplace": false,
  "artisanEnabled": true,
  "hiddenAt": "2026-12-26T10:14:56.368Z",
  "hiddenReason": "Les photos montrent un autre produit.",
  "hiddenBy": "6b2f93a056e767994389d74b",
  "sale": {
    "enabled": true,
    "price": 35000,
    "currency": "MAD",
    "stock": 3,
    "weightGrams": 2500,
    "lengthCm": 30,
    "widthCm": 30,
    "heightCm": 25,
    "customs": null
  },
  "workshop": {
    "enabled": true,
    "pricePerPerson": 20000,
    "currency": "MAD",
    "durationMinutes": 120,
    "maxParticipants": 4,
    "minNoticeHours": 24,
    "description": "Turn a bowl",
    "meetingAddress": {
      "id": null,
      "fullName": "Atelier Fatima",
      "phone": "+212600000001",
      "line1": "12 rue des potiers",
      "line2": null,
      "city": "Safi",
      "postalCode": "46000",
      "countryCode": "MA",
      "isDefault": null
    }
  },
  "coverUrl": null,
  "coverSizes": null,
  "artisan": {
    "id": "6b2f939e56e767994389d73e",
    "firstName": "Fatima",
    "lastName": "Alaoui",
    "city": "Safi",
    "cooperativeName": null
  },
  "createdAt": "2026-12-26T10:14:54.744Z",
  "updatedAt": "2026-12-26T10:14:56.368Z"
}
```

## An experience

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `description` | string | yes | Description |
| `category` | string | no | One of `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `city` | string | yes | City |
| `meetingPoint` | string | yes | Where the group meets |
| `durationMinutes` | integer | yes | Length of one session |
| `languages` | string array | no | Languages it is given in |
| `included` | string array | no | What the price includes |
| `notIncluded` | string array | no | What it does not include |
| `program` | string | yes | The steps, one per line |
| `maxParticipants` | integer | yes | Seats per session |
| `pricePerPerson` | integer | yes | Price per person in centimes |
| `currency` | string | no | Always `MAD` |
| `minNoticeHours` | integer | no | How long before a session it can still be booked, in hours |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` or `UNPUBLISHED` (taken out by its guide) |
| `publishedAt` | string (UTC time) | yes | When it was last published |
| `onMarketplace` | boolean | no | Whether visitors see it now: published, not deleted, not hidden, and `guideListed` |
| `guideListed` | boolean | no | Whether visitors see the guide: certified, available, account enabled |
| `hiddenAt` | string (UTC time) | yes | Since when staff hide it; `null` when they do not. Changing the reason does not change it |
| `hiddenReason` | string | yes | Why: its guide reads it |
| `hiddenBy` | string | yes | The account id of the staff member who hid it, or changed the reason last. The guide never sees it |
| `images[]` | array of objects | no | The images, in display order: `id`, `url` (use it as it is), `cover` (whether it is the cover), `sizes` ([photos.md](photos.md)). Empty once the experience is deleted |
| `coverUrl` | string | yes | The cover image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `publishProblems` | string array | no | What is missing to publish it, in English; empty when nothing is |
| `guide` | object | yes | Who offers it |
| `guide.id` | string | no | Their profile id: opens their account page |
| `guide.firstName`, `guide.lastName` | string | yes | Their name; `null` once their account is closed |
| `guide.city` | string | yes | City |
| `guide.ratingAverage`, `guide.ratingCount` | number, integer | no | Their rating |
| `bookingsCount` | integer | no | Sessions that took place |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |
| `deletedAt` | string (UTC time) | yes | When its guide deleted it; `null` otherwise. A deleted experience cannot be hidden or shown again |

```json
{
  "id": "6b2f939e56e767994389d743",
  "title": "Médina walk",
  "description": "Une promenade dans la médina.",
  "category": "CULTURAL",
  "city": "Marrakech",
  "meetingPoint": "Café de France",
  "durationMinutes": 180,
  "languages": [
    "fr",
    "en"
  ],
  "included": [],
  "notIncluded": [],
  "program": null,
  "maxParticipants": 8,
  "pricePerPerson": 30000,
  "currency": "MAD",
  "minNoticeHours": 24,
  "status": "PUBLISHED",
  "publishedAt": "2026-12-21T14:00:00Z",
  "onMarketplace": false,
  "guideListed": true,
  "hiddenAt": "2026-12-26T10:14:56.758337200Z",
  "hiddenReason": "Le lieu de rendez-vous n'existe pas.",
  "hiddenBy": "6b2f93a056e767994389d74b",
  "publishProblems": [],
  "images": [],
  "coverUrl": null,
  "coverSizes": null,
  "guide": {
    "id": "6b2f939e56e767994389d742",
    "firstName": "Youssef",
    "lastName": "Idrissi",
    "city": "Marrakech",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "bookingsCount": 0,
  "createdAt": "2026-12-26T10:14:54.914Z",
  "updatedAt": "2026-12-26T10:14:56.758337200Z",
  "deletedAt": null
}
```

## An experience in the list

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title` | string | no | Title |
| `category` | string | no | One of `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` |
| `city` | string | yes | City |
| `status` | string | no | `DRAFT` (never published), `PUBLISHED` or `UNPUBLISHED` (taken out by its guide) |
| `publishedAt` | string (UTC time) | yes | When it was last published |
| `onMarketplace` | boolean | no | Whether visitors see it now: published, not deleted, not hidden, and `guideListed` |
| `guideListed` | boolean | no | Whether visitors see the guide: certified, available, account enabled |
| `hiddenAt` | string (UTC time) | yes | Since when staff hide it; `null` when they do not. Changing the reason does not change it |
| `hiddenReason` | string | yes | Why: its guide reads it |
| `hiddenBy` | string | yes | The account id of the staff member who hid it, or changed the reason last. The guide never sees it |
| `pricePerPerson` | integer | yes | Price per person in centimes |
| `currency` | string | no | Always `MAD` |
| `coverUrl` | string | yes | The cover image |
| `coverSizes` | object | yes | The cover in three sizes, `card`, `page` and `full`; `null` without a cover, or for a photo sent before the sizes existed: [photos.md](photos.md) |
| `guide` | object | yes | As in [an experience](#an-experience) |
| `createdAt` | string (UTC time) | no | When it was created |
| `updatedAt` | string (UTC time) | no | When it last changed |

```json
{
  "id": "6b2f939e56e767994389d743",
  "title": "Médina walk",
  "category": "CULTURAL",
  "city": "Marrakech",
  "status": "PUBLISHED",
  "publishedAt": "2026-12-21T14:00:00Z",
  "onMarketplace": false,
  "guideListed": true,
  "hiddenAt": "2026-12-26T10:14:56.758Z",
  "hiddenReason": "Le lieu de rendez-vous n'existe pas.",
  "hiddenBy": "6b2f93a056e767994389d74b",
  "pricePerPerson": 30000,
  "currency": "MAD",
  "coverUrl": null,
  "coverSizes": null,
  "guide": {
    "id": "6b2f939e56e767994389d742",
    "firstName": "Youssef",
    "lastName": "Idrissi",
    "city": "Marrakech",
    "ratingAverage": 0,
    "ratingCount": 0
  },
  "createdAt": "2026-12-26T10:14:54.914Z",
  "updatedAt": "2026-12-26T10:14:56.758Z"
}
```

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/admin/products`](#get-apiadminproducts) | Every product that is not deleted, newest first. |
| [`GET /api/admin/products/{id}`](#get-apiadminproductsid) | One product, deleted or not. |
| [`POST /api/admin/products/{id}/hide`](#post-apiadminproductsidhide) | Hides it, or changes the reason. |
| [`POST /api/admin/products/{id}/unhide`](#post-apiadminproductsidunhide) | Shows it again. |
| [`GET /api/admin/experiences`](#get-apiadminexperiences) | Every experience that is not deleted, newest first. |
| [`GET /api/admin/experiences/{id}`](#get-apiadminexperiencesid) | One experience, deleted or not. |
| [`POST /api/admin/experiences/{id}/hide`](#post-apiadminexperiencesidhide) | Hides it, or changes the reason. |
| [`POST /api/admin/experiences/{id}/unhide`](#post-apiadminexperiencesidunhide) | Shows it again. |

### `GET /api/admin/products`

Every product that is not deleted, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | all | `DRAFT`, `PUBLISHED`, `UNPUBLISHED` | With this status. A hidden product keeps its status |
| `artisanId` | string | no | all | a valid id (24 hexadecimal characters) | Of one artisan (their profile id) |
| `category` | string (one of) | no | all | `TEXTILES`, `HOME_DECOR`, `JEWELRY`, `POTTERY_CERAMICS`, `LEATHERWORK`, `METALWORK`, `WOODWORK`, `BEAUTY_WELLNESS`, `FOOD_SPICES`, `MUSICAL_INSTRUMENTS`, `CARPETS_RUGS`, `BASKETRY`, `OTHER` | In this category |
| `hidden` | boolean | no | both | `true`, `false` | Hidden by staff, or not |
| `q` | string | no | none | — | A part of the name or of the description. Capitals do not matter, accents do |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/products?hidden=true HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [a product in the list](#a-product-in-the-list) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2f939e56e767994389d73f",
      "name": "Tajine de Safi",
      "status": "PUBLISHED",
      "onMarketplace": false,
      "hiddenAt": "2026-12-26T10:14:56.368Z",
      "hiddenReason": "Les photos montrent un autre produit.",
      "…": "the other fields, as above"
    }
  ],
  "meta": {
    "total": 1,
    "page": 1,
    "limit": 20,
    "pages": 1
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `artisanId` is not a valid id, or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged, newest first; no other order.

### `GET /api/admin/products/{id}`

One product, deleted or not.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Example request**

```http
GET /api/admin/products/6b2f939e56e767994389d73f HTTP/1.1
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
    "id": "6b2f939e56e767994389d73f",
    "name": "Tajine de Safi",
    "status": "PUBLISHED",
    "onMarketplace": false,
    "hiddenAt": "2026-12-26T10:14:56.368015300Z",
    "hiddenReason": "Les photos montrent un autre produit.",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product | "It no longer exists", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/products/{id}/hide`

Hides it. Again with another reason changes the reason; again with the same reason changes nothing.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It leaves the marketplace at once; the artisan gets a notification with the reason, at each new reason, unless their account is closed; an entry in the audit log |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: its artisan reads it as it is written |

**Example request**

```http
POST /api/admin/products/6b2f939e56e767994389d73f/hide HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Les photos montrent un autre produit." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |
| `message` | string | no | `"Product hidden"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2f939e56e767994389d73f",
    "name": "Tajine de Safi",
    "status": "PUBLISHED",
    "onMarketplace": false,
    "hiddenAt": "2026-12-26T10:14:56.368015300Z",
    "hiddenReason": "Les photos montrent un autre produit.",
    "hiddenBy": "6b2f93a056e767994389d74b",
    "…": "the other fields, as above"
  },
  "message": "Product hidden"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is missing or is not valid JSON | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `reason` is missing, blank or too long: `details.fields.reason` | Show it under the field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product | "It no longer exists", back to the list |
| 409 | `CONFLICT` | Its artisan deleted it, or it was changed at the same moment elsewhere (an edit, a sale) | Read it again: if `deletedAt` is set, say it was deleted; otherwise let the person try again |

Example, `400 VALIDATION_ERROR`:

```json
{
  "success": false,
  "requestId": "654bfc4f-652d-47fd-8959-474eb8cee45b",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "statusCode": 400,
    "details": {
      "fields": {
        "reason": "Say why: the artisan or guide reads it"
      }
    }
  }
}
```

Example, `409 CONFLICT` on a deleted product:

```json
{
  "success": false,
  "requestId": "c4cd0c55-60bf-47a5-ac34-8f3164b15150",
  "error": {
    "code": "CONFLICT",
    "message": "Its artisan deleted this product",
    "statusCode": 409
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/admin/products/{id}/unhide`

Shows it again. On one that is not hidden, changes nothing.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It returns to the marketplace if it is published and its artisan's account is enabled (`onMarketplace` says it); the artisan gets a notification, unless their account is closed; an entry in the audit log |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The product |

**Body:** none.

**Example request**

```http
POST /api/admin/products/6b2f939e56e767994389d73f/unhide HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [a product](#a-product) |
| `message` | string | no | `"Product shown again"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2f939e56e767994389d73f",
    "name": "Tajine de Safi",
    "status": "PUBLISHED",
    "onMarketplace": true,
    "hiddenAt": null,
    "hiddenReason": null,
    "hiddenBy": null,
    "…": "the other fields, as above"
  },
  "message": "Product shown again"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such product | "It no longer exists", back to the list |
| 409 | `CONFLICT` | Its artisan deleted it, or it was changed at the same moment elsewhere (an edit, a sale) | Read it again: if `deletedAt` is set, say it was deleted; otherwise let the person try again |

**Paging and sorting:** not a list.

### `GET /api/admin/experiences`

Every experience that is not deleted, newest first.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `status` | string (one of) | no | all | `DRAFT`, `PUBLISHED`, `UNPUBLISHED` | With this status. A hidden experience keeps its status |
| `guideId` | string | no | all | a valid id (24 hexadecimal characters) | Of one guide (their profile id) |
| `category` | string (one of) | no | all | `CULTURAL`, `ADVENTURE`, `CULINARY`, `NATURE`, `WELLNESS`, `HISTORICAL`, `OTHER` | In this category |
| `hidden` | boolean | no | both | `true`, `false` | Hidden by staff, or not |
| `q` | string | no | none | — | A part of the title or of the description. Capitals do not matter, accents do |
| `page` | integer | no | 1 | ≥ 1 | Page number |
| `limit` | integer | no | 20 | 1 to 100 | Entries per page |

**Example request**

```http
GET /api/admin/experiences?hidden=true HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[]` | object | no | One entry of the list: [an experience in the list](#an-experience-in-the-list) |
| `meta` | object | no | Paging: `total`, `page`, `limit`, `pages` ([basics.md](basics.md)) |

```json
{
  "success": true,
  "data": [
    {
      "id": "6b2f939e56e767994389d743",
      "title": "Médina walk",
      "status": "PUBLISHED",
      "onMarketplace": false,
      "hiddenAt": "2026-12-26T10:14:56.758Z",
      "hiddenReason": "Le lieu de rendez-vous n'existe pas.",
      "…": "the other fields, as above"
    }
  ],
  "meta": {
    "total": 1,
    "page": 1,
    "limit": 20,
    "pages": 1
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | A query parameter has the wrong type or an unknown value | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `guideId` is not a valid id, or the paging is wrong: `details.fields` names it | A bug in the app: show a generic error |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |

**Paging and sorting:** paged, newest first; no other order.

### `GET /api/admin/experiences/{id}`

One experience, deleted or not.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_VIEW` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Example request**

```http
GET /api/admin/experiences/6b2f939e56e767994389d743 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |

```json
{
  "success": true,
  "data": {
    "id": "6b2f939e56e767994389d743",
    "title": "Médina walk",
    "status": "PUBLISHED",
    "onMarketplace": false,
    "hiddenAt": "2026-12-26T10:14:56.758337200Z",
    "hiddenReason": "Le lieu de rendez-vous n'existe pas.",
    "…": "the other fields, as above"
  }
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience | "It no longer exists", back to the list |

**Paging and sorting:** not a list.

### `POST /api/admin/experiences/{id}/hide`

Hides it. Again with another reason changes the reason; again with the same reason changes nothing.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It leaves the marketplace at once; the guide gets a notification with the reason, at each new reason, unless their account is closed; an entry in the audit log |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `reason` | string | yes | not blank, ≤ 500 characters | — | Why: its guide reads it as it is written |

**Example request**

```http
POST /api/admin/experiences/6b2f939e56e767994389d743/hide HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "reason": "Le lieu de rendez-vous n'existe pas." }
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |
| `message` | string | no | `"Experience hidden"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2f939e56e767994389d743",
    "title": "Médina walk",
    "status": "PUBLISHED",
    "onMarketplace": false,
    "hiddenAt": "2026-12-26T10:14:56.758337200Z",
    "hiddenReason": "Le lieu de rendez-vous n'existe pas.",
    "hiddenBy": "6b2f93a056e767994389d74b",
    "…": "the other fields, as above"
  },
  "message": "Experience hidden"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `REQUEST_MALFORMED` | The body is missing or is not valid JSON | A generic error: it is a bug in the app |
| 400 | `VALIDATION_ERROR` | `reason` is missing, blank or too long: `details.fields.reason` | Show it under the field |
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience | "It no longer exists", back to the list |
| 409 | `CONFLICT` | Its guide deleted it, or it was changed at the same moment elsewhere (an edit, a completed booking, the guide shown or not to visitors) | Read it again: if `deletedAt` is set, say it was deleted; otherwise let the person try again |

**Paging and sorting:** not a list.

### `POST /api/admin/experiences/{id}/unhide`

Shows it again. On one that is not hidden, changes nothing.

| | |
|---|---|
| Who may call it | Staff with the permission `CATALOG_MODERATE` |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | None |
| Side effects | It returns to the marketplace if it is published and its guide is shown to visitors (`onMarketplace` says it); the guide gets a notification, unless their account is closed; an entry in the audit log |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `id` | string (24 hex characters) | The experience |

**Body:** none.

**Example request**

```http
POST /api/admin/experiences/6b2f939e56e767994389d743/unhide HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | no | The result: [an experience](#an-experience) |
| `message` | string | no | `"Experience shown again"`: a note for developers, not for the screen |

```json
{
  "success": true,
  "data": {
    "id": "6b2f939e56e767994389d743",
    "title": "Médina walk",
    "status": "PUBLISHED",
    "onMarketplace": true,
    "hiddenAt": null,
    "hiddenReason": null,
    "hiddenBy": null,
    "…": "the other fields, as above"
  },
  "message": "Experience shown again"
}
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 403 | `AUTH_FORBIDDEN` | The permission is missing (`details.permission` names it), or the person is not staff | "You cannot do this"; read the permissions again ([basics.md](basics.md)) |
| 404 | `NOT_FOUND` | No such experience | "It no longer exists", back to the list |
| 409 | `CONFLICT` | Its guide deleted it, or it was changed at the same moment elsewhere (an edit, a completed booking, the guide shown or not to visitors) | Read it again: if `deletedAt` is set, say it was deleted; otherwise let the person try again |

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the product list and the experience list with their filters (status, category, hidden, words); the page of one product and of one experience, with every field and the photos; the "hide" dialog with its reason; a link "its products" or "its experiences" on the page of an artisan or a guide, and back.
- **States:** loading, empty, error (with a retry), success; nothing matches the filters; hidden (since when, why); deleted (no button); published but not on the marketplace because the account is not shown.
- **Permissions:** the pages and their menu entries need `CATALOG_VIEW`; the "hide" and "show again" buttons need `CATALOG_MODERATE` ([staff-and-permissions.md](staff-and-permissions.md)).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the screens, including one
  text per category and status. Suggested names: `LISTING.ERROR.<CODE>` and `LISTING.<KEY>`.
- **Rules to respect:** write the reason for its artisan or guide: they read it as it is written, so say what to correct; ask before hiding, sales stop at once.

## What changed for existing screens

Since P2.2 (2026-12-29), a product's `sale` has `customs`: show it on the product's page. A published product may now have
`publishProblems`: its artisan started to ship abroad and has not given its customs data yet. It is sold in Morocco only.

Since P2.8 (2026-12-28), a product and an experience have no `ratingAverage` and `ratingCount` any more: they were always `0`.
An experience's `guide` keeps the guide's rating.
