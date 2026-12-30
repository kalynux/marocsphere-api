# ADR-001 — The MongoDB data model

**Date:** 2026-12-22
**Status:** **Accepted** 2026-12-22 (plan D-41). Q-16 → D-36, Q-17 → D-37, Q-18 → D-38, Q-19 → D-39 (answers at the end of this file).
**Scope:** marocsphere-api, every collection except the commerce ones (those are ADR-002).
**Answers:** task **2.1** of [RESTRUCTURE-PLAN.md](restructure/RESTRUCTURE-PLAN.md)

---

## Context

The legacy API stored everything in PostgreSQL: 33 tables, numeric ids, French names, Flyway.
The new API stores it in MongoDB 8.0 (replica set `rs0`, D-2). Two facts make this a redesign
rather than a translation:

- **No data is imported** (D-11, D-15). The legacy tables only show which fields the screens
  need. They impose no shape, so every quirk can be fixed now at no cost.
- **Old numeric ids do not need to survive** (D-12), so ids are ObjectIds only.

The references are wi-mall's jovi-mall (`users` plus one profile collection per role, a
collection-name registry, indexes managed by migrations) and the legacy schema
(`V1__initial_schema.sql` … `V7`) for which fields exist and which ones the frontend actually reads.

The commerce collections (`reservations`, `availability_rules`, `carts`, `orders`, `payments`,
`shipments`, `payouts`) are only **listed** here (§ 13). Their fields and status machines come from
ADR-002 (task 2.4), because they have no legacy equivalent worth copying (D-35).

---

## D-1 · Conventions that apply to every collection

| Rule | Detail | Why |
|---|---|---|
| **Ids** | `_id` is an ObjectId. The API exposes it as a 24-character hex string, `id`. Java fields are `String`. | D-12. No sequences, no `legacyId`. |
| **References** | A plain id field named after its target: `artisanId`, `userId`. **Stored as ObjectId** (a Java `String` with `@Field(targetType = FieldType.OBJECT_ID)`), the same type as the `_id` it points at. Never `DBRef`, and never `@DBRef` lazy loading. *(Clarified 2026-12-22 while writing the seed.)* | Explicit queries. Nothing loads by surprise. Same type on both sides, so `$lookup` and `$in` work without conversion, like jovi-mall's ObjectId refs. |
| **Field names** | **camelCase**, English, same as the Java field and the API JSON (`createdAt`, `pricePerPerson`). | ⚠ jovi-mall uses snake_case. The skeleton already stores camelCase (`expiresAt`, `appliedAt`), and so does the API envelope (`requestId`, `statusCode`). One name per field, end to end, with no mapping layer to keep in sync. |
| **Collection names** | snake_case plural (`platform_reviews`), every one a constant in `core.database.Collections`. | Like jovi-mall's `COLLECTIONS` registry. |
| **Timestamps** | `createdAt`, `updatedAt` (`Instant`, UTC), set by Spring Data auditing (`@CreatedDate`, `@LastModifiedDate`). | Like jovi-mall's `timestamps`. |
| **Enums** | Stored as UPPER_SNAKE strings (`PUBLISHED`), never as ordinals. | Adding a value never shifts the others. |
| **Money** | An **integer number of minor units** (`long`, e.g. `15000` = 150.00) plus a `currency` (ISO 4217, e.g. `MAD`) on the same document. Never `double`. | Stripe works in minor units. Floats round (legacy `prix double precision`, and experience prices were even stored as **strings**). Which currency to use is Q-19. The shape works for any answer. |
| **Durations** | An integer number of minutes (`durationMinutes`). | Legacy `duree` was free text ("2h30"), which nothing can sort or validate. |
| **Lists** | Real arrays (`languages: ["fr","en"]`), never comma-joined strings. | Legacy `langues`, `specialites`, `inclus` were strings. |
| **Images** | Stored as the R2 object **key** (`products/<id>/<uuid>.webp`), never as a full URL. The API builds the URL from the configured public base (added in 3.3). | Changing the CDN domain is then a config change, not a data migration. |
| **Indexes** | Created by **migrations**, one migration per module (`M0002…`), never by `@Indexed` auto-creation (CLAUDE.md). Each collection below lists its own. | Like jovi-mall with `autoIndex` off. An index build at boot can fail silently. |
| **Validation** | In the application (DTO `@Valid` + service rules). No MongoDB `$jsonSchema` validators. | One place for rules. jovi-mall does the same with Mongoose. |

## D-2 · Accounts: `users` plus one profile collection per role

One `users` document per account holds the login and the common identity. **Each role that has
its own data gets a profile collection** that points at it with a unique `userId`, the shape of
jovi-mall's `users` + `vendors`:

| Role | Profile collection | Created when |
|---|---|---|
| CLIENT | `clients` | sign-up, or by an admin |
| ARTISAN | `artisans` | sign-up, or by an admin |
| GUIDE | `guides` | sign-up, or by an admin |
| DMC | `dmcs` | by an admin (D-18) |
| SUPPORT | `support_agents` | by an admin |
| ADMIN, ADMIN_DATA | none: `users` is enough | by an admin, or the main-admin command (D-33) |

**One role per account**, as in the legacy system. The JWT already carries a single `role` claim.
Someone who is both an artisan and a guide would need two accounts. *This is Q-16.*

Public URLs use the **profile id** (`/api/public/artisans/{artisanId}`), never the user id.
Private ones resolve the profile from the token (`/api/artisan/me`).

## D-3 · Embed or reference

**Embed** when the data is bounded, belongs to one parent, and is read with it. **Use a separate
collection** when the data grows without limit or is queried on its own.

| Embedded | In | Bound |
|---|---|---|
| images | `products`, `experiences` | at most **10** each, enforced by the service |
| sustainability assessment | `products` | one per product (legacy had a UNIQUE `produit_id`) |
| sustainability summary | — | *(3.3, D-52)* not stored: computed from the products when read |
| rating aggregates (`ratingAverage`, `ratingCount`) | `artisans`, `guides` | updated in the same write as the review *(products and experiences keep none, D-56)* |
| days and stops | `itineraries` | a trip, not a log |
| order lines | `orders` (ADR-002) | one checkout |

| Separate collection | Why |
|---|---|
| `messages` | A conversation can grow to thousands of messages, and the 16 MB document limit is real. |
| `reviews`, `favorites`, `notifications` | Grow per user. Listed and paginated on their own. |

## D-4 · Deleting things

- **Products and experiences are soft-deleted** (`deletedAt`): favourites, reviews, orders and
  bookings point at them, and "this product was removed" must stay explainable. Every public and
  partner query filters `deletedAt: null`. Images in R2 are removed when the item is deleted.
- **Accounts are never hard-deleted once they carry money or history** (orders, bookings,
  payouts, reviews). The admin `DELETE` endpoints in the inventory **close** the account:
  `status: CLOSED`, personal data anonymised, records kept. This is jovi-mall's ADR-A02
  (anonymise-and-retain). *Your call on this is Q-18.*
- Everything else (favourites, notifications, conversation-less data) is deleted outright.

## D-5 · Search and filtering

- Public lists (`/api/public/products`, `/experiences`, `/guides`, `/artisans`) are **paginated**
  (`page` from 1, `limit` 1–100, default 20) and return `PageMeta`. *(3.2: the parameter is `limit`, matching `PageMeta`; first written `size`.)* The legacy marketplace showed only 20 products.
- Free-text search uses one **text index** per searchable collection (name + description). It is
  enough for a marketplace this size. A search engine (Atlas Search, Meilisearch) is a later
  decision, not a schema change.
- Landmarks are stored as **GeoJSON points** with a `2dsphere` index, so "near me" and map
  bounds are plain queries.

---

## The collections

`type` gives the Java type of each field. `?` means optional (absent or `null`).
**Bold** fields are required. Every collection also has `_id`, `createdAt` and `updatedAt`.

### 1 · `users` (module: users, 3.1)

| Field | Type | Notes |
|---|---|---|
| **email** | String | stored lowercase and trimmed, unique |
| **passwordHash** | String | BCrypt. Never serialised. |
| **role** | Role | `CLIENT · ARTISAN · GUIDE · DMC · SUPPORT · ADMIN · ADMIN_DATA`; **3.10**: `+ SUPER_ADMIN · DEVELOPER` |
| **status** | UserStatus | `ENABLED · SUSPENDED · CLOSED` (CLOSED is new, D-4) |
| firstName?, lastName?, phone? | String | |
| nationality?, preferredLanguage? | String | `preferredLanguage` is a BCP-47 tag (`fr`, `en`, `ar`) |
| avatarKey? | String | R2 key. Legacy kept avatars on artisans only. Every role can have one. |
| passwordChangedAt? | Instant | a token issued before it is refused (revoke-all, like jovi-mall) |
| suspendedAt?, suspendedReason? | | set together with `status: SUSPENDED` |
| closedAt? | Instant | set together with `status: CLOSED` |
| lastLoginAt? | Instant | |

Indexes: `{email: 1}` unique · `{role: 1, status: 1, createdAt: -1}` (admin lists).

*As built (3.10, D-64, D-65):* `role` gained the staff levels `DEVELOPER` (0) and `SUPER_ADMIN`
(1) above `ADMIN`; `admin create-main` creates a SUPER_ADMIN. Staff accounts carry their
permission matrix as differences from their level's defaults: `permissionGrants?` and
`permissionRevocations?` (`List<String>` of `Permission` codes; absent = the defaults). A new
collection **`audit_log`** records every successful staff change: `at`, `actorUserId`
(→ `users`), `actorRole`, `method`, `route` (the pattern, e.g. `/api/admin/staff/{id}`),
`targetId?`, `pathVariables`, `permissions` (those checked), `status`, `requestId`,
`details?`. Indexes (migration `0011-staff-audit`): `{at: -1, _id: -1}`,
`{actorUserId: 1, at: -1, _id: -1}`, `{targetId: 1, at: -1, _id: -1}`. Never deleted.

*As built (P1.4, D-84):* `emailVerifiedAt?`, when the person proved that the address is theirs; removed by a new
address. Set at creation for staff; a DMC gets no link. The links are in `email_verifications` (table at the end).

*As built (P1.5, D-86):* `email` changes only through the link sent to the new address, which also sets `emailVerifiedAt`;
the change that waits is in `email_changes` (table at the end).

*As built (P1.1, D-79):* `emailUndeliverableAt?` and `emailUndeliverableReason?`
(`ADDRESS_REFUSED`), set together when the mail server says the address does not exist, removed
by staff or by a new address. A new collection **`mail_outbox`** holds the mails to send, one per
event and recipient: `eventKey`, `recipient`, `recipientUserId?` (→ `users`), `template`,
`language`, `subject?`, `html?`, `text?` (all three erased once the mail is finished), `status`
(`PENDING · SENT · FAILED · EXPIRED · SUPPRESSED · HELD`), `attempts`, `nextAttemptAt`,
`expiresAt?`, `lastError?`, `createdAt`, `finishedAt?`. Indexes (migration `0015-mail-outbox`):
`{eventKey: 1, recipient: 1}` unique, `{status: 1, nextAttemptAt: 1}`, `{recipientUserId: 1}`,
`{finishedAt: 1}` TTL 90 days. A closed account's mails are deleted.

*As built (P1.2, D-78):* `emailTopicsOff?` on `users`: the mails the person switched off (`REVIEWS`,
`MESSAGES`), absent when none is; removed when the account closes. A mail that must wait (a message still to
be read, a payment provider still to agree) is `PENDING` with a later `nextAttemptAt`, and is deleted when
its event no longer holds.

### 2 · `clients` (3.2)

| Field | Type | Notes |
|---|---|---|
| **userId** | String | unique |
| platformReviewLaterAt? | Instant | when the client last put off reviewing MarocSphere (P2.7, D-89) |

The client's identity lives on `users`. It stays a collection because
orders, carts and addresses (ADR-002) hang off it.
Indexes: `{userId: 1}` unique.

### 3 · `artisans` (3.2)

| Field | Type | Notes |
|---|---|---|
| **userId** | String | unique |
| craftCategory? | String | legacy `categorie_artisanat`; a code of `Craft` since **P4.3** (D-92) |
| bio?, city? | String | **new**: the public profile needs them, and legacy had none |
| cityKey? | String | **P2.8** (D-88): `NameKey.of(city)`, so the public filter ignores case and accents |
| cooperativeId? | String | → `cooperatives` |
| independent | boolean | legacy `independant` |
| exportEligible | boolean | legacy `eligible_export` |
| dmcId? | String | → `dmcs` (D-18, minimal) |
| pickupAddress? | Address | where the carrier collects (ADR-002); must be in Morocco |
| accountEnabled | boolean | **3.2**: copy of "the account is `ENABLED`", kept in step on suspend, reactivate and close, so the marketplace filters on this collection alone |
| bannerKey? | String | R2 key |
| ~~sustainabilitySummary?~~ | object | **3.3 (D-52): not stored**, computed from the products when read. Was: recomputed. Legacy `artisan_sustainability_profile`: `productsAssessed`, `averageScore`, `overallBadge`, `totalCarbonSavedKg`, `totalWaterSavedLiters`, `ecoFriendlyProducts`, `localMaterialPercent`, `recycledMaterialPercent`, `renewableEnergyPercent`, `computedAt` |
| ratingAverage, ratingCount | double, int | D-3. **3.6**: recomputed from the visible `reviews` (one decimal) |
| version | long | **3.6**: optimistic locking, so a profile edit cannot write back an old rating (migration `0007` backfills `0`) |

Indexes: `{userId: 1}` unique · `{cooperativeId: 1}` · `{accountEnabled: 1, cityKey: 1}` (P2.8, migration `0022`; on `city` before). *(The planned `sustainabilitySummary.overallBadge` index is not needed: the summary is not stored, D-52.)*

### 4 · `guides` (3.2)

| Field | Type | Notes |
|---|---|---|
| **userId** | String | unique |
| bio?, city? | String | |
| cityKey? | String | **P2.8** (D-88): as on `artisans` |
| languages | String[] | legacy `langues`, was a string |
| specialties | String[] | legacy `specialites`, was a string |
| yearsOfExperience? | int | |
| licenseNumber? | String | |
| certificationStatus? | String | legacy `statut_certification` |
| certificationScore? | double | legacy `score_certification` |
| available | boolean | legacy `disponible`; only while CERTIFIED (3.2) |
| dmcId? | String | → `dmcs` |
| privateTour | object | `{enabled, pricePerHour, currency, minHours, maxHours, minNoticeHours}` (ADR-002 D-1) |
| accountEnabled | boolean | **3.2**: as on `artisans` |
| ratingAverage, ratingCount | double, int | **3.6**: as on `artisans` |
| version | long | **3.6**: as on `artisans` |

Indexes: `{userId: 1}` unique · `{accountEnabled: 1, available: 1, certificationStatus: 1, cityKey: 1}` (`cityKey` since P2.8, migration `0022`) (3.2: the listed guides) · text `{bio, specialties}` when free-text search comes.

### 5 · `cooperatives` (3.2)

| Field | Type | Notes |
|---|---|---|
| **name** | String | |
| **nameKey** | String | lowercase, accents and spaces removed: what search and uniqueness use |
| city? | String | **new** |

Indexes: `{nameKey: 1}` unique. Created by admins **and** by artisans at sign-up, deduplicated on `nameKey` (D-37). `createdByUserId?` records which artisan created it, so admins can review new ones.

### 6 · `dmcs` (3.2, admin CRUD only, D-18)

| Field | Type | Notes |
|---|---|---|
| **userId** | String | unique |
| **companyName** | String | legacy `nom_entreprise` |
| coverageArea? | String | legacy `zone_couverture` |

Indexes: `{userId: 1}` unique.

### 7 · `support_agents` (3.7)

| Field | Type | Notes |
|---|---|---|
| **userId** | String | unique |
| specialty?, coverageArea? | String | legacy `supports` |

Indexes: `{userId: 1}` unique.

*As built (3.7, D-59):* `createdAt`, `updatedAt` added. The account is managed like the other
roles (`/api/admin/support-agents`, suspend / reactivate, close and anonymise); no other index.

### 8 · `products` (3.3)

| Field | Type | Notes |
|---|---|---|
| **artisanId** | String | |
| artisanEnabled | boolean | **3.3**: copy of the artisan's "account is `ENABLED`", kept in step by the `AccountEnabledChanged` event, so the marketplace filters on this collection alone |
| **name** | String | |
| description? | String | legacy was `varchar(255)`, now unlimited |
| **category** | ProductCategory | **3.3**: required, a fixed list of 13 (the legacy frontend's) |
| materials | String[] | legacy `materiels`, was a string |
| manufacturingProcess? | String | |
| **status** | PublicationStatus | `DRAFT · PUBLISHED · UNPUBLISHED` (D-24). New products start `DRAFT`. |
| publishedAt? | Instant | |
| images | GalleryImage[] | `{id, key, cover, photo?}`, ≤ 10, exactly one `cover` once there is one image. *(3.3: no `order` field, the array's order is the display order.)* **P5.2** (D-102): `photo` = `{original, card, page, full}`; `original` is the key of the file as it was sent, never answered; each size is `{key, width, height}`; `key` is the one of `full`. Absent for an image stored before |
| sustainability? | object | § 8a |
| *sale / workshop options* | | **ADR-002** (D-17): price, stock, workshop price per person, duration, capacity. `price` + `currency` + `stock` live here. *(3.3: as ADR-002 D-1; completeness rules in D-52. P2.2: `sale.customs`, D-97.)* |
| ~~ratingAverage, ratingCount~~ | | **P2.8** (D-88): removed, products keep no rating (D-56) |
| deletedAt? | Instant | D-4 |
| version | long | **3.3**: optimistic locking (`@Version`); two simultaneous writes → `409 CONFLICT` |
| hiddenAt?, hiddenReason?, hiddenBy? | | **P1.9** (D-80): staff took it off the marketplace, whatever its `status`; all three absent otherwise |

Indexes (migration `0004`): `{artisanId: 1, deletedAt: 1, createdAt: -1}` (the artisan's own list) ·
`{status: 1, artisanEnabled: 1, deletedAt: 1, publishedAt: -1}` (the marketplace, newest) ·
`{status: 1, artisanEnabled: 1, deletedAt: 1, category: 1, publishedAt: -1}` (by category) ·
text `{name: 3, description: 1}` with `default_language: "none"` (names mix French, Arabic and English).
Migration `0016` (P1.9), for the staff lists: `{deletedAt: 1, createdAt: -1, _id: -1}` · `{hiddenAt: 1}`.

**8a · `sustainability`** keeps every field the artisan form sends today (all 28 are read by the
frontend), grouped instead of flat:

| Group | Fields |
|---|---|
| materials | `mainMaterial`, `rawMaterialSource`, `materialSource`, `usesNaturalDyes`, `usesRecycledMaterials`, `usesOrganicMaterials`, `recycledMaterialPercent`, `localSourcingPercent`, `productWeightKg` |
| production | `productionType`, `productionHours`, `energySource`, `usesRenewableEnergy`, `waterRecycling`, `waterUsageLiters`, `wasteRecycledPercent`, `recyclesWaste` |
| logistics | `packagingType` (`ECO_FRIENDLY · RECYCLED · STANDARD · PLASTIC_HEAVY`, V5), `transportDistanceKm`, `usesLocalSuppliers`, `usesRecycledMaterialsPractice` |
| computed (by the API, never sent by the form) | `score`, `badge`, `carbonFootprintKg`, `materialCo2`, `productionCo2`, `transportCo2`, `packagingCo2`, `assessedAt` |

The legacy table has overlapping pairs (`rawMaterialSource` / `materialSource`,
`usesRecycledMaterials` / `…Practice`). They are **kept as they are** until the scoring code is
ported in 3.3. Merging them changes the score, so it is a decision for that task, not for this ADR.
*(3.3, D-52: kept as they are; the legacy formulas are ported unchanged, except transport
`INTERNATIONAL`, which legacy never reached.)* `computed` also holds `waterUsageLiters` (the
artisan's figure, or the estimate).

### 9 · `experiences` (3.4)

| Field | Type | Notes |
|---|---|---|
| **guideId** | String | |
| guideListed | boolean | **3.4**: copy of the guide's "certified, available, account enabled", kept in step by the `GuideListingChanged` event, so the marketplace filters on this collection alone |
| **title** | String | |
| description? | String | |
| **category** | ExperienceCategory | **3.4**: required; the legacy form's six (`CULTURAL · ADVENTURE · CULINARY · NATURE · WELLNESS · HISTORICAL`) + `OTHER` |
| city?, meetingPoint? | String | legacy `localisation`, `lieu_rendez_vous`. Both needed to publish (3.4, D-53); the meeting point is shown publicly, as in the legacy marketplace |
| cityKey? | String | **3.4**: `NameKey.of(city)`, so the city filter ignores case and accents and uses an index |
| durationMinutes? | int | was free text; 15–720 (a session fits in a day's window, ADR-002 D-2) |
| languages | String[] | |
| included, notIncluded | String[] | legacy `inclus`, `non_inclus`, were strings |
| program? | String | legacy `programme` |
| maxParticipants? | int | |
| *price, slots, booking rules* | | **ADR-002** (D-34): same booking flow as workshops. *(3.4: `pricePerPerson?` long, `currency` MAD, `minNoticeHours` default 24; slots in 3.5.)* |
| **status** | PublicationStatus | `DRAFT · PUBLISHED` (the legacy toggle). `UNPUBLISHED` is allowed too, for symmetry with products. |
| images | GalleryImage[] | `{id, key, cover, photo?}` as on products (P5.2), ≤ 10. *(3.4: shared with products, `core/images`; no `order` field, the array's order is the display order.)* |
| ~~ratingAverage, ratingCount~~ | | **P2.8** (D-88): removed, experiences keep no rating (D-56) |
| bookingsCount | int | legacy `nombre_reservations`, maintained by bookings *(3.5: completed bookings)* |
| deletedAt? | Instant | |
| version | long | **3.4**: optimistic locking, as on products |
| hiddenAt?, hiddenReason?, hiddenBy? | | **P1.9** (D-80): as on products |

Indexes (migration `0005`): `{guideId: 1, deletedAt: 1, createdAt: -1}` ·
`{status: 1, guideListed: 1, deletedAt: 1, publishedAt: -1}`, and the same with `cityKey` or `category` before
`publishedAt` · text `{title: 3, description: 1}` with `default_language: "none"`. *(3.4: one index per
filter, like products, instead of the planned `{status, deletedAt, city, category}`.)* Migration `0016` (P1.9): the
same two staff indexes as products.

### 10 · `reviews`, `platform_reviews`, `favorites`, `notifications` (3.6)

**`reviews`**: a client's review of an artisan or a guide (legacy `avis`).

| Field | Type | Notes |
|---|---|---|
| **clientId** | String | |
| **targetType** | String | `ARTISAN · GUIDE` (ADR-002 may add `PRODUCT`, `EXPERIENCE` tied to a completed order or booking) |
| **targetId** | String | |
| **rating** | int | 1–5. The legacy table did not check the range. |
| comment? | String | |
| clientUserId, targetUserId | String | **3.6**: the two accounts, for names and the provider's notification |
| hiddenAt?, hiddenReason?, hiddenBy? | | **3.6**: an admin hid it (it stops counting) |
| version | long | **3.6** |

Indexes: `{targetType: 1, targetId: 1, createdAt: -1}` · `{clientId: 1, targetType: 1, targetId: 1}` **unique**,
which means **one review per client per target**: a new review replaces the old one. New rule.
*As built (3.6, D-56, D-57):* only a client with a `COMPLETED` booking of that artisan or guide can
write one; experiences and products have no rating (D-56), so `targetType` stays `ARTISAN · GUIDE`
until delivered orders qualify (3.12–3.13). Extra index `{hiddenAt: 1, createdAt: -1}` for the admin
list. Migration `0007`.

**`platform_reviews`**: the rating popup, any role (R-3).

| Field | Type | Notes |
|---|---|---|
| **userId** | String | was `client_id`. Any role now. |
| **rating** | int | 1–5 |
| comment? | String | |
| **status** | ReviewStatus | `PENDING · APPROVED · REJECTED` |
| role | String | **3.6**: the author's role when written (shown on the site). Only CLIENT, ARTISAN, GUIDE may write |
| moderatedAt?, moderatedBy?, rejectionReason? | | **3.6** |
| version | long | **3.6** |

Indexes: `{userId: 1}` unique · `{status: 1, createdAt: -1}`.

**`favorites`**

| Field | Type | Notes |
|---|---|---|
| **clientId** | String | |
| **itemType** | String | `PRODUCT · EXPERIENCE · GUIDE · ARTISAN` (ARTISAN is new) |
| **itemId** | String | |

Indexes: `{clientId: 1, itemType: 1, itemId: 1}` unique · `{clientId: 1, createdAt: -1}`.
*As built (3.6):* only items on the marketplace can be added; a favorite stays when its item leaves
and is shown unavailable; at most 500 per client; deleted when the client's account closes.

**`notifications`**

| Field | Type | Notes |
|---|---|---|
| **userId** | String | |
| **kind** | NotificationKind | **3.6 (D-56)**: a stable code (`PROVIDER_BOOKING_TO_ANSWER`, `CLIENT_BOOKING_CONFIRMED`, …) that the frontends translate |
| **category** | NotificationCategory | was `type`: `RESERVATION · REVIEW · ORDER · PAYMENT · MESSAGE · FAVORITE · SYSTEM` (`REVIEW` new) |
| data | object | **3.6**: what the text needs (reference, title, times as ISO strings…) |
| **title**, **message** | String | **3.6**: a French fallback only |
| ~~link?~~ | String | **3.6: not stored**: each frontend builds its own route from `refType` / `refId` |
| refType?, refId? | String | the record it is about. Replaces legacy `reservation_id`. |
| readAt? | Instant | replaces boolean `lu`: read *and* when |

Indexes: `{userId: 1, createdAt: -1}` · `{userId: 1, readAt: 1}` (unread count).
Kept forever for now. A TTL can be added later by a migration without a schema change.
Deleted when the account closes (3.6), like favorites and platform reviews; `reviews` stay (D-38).

### 11 · `conversations` + `messages` (3.7, 3.9)

All four legacy chat systems in two collections. Each conversation has a `type`:

| `type` | Between | Legacy |
|---|---|---|
| `CLIENT_GUIDE` | a client and a guide | `guide_conversations` |
| `SUPPORT` | a user (client, artisan, guide) and a support agent | `support_conversations` |
| `ASSISTANT` | a client and the AI assistant | `ai_conversations` |

**`conversations`**

| Field | Type | Notes |
|---|---|---|
| **type** | ConversationType | |
| clientId? | String | `CLIENT_GUIDE`, `ASSISTANT` |
| guideId? | String | `CLIENT_GUIDE` |
| userId?, userRole? | String | `SUPPORT`: who asked |
| supportAgentId? | String | `SUPPORT` |
| title? | String | `ASSISTANT`: renameable (#15) |
| lastMessageAt?, lastMessagePreview? | | for the conversation lists |
| unread | Map<String,int> | per side, e.g. `{"CLIENT": 0, "GUIDE": 2}`. Legacy had one counter for both sides. |
| closedAt? | Instant | `SUPPORT` |

Indexes: `{type: 1, clientId: 1, guideId: 1}` **unique, partial on `type: CLIENT_GUIDE`**
(get-or-create, #44 / #85) · `{clientId: 1, type: 1, lastMessageAt: -1}` ·
`{guideId: 1, lastMessageAt: -1}` · `{supportAgentId: 1, closedAt: 1, lastMessageAt: -1}` ·
`{userId: 1, type: 1}`.

**`messages`**

| Field | Type | Notes |
|---|---|---|
| **conversationId** | String | |
| **senderRole** | String | `CLIENT · GUIDE · ARTISAN · SUPPORT · AI` |
| senderUserId? | String | `null` for `AI` |
| senderName? | String | snapshot at send time (legacy `sender_name`) |
| **body** | String | legacy `contenu` |

Indexes: `{conversationId: 1, createdAt: 1}`.

*As built (3.7, D-58, D-59):* the client ↔ provider type is **`DIRECT`**, not `CLIENT_GUIDE`:
artisans talk with clients too. Fields as built:

- `DIRECT`: `clientId`, `clientUserId`, `providerType` (`ARTISAN` / `GUIDE`), `providerId`,
  `providerUserId` (replaces `guideId`). The user ids let each side list and check theirs without
  reading the profile.
- `SUPPORT`: `requesterUserId`, `requesterRole` (replace `userId`, `userRole`; clients, artisans
  and guides), `supportAgentId` + `supportAgentUserId` (unset while in the queue), **`open`**
  (boolean, for the partial unique index), `closedAt`, `closedByUserId`.
- Both: `lastActivityAt` (the list order: the latest message, or the start), `lastMessageAt`,
  `lastMessagePreview` (≤ 120 characters), `lastMessageSide`, `unread` keyed by side
  (`CLIENT` / `PROVIDER`, `REQUESTER` / `SUPPORT`), `createdAt`. No `version`: every change is one
  atomic update (`$inc` of the other side's counter, `findAndModify` to take or close).
- `messages`: `conversationId`, `senderSide`, `senderRole`, `senderUserId`, `body` (≤ 4000),
  `createdAt`. **No `senderName` snapshot**: names are read from `users`, so closing an account
  hides them (D-38).

Indexes (migration 0008): `conversations` `direct_unique` `{clientId, providerType, providerId}`
unique partial on `type: DIRECT` · `support_open_unique` `{requesterUserId}` unique partial on
`type: SUPPORT, open: true` · `client_list` `{clientUserId, lastActivityAt: -1}` ·
`provider_list` `{providerUserId, lastActivityAt: -1}` · `support_inbox`
`{type, open, supportAgentUserId, lastActivityAt: -1}`; `messages` `conversation_time`
`{conversationId, createdAt, _id}` (the `_id` breaks ties for the `before` / `after` cursors).
`ASSISTANT` comes with 3.9.

*As built (3.9, D-63):* assistant chats are **not** an `ASSISTANT` type here but two collections of
their own (they have no sides or unread counters, but a title, sources and trip drafts):

- `assistant_conversations`: `clientId`, `title` (null until named), `messageCount`,
  `lastActivityAt`, `lastMessageAt`, `lastMessagePreview` (≤ 120), `createdAt`. No `version`:
  changed only by atomic updates. Index `client_recent` `{clientId, lastActivityAt: -1, _id: -1}`.
- `assistant_messages`: `conversationId`, `clientId`, `role` (`USER` / `ASSISTANT`), `body`,
  `sources?`, `intent?`, `itinerary?` (a trip draft in the itinerary request shape), `products?` (ids), `savedItineraryId?`,
  `createdAt`. Indexes `conversation_time` `{conversationId, createdAt, _id}`, `client` `{clientId}`
  (account closing deletes them).

Migration `0010-assistant-indexes`.

### 12 · `landmarks`, `itineraries` (3.8)

**`landmarks`**

| Field | Type | Notes |
|---|---|---|
| **name** | String | |
| description? | String | |
| **category** | String | |
| **zone** | String | the legacy region / city |
| **location** | GeoJSON Point | `{type: "Point", coordinates: [lng, lat]}`, from legacy `latitude`, `longitude` |
| entryFee? | long | minor units + `currency` (D-1). Legacy `prix_entree double`. |
| priceCategory? | String | legacy `categorie_prix` |
| unesco | boolean | |
| historicalPeriod?, architecturalNotes?, intangibleHeritage? | String | |

Indexes: `{location: "2dsphere"}` · `{zone: 1, category: 1}` · text `{name, description}`.
CSV import (#100) upserts by `{name, zone}`. An index on those two keeps re-imports idempotent.

**`itineraries`**: the legacy `jours` was free-form JSON in a string. This is its real shape.

| Field | Type | Notes |
|---|---|---|
| **clientId** | String | |
| **title** | String | |
| startDate? | LocalDate | |
| generatedByAi | boolean | legacy `genere_paria` |
| days | Day[] | `{day: 1, city?, stops: [{kind, refId?, title, time?, note?}]}` |

`kind` is `LANDMARK · EXPERIENCE · ARTISAN · NOTE`. `refId` points at the matching collection, and
`title` is a snapshot, so a stop still reads correctly if its target is deleted.
Indexes: `{clientId: 1, createdAt: -1}`.

*As built (3.8, D-60, D-61):* **landmarks** gained `nameKey` and `zoneKey` (`NameKey` of the
name and zone: the unique name-in-zone the CSV import updates by, and the zone filter),
`currency`, `version`, `createdAt`, `updatedAt`. `category` is a fixed code
(`LandmarkCategory`); `priceCategory` is worked out from `entryFee` on every save (`FREE`, `LOW`
≤ 100 MAD, `MEDIUM` ≤ 300 MAD, `HIGH`). Indexes (migration 0009): `name_zone_unique`
`{nameKey, zoneKey}` unique (replaces `{name, zone}`) · `location_2dsphere` · `zone_category`
`{zoneKey, category, nameKey}` · `category` `{category, nameKey}` · `text_name_description`
(name weight 3, language `none`). The migration also adds the keys and `version: 0` to landmarks
written before it.

**itineraries** as built: `clientId`, `title`, `startDate?` (`LocalDate`), `notes?`,
`generatedByAi`, `days: [{city?, note?, stops: [{kind, refId?, title, time?, note?}]}]`, `version`,
`createdAt`, `updatedAt`. No day number: a day's place in the list is its number. `kind` adds
`GUIDE` (D-60). `time` is `"HH:mm"`. A linked stop's `title` is the target's name when last saved;
the API shows the current name while the target exists. Index `client_recent`
`{clientId, updatedAt: -1}` (the list is ordered by the latest change, not by creation).
`shareToken?` is the secret of the public link (D-207), absent while the trip is private; index
`share_token_unique`, partial (migration 0023).

### 13 · Commerce: designed in ADR-002

| Collection | Holds | Decisions |
|---|---|---|
| `availability_rules` | time slots of artisan workshops and guides | D-23, D-34 |
| `reservations` | workshop / experience / guide bookings, status history, Stripe authorisation | D-17, D-23, D-28, D-34 |
| `carts` | one per client, several artisans. *As built (3.11, D-66):* `clientId` (unique, migration `0012-carts`), `lines: [{productId, artisanId, quantity, addedAt}]` (≤ 50, no prices), `version`, `createdAt`, `updatedAt` | D-22 |
| `orders` | one per artisan per checkout, embedded lines with name and price snapshots, payment status + delivery status, **commission rate charged**. *As built (3.13, D-68):* unique `reference` `MS-O-…`, `checkoutId` (the payment's `purposeId`), items with weight, box size and customs data (D-97), address and shipping snapshots, `refundedAmount` + `refunds[]`, `statusHistory[]`; indexes `{checkoutId, createdAt}`, `{clientId, createdAt}`, `{artisanId, status, createdAt}`, `{status, paymentDueBy}`, `{status, shipBy}`, `{status, deliveredAt}`, `{clientUserId}`. Quotes in `checkout_quotes` (TTL a day after `expiresAt`); migration `0014-orders-shipping` | D-17, D-22, D-31 |
| `payments` | Stripe payment intents and webhook events (deduplicated). *As built (3.12, D-67):* plus `fee` (Stripe's fee at capture); indexes `{status, createdAt}`, `{createdAt}`; *(P3.3, D-91)* `capturedAt?`, when the client was charged, which the money figures read; indexes `{capturedAt}` and `{refunds.at}` (sparse, migration `0024`); webhook events in `payment_webhook_events` (`_id` = Stripe's event id, TTL 45 days on `receivedAt`) | D-20, D-26, D-28 |
| `shipments` | carrier shipments and tracking events, DHL first. *As built (3.13, D-68):* one per order (unique `orderId`), unique `{carrier, trackingNumber}`, `{status, lastPolledAt}` for the tracking job; places only (`from`, `to`), no names. Labels, and the commercial invoice of a parcel abroad (`commercialInvoice`, D-97), in `shipping_labels` (private bytes, unique `shipmentId`, TTL on `expiresAt`, 90 days). Only the fake carrier until DHL. Display rates in `fx_rates` (one document) | D-21, D-27 |
| `payouts` | what the platform owes each artisan and guide, and what was paid (outside Stripe). *As built (3.12, D-67):* three collections. `earnings` (one per charged booking, unique `source.type` + `source.id`, plus negative adjustments; `{beneficiaryType, beneficiaryId, status, createdAt}`, `{status, holdUntil}`, `payoutId`, `reservationId`, `paidAt` since P3.3), `payouts` (unique `reference` `MS-P-…`, the earnings taken, a copy of the bank account) and `payout_accounts` (one per artisan or guide, unique `{beneficiaryType, beneficiaryId}`); migration `0013-payments-earnings-payouts`. *Since P1.11 (D-81):* in both, the RIB is `ribEncrypted` (AES-256-GCM, `v1.<key id>.<base64>`) with `ribLast4` beside it; migration `0017-encrypt-ribs` | D-31 |

*(3.5, D-55: `availability_rules`, `reservations` and `payments` are built for bookings, with two
helper collections: `provider_locks`, one document per booked provider that every booking
transaction writes so two bookings of one provider never commit side by side, and `shedlock`, the
background jobs' locks. `payments` keep `provider` + `providerIntentId`; ADR-002 D-2 and D-7 have
the details.)*

D-1…D-4 apply to them too: money in minor units, ids, soft-delete rules.

### 14 · Platform

| Collection | Holds | Indexes |
|---|---|---|
| `token_blacklist` | revoked JWT ids (Step 1) | TTL on `expiresAt` (M0001, exists) |
| `schema_migrations` | the migration ledger (Step 1) | — |
| `job_runs` | how each background job last went (P1.13, D-85); `_id` = the name of its lock, or `database-backup`, written by the backup's container (P1.12, D-87): `watchedSince`, `lastStartedAt?`, `lastSuccessAt?`, `lastFailureAt?` | — |
| `reminders` | what a person was reminded of, once and for ever (P2.6, D-90): `_id` = what it was about, made of ids (`booking-answer:<id>`, `booking-session:<id>`, `order-ship:<id>`, `review:<client>:<ARTISAN or GUIDE>:<id>`), `sentAt` | — (created by `0023-reminders`, which also adds `{status, startAt}` on `reservations`) |
| `report_cases` | every report on one item until staff decide (P3.4, D-94), then the decision: `itemType` (`PRODUCT · EXPERIENCE · ARTISAN · GUIDE · REVIEW · MESSAGE · POST`), `itemId`, `ownerUserId` (→ `users`), `conversationId?` (a message), `open` (true, absent once decided), `firstReportedAt`, `lastReportedAt`, `reports: [{reporterUserId, reporterRole, reason, note?, createdAt}]` (≤ 200, one per person), `copies: [{title?, text?, rating?}]` (each version reported, once), `decision?: {action, reason?, byUserId, at}`, `erasedAt?` (copies, notes and reason go 12 months after the decision). No names (D-38), no `version`: atomic updates only | `{itemType, itemId}` unique while open, `{firstReportedAt, _id}` on the open ones, `{decision.at, _id}` descending, `ownerUserId`, `{erasedAt, decision.at}` (`0027-reports`) |
| `posts` | a traveller's post (P6.1, D-103): `authorUserId` (→ `users`), `authorEnabled` (a copy), `status` (`DRAFT · PUBLISHED`), `text?`, `images` (§ 8), `groupId?` (→ `interest_groups`), `tags: [{type, itemId}]` (≤ 5; `LANDMARK · GUIDE · ARTISAN · EXPERIENCE · ITINERARY`), `likeCount`, `publishedAt?`, `hiddenAt?`, `hiddenReason?`, `hiddenBy?`, `hiddenAutomatically`, `checkedAt?`, `version`. Saved whole while a draft; atomic updates only once published | `{status, publishedAt, _id}`, `{groupId, publishedAt, _id}`, `{tags.itemId, publishedAt, _id}`, `{authorUserId, createdAt, _id}`, all newest first; `{status, updatedAt}` (`0028-community`) |
| `post_likes` | one person likes one post: `postId`, `userId`, `createdAt`; written with `posts.likeCount` in one transaction | `{postId, userId}` unique, `userId` (`0028-community`) |
| `interest_groups` | `slug`, `name` and `description` (`{fr, en, ar}`), `cover?` (a photo, § 8), `position`, `archivedAt?`. Members and posts are counted, not stored | `slug` unique (`0028-community`) |
| `group_members` | `groupId`, `userId`, `createdAt` | `{groupId, userId}` unique, `userId` (`0028-community`) |
| `user_blocks` | `blockerUserId` no longer sees the posts of `blockedUserId`, `createdAt` | `{blockerUserId, blockedUserId}` unique, `blockedUserId` (`0028-community`) |
| `trip_groups` | a travel group (D-212): `organiserUserId` (→ `users`), `organiserEnabled` (a copy), `status` (`OPEN · CLOSED`), `title`, `description?`, `city`, `cityKey`, `startDate`, `endDate`, `places`, `memberCount` (moves with `trip_members`, in one transaction), `languages`, `interestGroupId?`, `hiddenAt?`, `hiddenReason?`, `hiddenBy?` | `{status, startDate, _id}`, `{cityKey, startDate, _id}`, `organiserUserId`, `{createdAt, _id}` (`0029-travel-groups`) |
| `trip_members` | one person in one travel group: `tripId`, `userId`, `status` (`REQUESTED · INVITED · MEMBER · DECLINED · LEFT · REMOVED`), `statusAt`, `organiser`, `note?`, `adultConfirmedAt?`, `unread` | `{tripId, userId}` unique, `{userId, status}`, `{status, statusAt}` (`0029-travel-groups`) |
| `trip_messages` | the private discussion: `tripId`, `memberId`, `senderUserId`, `body`, `createdAt`, `hiddenAt?`, `hiddenReason?`, `hiddenBy?` | `{tripId, createdAt, _id}`, `senderUserId` (`0029-travel-groups`) |
| `trip_proposals` | a stop proposed for the trip: `tripId`, `userId`, `day?`, `kind`, `refId?`, `title`, `note?`, `voterUserIds` (ids as strings), `kept`, `createdAt` | `tripId`, `userId`, `voterUserIds` (`0029-travel-groups`) |
| `departures` | a trip on a fixed date (D-213): `hostType` (`GUIDE · COOPERATIVE`), `guideId?` and `hostUserId?` (a guide's), `cooperativeId?` and `artisanId?` (a cooperative's), `status` (`PROPOSED · OPEN · CONFIRMED · CANCELLED`), `approvedAt?`, `title`, `description`, `city`, `cityKey`, `meetingPoint`, `startDate`, `startTime`, `endDate`, `decideBy`, `minPeople`, `maxPeople`, `peopleCount` (moves with `departure_seats`, in one transaction), `pricePerPerson` (MAD minor units, paid on the spot), `currency`, `included`, `programme: [{day, title, details?}]`, `languages`, `confirmedAt?`, `cancelledAt?`, `cancelCause?`, `cancelReason?` | `{startDate, _id}`, `{status, decideBy}`, `guideId`, `{hostUserId, startDate}`, `cooperativeId` (`0030-departures`) |
| `departure_seats` | one traveller in one departure: `departureId`, `userId`, `status` (`JOINED · LEFT · REMOVED`), `statusAt`, `people`, `note?`, `adultConfirmedAt` | `{departureId, userId}` unique, `{userId, status}` (`0030-departures`) |
| `provider_holds` | the time a guide or an artisan keeps for something else than a booking; `_id` = the departure's id: `providerType`, `providerId`, `startAt`, `endAt`; written under the provider's lock, deleted when it is cancelled | `{providerType, providerId, startAt}` (`0030-departures`) |
| `email_verifications` | the links that confirm an address (P1.4, D-84), several per account: `userId` (→ `users`), `email` (where it was sent: the link proves that address only), `tokenHash` (SHA-256), `createdAt`, `expiresAt`; deleted when the account closes | unique on `tokenHash`, `userId`, TTL on `expiresAt` (`0020-email-verifications`) |
| `email_changes` | the one change of address an account may have waiting (P1.5, D-86); `_id` = the user's id, so a new request replaces it: `newEmail` (where the link was sent), `tokenHash` (SHA-256), `createdAt`, `expiresAt`; deleted when it is used or cancelled, with a new password, and when the account closes | unique on `tokenHash`, TTL on `expiresAt` (`0021-email-changes`) |
| `password_resets` | the one link an account may use now to replace a forgotten password (P1.3, D-83); `_id` = the user's id, so a new request replaces it: `tokenHash` (SHA-256; the token itself is only in the mail, erased from `mail_outbox` once it left), `createdAt`, `expiresAt` | unique on `tokenHash`, TTL on `expiresAt` (`0019-password-resets`) |
| `rate_limits` | one count per limited action and visitor, account or email address (P1.10, D-82): `count`, `expiresAt` (the end of the period) | TTL on `expiresAt` (`0018-rate-limits`) |
| `login_attempts` | the wrong passwords in a row on one email, with or without an account (P1.10, D-82): `wrong`, `lastWrongAt`, `waitUntil?`, `alertedAt?` (the last mail to the owner), `expiresAt`, `version` | TTL on `expiresAt` (`0018-rate-limits`) |

The `_id` of these last two is a fingerprint (HMAC, its key derived from `JWT_SECRET`): neither holds an
email, an internet address or an account id.

---

## Dropped legacy fields and tables

The legacy system has no users (D-8), so nothing is lost. **Veto any of these and it comes back.**

| Legacy | Why it goes |
|---|---|
| `clients.tier_abonnement` | Displayed as "BASIC", and nothing sells or checks a subscription. |
| `clients.has_reviewed` | Derived: "a `platform_reviews` row exists for this user". |
| `artisans.qr_trace_id` | Only for `evenements_trace`, which is dropped (no caller). |
| `guides.qr_token` | Generated and returned, never read by any screen. |
| `admin_data.mode_acces`, `admins` table | No caller. ADMIN and ADMIN_DATA need nothing beyond `users`. |
| `produits.actif` + `deleted` | Replaced by `status` + `deletedAt`. |
| `produits.disponibilite`, `nb_commandes`, `note`, `image_url` | Replaced by stock (ADR-002), order counts computed from `orders`, `images[]`; the artisan's rating stands for `note` (D-56). |
| `experiences.image`, `note`, `prix` (a string) | Replaced by `images[]`, the ADR-002 price; the guide's rating stands for `note` (D-56). |
| `hotels`, `evenements_trace` | No caller (inventory, last section). |
| `messages.client_id` | Derivable from the conversation. |

---

## Consequences

- `core.database.Collections` gets one constant per collection above, added by the module that
  first uses it (Step 3), not all at once.
- Each module's first migration creates its indexes (`M0002-users-indexes`, …), so the index list
  in this ADR becomes code module by module and `migrate status` shows what exists.
- Spring Data auditing (`@EnableMongoAuditing`) is switched on in 3.1, with `users`.
- The seed (2.3) writes exactly these shapes, so it waits for the sign-off here.
- ADR-002 fills in § 13 and the `sale` / `workshop` / price fields of `products` and `experiences`.

---

## Questions for the owner

| ID | Question | Recommendation |
|---|---|---|
| **Q-16** | **One role per account?** A person who is both an artisan and a guide (or a guide who also wants to buy as a client) would need a second account with another email. The alternative, several roles on one account like jovi-mall, means a role switcher in every dashboard and a JWT that carries a list. | **One role per account** for now (as the legacy system does). Can be widened later without moving data: `role` becomes `roles`. |
| **Q-17** | **Who creates cooperatives?** Sign-up lets an artisan *search* for their cooperative, but no endpoint creating one survived the inventory, and production starts empty (D-33), so the search would always come back empty. (a) Admins manage the list: 4 new `/api/admin/cooperatives` endpoints. (b) At sign-up, an artisan who doesn't find theirs types its name and it is created. (c) Both. | **(c)**: artisans are never blocked, and admins can fix names and merge duplicates. |
| **Q-18** | **What does "delete a user" do** (admin `DELETE` on clients, artisans, guides)? Once orders, bookings and payouts exist, removing the account breaks money records. | **Close and anonymise, keep the records** (D-4, like wi-mall ADR-A02). A hard delete only for an account with no history at all. |
| **Q-19** | **Which currency are prices set and charged in?** MAD only; MAD set by artisans with prices shown converted for foreign visitors; or EUR / USD for everything. Matters for Stripe, payouts to Moroccan artisans, and DHL rates. *Needed by 2.4, not by this ADR*: every amount already carries its `currency`. | MAD set by artisans and charged in MAD, if the Hong Kong Stripe account can charge in MAD (to verify in 2.4). Show approximate conversions for foreign visitors. |
