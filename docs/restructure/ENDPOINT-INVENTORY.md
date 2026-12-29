# Endpoint Inventory — legacy API → new API

> Task **0.4** of [RESTRUCTURE-PLAN.md](RESTRUCTURE-PLAN.md). The checklist for Step 3: every
> legacy endpoint, who calls it today, and where it goes in the new backend.
>
> Generated 2026-12-22 from the code (controllers parsed, frontend calls traced to the dashboard
> that uses them), then mapped by hand. **169 endpoints · 33 controllers · 173 frontend calls.**

## How to read it

| Status | Meaning |
|---|---|
| `port` | Used today → moves to the new path. |
| `split` | One legacy endpoint served two audiences (e.g. admin *and* the user themself) → becomes two endpoints. |
| `merge` | Folded into another row's new endpoint (same path appears there). |
| `decide` | Not used (or half-built) but looks like an intended feature → **owner decides** (see below). |
| `drop` | No caller and no reason to keep it → not ported (D-8). |

"Used by" is the dashboard that actually calls it (traced through the Angular services).
"Access today" is what the legacy API enforces — *any logged-in user* on a write is one of the
holes accepted until cutover (D-9).

The **Ported** column is ticked during Step 3, when the new endpoint exists and is tested.

## New API conventions

| Prefix | Who | Role check |
|---|---|---|
| `/api/auth` | anyone | login, logout, register |
| `/api/public` | anyone, no login | read-only data the public site shows |
| `/api/account` | any logged-in user | things every role has: notifications, support chat, platform review |
| `/api/client` | CLIENT | on the controller class |
| `/api/artisan` | ARTISAN | on the controller class |
| `/api/guide` | GUIDE | on the controller class |
| `/api/support` | SUPPORT | on the controller class |
| `/api/admin` | ADMIN (reads marked *ADMIN, ADMIN_DATA* also allow ADMIN_DATA) | on the controller class / method |

- "My own data" is resolved from the token: `/api/artisan/products`, never `/api/artisans/{artisanId}/produits`.
- Resource names are **English** (`products`, `orders`, `reviews`), like wi-mall.
- Actions are verbs where it helps (`/accept`, `/reject`, `/cancel`, `/publish`), like wi-mall's task-oriented API.

## Summary

| Status | Count |
|---|---|
| `port` | 119 |
| `split` | 8 |
| `merge` | 7 |
| `decide` | 0 |
| `drop` | 35 |
| **total** | **169** |

New API size: **135 distinct endpoints** (from 169).

**Ported so far: 127 legacy rows** (3.1: #23–#25; 3.2: the 22 rows of the clients, artisans, guides, cooperatives and DMCs sections; 3.3: the 16 rows of the catalog section; 3.4: the 11 rows of the experiences section; 3.5: the 11 booking rows; 3.6: the 19 rows of the reviews, platform-reviews, favorites and notifications sections; 3.7: the 19 rows of the messaging and support sections; 3.8: the 9 rows of the landmarks and itineraries sections; 3.9: the 10 rows of the assistant and pricing sections; 3.10: the 5 rows of the admins section; 3.13: #45, #47), plus the new capabilities marked ✅ below.

## Owner decisions (0.4.c)

| ID | Question | Rows | Answer |
|---|---|---|---|
| D-a | **Itineraries**: displayed on the client dashboard, but nothing created them. | #36, #93, #94 | **Keep, and build creation.** (2026-12-22) |
| D-b | **Orders (`commandes`)**: artisans list them, but nothing created them. | #45, #47 | **Keep both concepts.** *Order* = a product bought and **delivered** to the client. *Reservation* = the client **comes to the artisan's workshop** to make the product with the artisan. (2026-12-22) — implementation design open: see the plan, Q-8. |
| D-c | **DMC**: admins create them, but a DMC cannot log in anywhere. | #51, #53–#55 | **Keep the role, minimal.** DMCs are travel agencies offering routes and guides; for now the platform itself suggests routes and guides, so DMCs only get admin CRUD. They grow with the platform later. (2026-12-22) |
| D-d | **Experience editing and image management** for guides. | #63, #67–#69 | **Yes, build them.** (2026-12-22) |
| D-e | **Product publish/unpublish**: backend ready, never wired into the dashboard. | #120, #121 | **Keep the draft → publish/unpublish workflow**: the artisan decides when a product goes live and can hide it later. (2026-12-22) |

Conventions:

| ID | Proposal | Answer |
|---|---|---|
| R-1 | English resource names in the new API (`products` instead of `produits`, `reviews` instead of `avis`). | **OK** (2026-12-22) |
| R-2 | The marketplace data (products, artisans, guides, experiences, landmarks) becomes **`/api/public`** — browsable without login. Today guides, experiences and landmarks require login, and the whole client area is behind the client guard. | **OK — browsable without login** (2026-12-22) |
| R-3 | A role-agnostic `/api/account` prefix for notifications, support chat and the platform review, because artisans also use the support chat and the rating popup appears for every role. | **OK** (2026-12-22) |


## 3.1 · auth

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 23 | [`POST /api/auth/logout`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AuthController.java#L48) | public | admin, adminData, artisan, client, guide, support | `POST /api/auth/logout` | `port` | Always 200; revokes the token and clears the session cookie. | [x] |
| 24 | [`POST /api/auth/login`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AuthController.java#L80) | public | login/sign-up | `POST /api/auth/login` | `port` | Sets the httpOnly `ms_session` cookie (D-40); body = the user, never the token. DMC refused (D-36). | [x] |
| 25 | [`POST /api/auth/register`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AuthController.java#L113) | public | login/sign-up | `POST /api/auth/register` | `port` | CLIENT, GUIDE, ARTISAN only (unchanged). Now also signs in. Artisan cooperative by id, by typed name (created, D-37) or none. | [x] |

## 3.2 · clients

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 33 | [`GET /api/clients`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L36) | any logged-in user | admin, adminData | `GET /api/admin/clients (ADMIN, ADMIN_DATA)` | `port` | Filters `status`, `q`, paging; closed accounts hidden unless `status=CLOSED`. | [x] |
| 34 | [`DELETE /api/clients/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L41) | any logged-in user | admin | `DELETE /api/admin/clients/{id}` | `port` | Closes and anonymises the account (D-38). Today any logged-in user can delete any client. | [x] |
| 35 | [`GET /api/clients/me`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L47) | any logged-in user · checks caller | client | `GET /api/client/me` | `port` |  | [x] |
| 38 | [`GET /api/clients/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L70) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 39 | [`PUT /api/clients/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L76) | any logged-in user | admin, client | `PUT /api/account/me`<br>`PUT /api/admin/clients/{id}` | `split` | Own identity moved to `PUT /api/account/me`, shared by every role (D-51); suspend is its own endpoint. Today any logged-in user can edit any client. | [x] |
| 40 | [`POST /api/clients`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L82) | any logged-in user | admin | `POST /api/admin/clients` | `port` | The admin sets an initial password (D-51). | [x] |

## 3.2 · artisans

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 17 | [`DELETE /api/artisans/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L25) | any logged-in user | admin | `DELETE /api/admin/artisans/{id}` | `port` | Closes and anonymises the account (D-38). | [x] |
| 18 | [`GET /api/artisans/me`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L31) | any logged-in user · checks caller | artisan | `GET /api/artisan/me` | `port` |  | [x] |
| 19 | [`GET /api/artisans`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L38) | any logged-in user | admin, adminData, client | `GET /api/admin/artisans (ADMIN, ADMIN_DATA)`<br>`GET /api/public/artisans` | `split` | Admin list vs. marketplace list. | [x] |
| 20 | [`GET /api/artisans/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L43) | public | client | `GET /api/public/artisans/{id}` | `port` | Public artisan profile. | [x] |
| 21 | [`PUT /api/artisans/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L49) | any logged-in user | admin, artisan | `PUT /api/artisan/me`<br>`PUT /api/admin/artisans/{id}` | `split` | Own profile vs. admin edit. Today any logged-in user can edit any artisan. | [x] |
| 22 | [`POST /api/artisans`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ArtisanController.java#L55) | any logged-in user | admin | `POST /api/admin/artisans` | `port` |  | [x] |

## 3.2 · guides

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 74 | [`GET /api/guides`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L32) | any logged-in user | admin, adminData, client | `GET /api/admin/guides (ADMIN, ADMIN_DATA)`<br>`GET /api/public/guides` | `split` | Admin list vs. marketplace list. | [x] |
| 75 | [`DELETE /api/guides/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L37) | any logged-in user | admin | `DELETE /api/admin/guides/{id}` | `port` | Closes and anonymises the account (D-38). Today any logged-in user can delete any guide. | [x] |
| 76 | [`GET /api/guides/me`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L43) | any logged-in user · checks caller | guide | `GET /api/guide/me` | `port` |  | [x] |
| 77 | [`GET /api/guides/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L50) | any logged-in user | client | `GET /api/public/guides/{id}` | `port` | Public guide profile: listed guides only (certified, available, enabled). | [x] |
| 80 | [`POST /api/guides`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L66) | any logged-in user | admin | `POST /api/admin/guides` | `port` |  | [x] |
| 81 | [`PUT /api/guides/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L72) | any logged-in user | admin, guide | `PUT /api/guide/me`<br>`PUT /api/admin/guides/{id}` | `split` | Own profile vs. admin edit. Only the admin certifies. | [x] |

## 3.2 · cooperatives

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 48 | [`GET /api/cooperatives/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CooperativeController.java#L22) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 49 | [`GET /api/cooperatives/search`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CooperativeController.java#L33) | any logged-in user | login/sign-up | `GET /api/public/cooperatives/search` | `port` | Must be public: sign-up calls it before login (broken today — always "not found"). | [x] |
| 50 | [`POST /api/cooperatives`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CooperativeController.java#L41) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |

## 3.2 · dmcs

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 51 | [`GET /api/dmcs`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/DMCController.java#L23) | any logged-in user | admin, adminData | `GET /api/admin/dmcs (ADMIN, ADMIN_DATA)` | `port` | D-c: role kept, minimal — admin CRUD only, no DMC dashboard for now. | [x] |
| 52 | [`GET /api/dmcs/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/DMCController.java#L28) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 53 | [`POST /api/dmcs`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/DMCController.java#L33) | any logged-in user | admin | `POST /api/admin/dmcs` | `port` | Today any logged-in user can create DMCs. | [x] |
| 54 | [`PUT /api/dmcs/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/DMCController.java#L38) | any logged-in user | admin | `PUT /api/admin/dmcs/{id}` | `port` |  | [x] |
| 55 | [`DELETE /api/dmcs/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/DMCController.java#L43) | any logged-in user | admin | `DELETE /api/admin/dmcs/{id}` | `port` | Closes the account (D-38). | [x] |

## 3.3 · catalog

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 88 | [`POST /api/produits/{produitId}/images`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ImageController.java#L40) | any logged-in user · checks caller | artisan | `POST /api/artisan/products/{id}/images` | `port` |  | [x] |
| 89 | [`GET /api/produits/{produitId}/images`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ImageController.java#L83) | public | artisan | `GET /api/artisan/products/{id}/images` | `port` | Public readers get images embedded in the product. | [x] |
| 90 | [`PUT /api/produits/{produitId}/images/{imageId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ImageController.java#L88) | any logged-in user · checks caller | artisan | `PUT /api/artisan/products/{id}/images/{imageId}` | `port` | Replace one image. | [x] |
| 91 | [`DELETE /api/produits/{produitId}/images/{imageId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ImageController.java#L117) | any logged-in user · checks caller | artisan | `DELETE /api/artisan/products/{id}/images/{imageId}` | `port` |  | [x] |
| 92 | [`PUT /api/produits/{produitId}/images/{imageId}/cover`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ImageController.java#L146) | any logged-in user · checks caller | artisan | `PUT /api/artisan/products/{id}/images/{imageId}/cover` | `port` |  | [x] |
| 114 | [`GET /api/produits`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L28) | public | client | `GET /api/public/products` | `port` | Real pagination (`meta`) — the marketplace shows only 20 today. | [x] |
| 115 | [`GET /api/artisans/{artisanId}/produits`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L36) | any logged-in user | artisan, client | `GET /api/artisan/products`<br>`GET /api/public/artisans/{id}/products` | `split` | Own products incl. drafts vs. public published products (absorbs #116). | [x] |
| 116 | [`GET /api/artisans/{artisanId}/produits/published`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L41) | public | — (service method never called) | `GET /api/public/artisans/{id}/products` | `merge` | Never called; becomes the public list in #115. | — |
| 117 | [`GET /api/produits/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L46) | public | artisan, client | `GET /api/public/products/{id}`<br>`GET /api/artisan/products/{id}` | `split` | Public (published only) vs. own product (incl. drafts). | [x] |
| 118 | [`POST /api/artisans/{artisanId}/produits`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L51) | any logged-in user · checks caller | artisan | `POST /api/artisan/products` | `port` | Artisan id from token instead of path. | [x] |
| 119 | [`PUT /api/produits/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L58) | any logged-in user · checks caller | artisan | `PUT /api/artisan/products/{id}` | `port` |  | [x] |
| 120 | [`POST /api/produits/{id}/publish`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L65) | any logged-in user · checks caller | — (service method never called) | `POST /api/artisan/products/{id}/publish` | `port` | D-e: draft → publish workflow kept; wire it into the new partner-dash. | [x] |
| 121 | [`POST /api/produits/{id}/unpublish`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L71) | any logged-in user · checks caller | — (service method never called) | `POST /api/artisan/products/{id}/unpublish` | `port` | D-e: the artisan can hide a live product. | [x] |
| 122 | [`DELETE /api/produits/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ProduitController.java#L77) | any logged-in user · checks caller | artisan | `DELETE /api/artisan/products/{id}` | `port` |  | [x] |
| 160 | [`POST /api/produits/{produitId}/sustainability`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L21) | any logged-in user | artisan | `PUT /api/artisan/products/{id}/sustainability` | `port` | Create-or-update. | [x] |
| 161 | [`GET /api/produits/{produitId}/sustainability`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L29) | public | — (service method never called) | — | `drop` | Service method never called; sustainability is embedded in the product. | — |
| 162 | [`GET /api/artisans/{artisanId}/sustainability`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L38) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 165 | [`DELETE /api/produits/{produitId}/sustainability`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L57) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 163 | [`GET /api/artisans/{artisanId}/sustainability/profile`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L43) | any logged-in user | client | `GET /api/public/artisans/{id}/sustainability` | `port` | Artisan sustainability profile on the public profile. Moved from 3.2: needs the sustainability data (D-51). | [x] |
| 164 | [`GET /api/artisans/{artisanId}/sustainability/dashboard`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SustainabilityController.java#L52) | any logged-in user | artisan | `GET /api/artisan/sustainability/dashboard` | `port` | Moved from 3.2: needs the sustainability data (D-51). | [x] |

## 3.4 · experiences

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 58 | [`GET /api/experiences/guide/me`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L21) | any logged-in user · checks caller | guide | `GET /api/guide/experiences` | `port` |  | [x] |
| 59 | [`GET /api/experiences/guide/{guideId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L28) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 60 | [`GET /api/experiences/published`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L33) | any logged-in user | client | `GET /api/public/experiences` | `port` | Published experiences for the marketplace. | [x] |
| 61 | [`GET /api/experiences/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L38) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. Re-added as `GET /api/public/experiences/{id}` (new capability, D-53): bookings start from it. | — |
| 62 | [`POST /api/experiences`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L43) | any logged-in user · checks caller | guide | `POST /api/guide/experiences` | `port` |  | [x] |
| 63 | [`PUT /api/experiences/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L50) | any logged-in user | — (service method never called) | `PUT /api/guide/experiences/{id}` | `port` | D-d: guides can edit experiences (new UI). | [x] |
| 64 | [`PATCH /api/experiences/{id}/toggle-status`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L55) | any logged-in user | guide | `POST /api/guide/experiences/{id}/publish`<br>`POST /api/guide/experiences/{id}/unpublish` | `port` | The toggle became two explicit routes, like products (D-53). | [x] |
| 65 | [`DELETE /api/experiences/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceController.java#L60) | any logged-in user | guide | `DELETE /api/guide/experiences/{id}` | `port` |  | [x] |
| 66 | [`POST /api/experiences/{experienceId}/images`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceImageController.java#L33) | any logged-in user · checks caller | guide | `POST /api/guide/experiences/{id}/images` | `port` |  | [x] |
| 67 | [`GET /api/experiences/{experienceId}/images`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceImageController.java#L85) | any logged-in user | — (no caller) | `GET /api/guide/experiences/{id}/images` | `port` | D-d. | [x] |
| 68 | [`DELETE /api/experiences/{experienceId}/images/{imageId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceImageController.java#L90) | any logged-in user · checks caller | — (no caller) | `DELETE /api/guide/experiences/{id}/images/{imageId}` | `port` | D-d. | [x] |
| 69 | [`PUT /api/experiences/{experienceId}/images/{imageId}/cover`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ExperienceImageController.java#L125) | any logged-in user · checks caller | — (no caller) | `PUT /api/guide/experiences/{id}/images/{imageId}/cover` | `port` | D-d. | [x] |
| 78 | [`GET /api/guides/{id}/experiences`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L56) | any logged-in user | client | `GET /api/public/guides/{id}/experiences` | `port` | Moved from 3.2: needs experiences (D-51). | [x] |

## 3.5 · reservations

> Legacy reservations had three types (`PRODUCT`, `EXPERIENCE`, `GUIDE`). These rows only say
> which **dashboard calls** the new API must answer. The booking model itself (slots,
> confirmation, authorise-then-capture, for artisans **and** guides) is designed fresh in
> ADR-002 (D-34, D-35), so `type = PRODUCT` below means "workshop booking", nothing more.

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 37 | [`GET /api/clients/{id}/reservations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L65) | any logged-in user | client | `GET /api/client/reservations` | `port` | Single list for all types (`?offeringType=`); absorbs #133 and #139. | [x] |
| 123 | [`GET /api/reservations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L22) | any logged-in user | admin, adminData | `GET /api/admin/reservations`, `GET /api/admin/reservations/{id}` (ADMIN, ADMIN_DATA) | `port` |  | [x] |
| 124 | [`GET /api/reservations/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L27) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 125 | [`GET /api/reservations/guide/{guideId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L32) | any logged-in user | guide | `GET /api/guide/reservations` | `port` | All reservations of the guide (GUIDE + EXPERIENCE types); absorbs #138. | [x] |
| 126 | [`GET /api/reservations/client/{clientId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L37) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 127 | [`POST /api/reservations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L42) | any logged-in user | client | `POST /api/client/reservations` | `port` | One create for every type (`type` in body); absorbs #130 and #136. | [x] |
| 128 | [`PATCH /api/reservations/{id}/status`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L47) | any logged-in user | client, guide | `POST /api/client/reservations/{id}/cancel`<br>`POST /api/guide/reservations/{id}/complete` | `split` | Client only ever sets CANCELLED; guide sets CONFIRMED/CANCELLED (= accept/reject, #140/#141) or COMPLETED. | [x] |
| 129 | [`DELETE /api/reservations/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L54) | any logged-in user | admin | `POST /api/admin/reservations/{id}/cancel` | `port` | Changed (D-55): cancels with a full refund instead of deleting; the booking and its payment stay on record. | [x] |
| 130 | [`POST /api/reservations/product`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L62) | any logged-in user | client | `POST /api/client/reservations` | `merge` | type = PRODUCT. | — |
| 131 | [`GET /api/reservations/product/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L69) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 132 | [`GET /api/reservations/product/artisan/{artisanId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L74) | any logged-in user | artisan | `GET /api/artisan/reservations` | `port` | Product reservations of the artisan. | [x] |
| 133 | [`GET /api/reservations/product/client/{clientId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L80) | any logged-in user | client | `GET /api/client/reservations` | `merge` | `?type=PRODUCT`. | — |
| 134 | [`POST /api/reservations/product/{id}/accept`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L86) | any logged-in user | artisan | `POST /api/artisan/reservations/{id}/accept` | `port` |  | [x] |
| 135 | [`POST /api/reservations/product/{id}/reject`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L94) | any logged-in user | artisan | `POST /api/artisan/reservations/{id}/reject` | `port` |  | [x] |
| 136 | [`POST /api/reservations/experience`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L104) | any logged-in user | client | `POST /api/client/reservations` | `merge` | type = EXPERIENCE. | — |
| 137 | [`GET /api/reservations/experience/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L111) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 138 | [`GET /api/reservations/experience/guide/{guideId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L116) | any logged-in user | guide | `GET /api/guide/reservations` | `merge` | `?type=EXPERIENCE`. | — |
| 139 | [`GET /api/reservations/experience/client/{clientId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L122) | any logged-in user | client | `GET /api/client/reservations` | `merge` | `?type=EXPERIENCE`. | — |
| 140 | [`POST /api/reservations/experience/{id}/accept`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L128) | any logged-in user | guide | `POST /api/guide/reservations/{id}/accept` | `port` | Also covers GUIDE-type reservations (today via #128). | [x] |
| 141 | [`POST /api/reservations/experience/{id}/reject`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReservationController.java#L136) | any logged-in user | guide | `POST /api/guide/reservations/{id}/reject` | `port` |  | [x] |

## 3.5 · orders

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 45 | [`GET /api/artisans/{artisanId}/commandes`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CommandeController.java#L21) | any logged-in user | artisan | `GET /api/artisan/orders` | `port` | D-b: orders kept next to reservations; client-side order endpoints are new — see "New capabilities" below. *3.13 (D-68):* paid orders only, `status` filter, plus `GET /api/artisan/orders/{id}`. | [x] 3.13 |
| 46 | [`GET /api/commandes/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CommandeController.java#L26) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 47 | [`PUT /api/commandes/{id}/statut`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/CommandeController.java#L31) | any logged-in user | artisan | `PATCH /api/artisan/orders/{id}/status` | `port` | D-b: status lifecycle to be designed. *3.13 (D-68):* no free status setter: the artisan **ships** (`POST /api/artisan/orders/{id}/ship`, label at `/label`) or **cancels** (`/cancel`); delivery comes from the carrier's tracking. | [x] 3.13 |

## 3.6 · reviews

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 26 | [`GET /api/avis/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AvisController.java#L22) | any logged-in user | — (service method never called) | — | `drop` | Service method never called. | — |
| 27 | [`GET /api/avis/guide/{guideId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AvisController.java#L28) | any logged-in user | guide | `GET /api/guide/reviews` | `port` | Reviews the guide received; id from token. | [x] |
| 28 | [`GET /api/avis/artisan/{artisanId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AvisController.java#L33) | any logged-in user | artisan | `GET /api/artisan/reviews` | `port` | Reviews the artisan received; id from token. | [x] |
| 29 | [`POST /api/avis`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AvisController.java#L38) | any logged-in user | client | `POST /api/client/reviews` | `port` | Only after a completed booking with that artisan or guide; writing again replaces the review (D-56, D-57). | [x] |
| 30 | [`GET /api/avis/check`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AvisController.java#L44) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 79 | [`GET /api/guides/{id}/avis`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideController.java#L61) | any logged-in user | client | `GET /api/public/guides/{id}/reviews` | `port` | Moved from 3.2: needs reviews (D-51). Now public (D-25). | [x] |

## 3.6 · platform-reviews

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 142 | [`GET /api/reviews/public`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L26) | public | landing page | `GET /api/public/platform-reviews` | `port` | Approved reviews shown on the landing page. | [x] |
| 143 | [`GET /api/reviews/check`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L32) | any logged-in user · checks caller | login/sign-up | `GET /api/account/platform-review` | `port` | Has the user already reviewed the platform? (any role) Returns the review, or `data: null`. | [x] |
| 144 | [`GET /api/reviews/my-review`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L40) | any logged-in user · checks caller | — (service method never called) | — | `drop` | Service method never called; #143 returns it. | — |
| 145 | [`POST /api/reviews`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L47) | any logged-in user · checks caller | any role (rating popup) | `POST /api/account/platform-review` | `port` | Rating popup, any role. | [x] |
| 146 | [`GET /api/admin/reviews`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L56) | ADMIN | admin | `GET /api/admin/platform-reviews` | `port` | ADMIN only, filter `status`. | [x] |
| 147 | [`GET /api/admin/reviews/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L64) | ADMIN | — (service method never called) | — | `drop` | Service method never called. | — |
| 148 | [`PATCH /api/admin/reviews/{id}/approve`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L71) | ADMIN | admin | `POST /api/admin/platform-reviews/{id}/approve` | `port` |  | [x] |
| 149 | [`PATCH /api/admin/reviews/{id}/reject`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L78) | ADMIN | admin | `POST /api/admin/platform-reviews/{id}/reject` | `port` |  | [x] |
| 150 | [`DELETE /api/admin/reviews/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ReviewController.java#L85) | ADMIN | admin | `DELETE /api/admin/platform-reviews/{id}` | `port` |  | [x] |

## 3.6 · favorites

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 70 | [`GET /api/favorites`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/FavoriteController.java#L31) | any logged-in user | client | `GET /api/client/favorites` | `port` |  | [x] |
| 71 | [`GET /api/favorites/{type}/{itemId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/FavoriteController.java#L41) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 72 | [`POST /api/favorites`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/FavoriteController.java#L51) | any logged-in user | client | `POST /api/client/favorites` | `port` |  | [x] |
| 73 | [`DELETE /api/favorites/{type}/{itemId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/FavoriteController.java#L61) | any logged-in user | client | `DELETE /api/client/favorites/{type}/{itemId}` | `port` | Answers the same when it was not a favorite. | [x] |

## 3.6 · notifications

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 106 | [`GET /api/notifications`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/NotificationController.java#L32) | any logged-in user · checks caller | client, support | `GET /api/account/notifications` | `port` | Per user, any role. | [x] |
| 107 | [`GET /api/notifications/unread-count`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/NotificationController.java#L49) | any logged-in user · checks caller | client, support | `GET /api/account/notifications/unread-count` | `port` |  | [x] |
| 108 | [`PUT /api/notifications/{id}/read`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/NotificationController.java#L59) | any logged-in user · checks caller | client | `PATCH /api/account/notifications/{id}/read` | `port` |  | [x] |
| 109 | [`PUT /api/notifications/read-all`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/NotificationController.java#L69) | any logged-in user · checks caller | client | `PATCH /api/account/notifications/read-all` | `port` |  | [x] |
| 110 | [`DELETE /api/notifications/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/NotificationController.java#L79) | any logged-in user · checks caller | client | `DELETE /api/account/notifications/{id}` | `port` |  | [x] |

## 3.7 · messaging

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 41 | [`GET /api/client-messages/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientMessageController.java#L30) | any logged-in user | client | `GET /api/client/conversations` | `port` | Client↔guide or artisan conversations (D-58), most recent activity first. | [x] |
| 42 | [`GET /api/client-messages/conversations/{conversationId}/messages`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientMessageController.java#L35) | any logged-in user | client | `GET /api/client/conversations/{id}/messages` | `port` | Oldest first; `before` / `after` a message id (D-59). Marks the conversation read. | [x] |
| 43 | [`POST /api/client-messages/send`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientMessageController.java#L44) | any logged-in user | client | `POST /api/client/conversations/{id}/messages` | `port` | Conversation id moves from body to path. | [x] |
| 44 | [`POST /api/client-messages/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientMessageController.java#L50) | any logged-in user | client | `POST /api/client/conversations` | `port` | Get-or-create with a guide or an artisan on the marketplace: `201` started, `200` found (D-58). | [x] |
| 82 | [`GET /api/guide-messages/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideMessageController.java#L24) | any logged-in user · checks caller | guide | `GET /api/guide/conversations` | `port` | Artisans too: `GET /api/artisan/conversations` (D-58). | [x] |
| 83 | [`GET /api/guide-messages/conversations/{conversationId}/messages`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideMessageController.java#L31) | any logged-in user | guide | `GET /api/guide/conversations/{id}/messages` | `port` |  | [x] |
| 84 | [`POST /api/guide-messages/send`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideMessageController.java#L36) | any logged-in user · checks caller | guide | `POST /api/guide/conversations/{id}/messages` | `port` |  | [x] |
| 85 | [`POST /api/guide-messages/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/GuideMessageController.java#L43) | any logged-in user · checks caller | guide | `POST /api/guide/conversations` | `port` | Get-or-create with a client; a new one only with a client who booked this provider, else `409 MESSAGING_NOT_ALLOWED` (D-58). | [x] |

## 3.7 · support

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 151 | [`GET /api/admins/supports`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportController.java#L23) | ADMIN | admin | `GET /api/admin/support-agents` | `port` | Shared admin shape; `GET /{id}`, suspend and reactivate are new (D-59). | [x] |
| 152 | [`GET /api/admins/supports/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportController.java#L28) | ADMIN | — (service method never called) | — | `drop` | Service method never called. | — |
| 153 | [`POST /api/admins/supports`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportController.java#L33) | ADMIN | admin | `POST /api/admin/support-agents` | `port` |  | [x] |
| 154 | [`PUT /api/admins/supports/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportController.java#L38) | ADMIN | admin | `PUT /api/admin/support-agents/{id}` | `port` |  | [x] |
| 155 | [`DELETE /api/admins/supports/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportController.java#L43) | ADMIN | admin | `DELETE /api/admin/support-agents/{id}` | `port` | Closes and anonymises (D-38); the agent's open conversations go back to the queue. | [x] |
| 156 | [`GET /api/support-messages/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportMessageController.java#L25) | any logged-in user · checks caller | support | `GET /api/support/conversations` | `port` | Shared inbox: `view=QUEUE`, `MINE` (default) or `CLOSED` (D-58). | [x] |
| 157 | [`GET /api/support-messages/conversations/{conversationId}/messages`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportMessageController.java#L32) | any logged-in user · checks caller | support | `GET /api/support/conversations/{id}/messages` | `port` |  | [x] |
| 158 | [`POST /api/support-messages/send`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportMessageController.java#L42) | any logged-in user · checks caller | support | `POST /api/support/conversations/{id}/messages` | `port` | The first answer takes the conversation; another agent gets `409 SUPPORT_CONVERSATION_TAKEN` (D-58). | [x] |
| 159 | [`POST /api/support-messages/conversations/{conversationId}/close`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/SupportMessageController.java#L50) | any logged-in user · checks caller | support | `POST /api/support/conversations/{id}/close` | `port` | By the agent who has it, or any agent while nobody does; notifies the requester. | [x] |
| 166 | [`POST /api/user-support/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/UserSupportMessageController.java#L31) | any logged-in user · checks caller | client | `POST /api/account/support/conversations` | `port` | Get-or-create; one open per user; clients, artisans and guides. | [x] |
| 167 | [`GET /api/user-support/conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/UserSupportMessageController.java#L41) | any logged-in user · checks caller | — (service method never called) | — | `drop` | Service method never called. | — |
| 168 | [`GET /api/user-support/conversations/{conversationId}/messages`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/UserSupportMessageController.java#L51) | any logged-in user · checks caller | client | `GET /api/account/support/conversations/{id}/messages` | `port` |  | [x] |
| 169 | [`POST /api/user-support/send`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/UserSupportMessageController.java#L64) | any logged-in user · checks caller | client | `POST /api/account/support/conversations/{id}/messages` | `port` |  | [x] |

## 3.8 · landmarks

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 95 | [`GET /api/admin/landmarks`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L25) | ADMIN | admin | `GET /api/admin/landmarks` | `port` | Filters `q`, `category`, `zone`, `unesco`; paged. `GET /{id}` added (D-61). | [x] |
| 96 | [`GET /api/admin/landmarks/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L31) | ADMIN | — (service method never called) | — | `drop` | Service method never called. | — |
| 97 | [`POST /api/admin/landmarks`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L37) | ADMIN | admin | `POST /api/admin/landmarks` | `port` | Name + zone unique, ignoring case and accents (`409 LANDMARK_EXISTS`). | [x] |
| 98 | [`PUT /api/admin/landmarks/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L43) | ADMIN | admin | `PUT /api/admin/landmarks/{id}` | `port` | Replaces every field (legacy patched them). | [x] |
| 99 | [`DELETE /api/admin/landmarks/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L49) | ADMIN | admin | `DELETE /api/admin/landmarks/{id}` | `port` | Itineraries keep the stop, marked unavailable. | [x] |
| 100 | [`POST /api/admin/landmarks/import-csv`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkController.java#L56) | ADMIN | admin | `POST /api/admin/landmarks/import-csv` | `port` | Legacy columns kept; a row with the same name and zone updates (D-60); all or nothing, every wrong line listed (D-61). | [x] |
| 101 | [`GET /api/landmarks`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkPublicController.java#L20) | any logged-in user | client | `GET /api/public/landmarks` | `port` | Client dashboard map; login required today. Open without login (D-25); filters and `near`; plus `/map` (markers), `/zones`, `/{id}` (D-61). | [x] |
| 102 | [`GET /api/landmarks/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/LandmarkPublicController.java#L25) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |

## 3.8 · itineraries

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 36 | [`GET /api/clients/{id}/itineraires`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ClientController.java#L60) | any logged-in user | client | `GET /api/client/itineraries` | `port` | D-a: kept; creation gets built (#94). Summaries, most recently changed first. | [x] |
| 93 | [`GET /api/itineraires/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ItineraireController.java#L22) | any logged-in user | — (no caller) | `GET /api/client/itineraries/{id}` | `port` | D-a: needed once clients create itineraries. With the stops' availability and the landmarks' coordinates. | [x] |
| 94 | [`POST /api/itineraires`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ItineraireController.java#L28) | any logged-in user | — (no caller) | `POST /api/client/itineraries` | `port` | D-a: build creation (no UI for it today). Built (D-16, D-60), with `PUT` (edit) and `DELETE`: a full builder. | [x] |

## 3.9 · assistant

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 12 | [`GET /api/ai-conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AiConversationController.java#L21) | any logged-in user · checks caller | client | `GET /api/client/assistant/conversations` | `port` | Paged, most recently active first (D-63). | [x] |
| 13 | [`GET /api/ai-conversations/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AiConversationController.java#L27) | any logged-in user · checks caller | client | `GET /api/client/assistant/conversations/{id}` | `port` |  | [x] |
| 14 | [`POST /api/ai-conversations`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AiConversationController.java#L39) | any logged-in user · checks caller | client | `POST /api/client/assistant/conversations` | `port` | Optional `title`; `/chat` without a conversation also starts one (D-63). | [x] |
| 15 | [`PATCH /api/ai-conversations/{id}/titre`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AiConversationController.java#L46) | any logged-in user · checks caller | client | `PATCH /api/client/assistant/conversations/{id}` | `port` | Rename (title). | [x] |
| 16 | [`DELETE /api/ai-conversations/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AiConversationController.java#L62) | any logged-in user · checks caller | client | `DELETE /api/client/assistant/conversations/{id}` | `port` | Deletes its messages too. | [x] |
| 31 | [`POST /api/chat`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ChatController.java#L21) | public | client | `POST /api/client/assistant/chat` | `port` | Public today (`/api/chat/**`); becomes CLIENT-only. Relays to the **n8n** assistant workflow (D-62), not the Python service; every exchange is saved, the history is read from the database (the legacy chat kept nothing). Replies may carry a trip draft, saved with `POST /api/client/assistant/messages/{id}/itinerary` (D-62). | [x] |
| 32 | [`GET /api/chat/health`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/ChatController.java#L26) | public | — (service method never called) | — | `drop` | Service method never called. AI reachability goes into /api/health/ready (`checks.ai`, information only, D-63). | — |
| 103 | [`GET /api/messages/{clientId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/MessageController.java#L22) | any logged-in user | client | `GET /api/client/assistant/conversations/{id}/messages` | `merge` | Today returns every AI message of a client; history is read per conversation instead (#104, 3.9). | — |
| 104 | [`GET /api/messages/conversation/{conversationId}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/MessageController.java#L27) | any logged-in user · checks caller | client | `GET /api/client/assistant/conversations/{id}/messages` | `port` | Oldest first, `before` / `after` cursors like messaging (D-63). | [x] |
| 105 | [`POST /api/messages`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/MessageController.java#L33) | any logged-in user · checks caller | — (service method never called) | — | `drop` | Service method never called (old keyword-based pricing router). Messages are sent through #31. | — |

## 3.9 · pricing

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 111 | [`POST /api/pricing/evolution`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/PricingController.java#L21) | any logged-in user | admin, adminData | `GET /api/admin/pricing/evolution` (ADMIN, ADMIN_DATA) | `port` | Used only by admin and adminData dashboards. A **GET** now (it only reads, so ADMIN_DATA can call it under the `/api/admin` rule) with `yyyy-MM` months and prices in centimes; relays to the **n8n** pricing workflow (D-62, replaces D-7's Python API) in one call for the whole period. | [x] |
| 112 | [`GET /api/pricing/cities`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/PricingController.java#L28) | any logged-in user | admin, adminData | `GET /api/admin/pricing/cities (ADMIN, ADMIN_DATA)` | `port` | The legacy model's 29 cities, unchanged. | [x] |
| 113 | [`GET /api/pricing/categories`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/PricingController.java#L41) | any logged-in user | admin, adminData | `GET /api/admin/pricing/categories (ADMIN, ADMIN_DATA)` | `port` | Unchanged lists; `GET /api/admin/pricing/tiers` added (D-63). | [x] |

## 3.10 · admins

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 1 | [`GET /api/admins`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L54) | ADMIN | admin | `GET /api/admin/staff` (any staff role the caller may view, `?role=`) | `port` | Renamed: one endpoint for every staff level (D-64). | [x] |
| 2 | [`GET /api/admins/stats`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L60) | ADMIN, ADMIN_DATA | admin, adminData | `GET /api/admin/stats` (`STATS_VIEW`: ADMIN and above, ADMIN_DATA) | `port` | Used by admin and adminData dashboards. Counted in the database: accounts per role, marketplace, bookings per status, breakdowns (D-65). | [x] |
| 3 | [`GET /api/admins/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L79) | ADMIN | — (no caller) | — | `drop` | No caller. | — |
| 4 | [`POST /api/admins`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L85) | ADMIN | admin | `POST /api/admin/staff` | `port` | Also how ADMIN_DATA and SUPER_ADMIN accounts are created (`role` in body); SUPPORT at support-agents, DEVELOPER on the server only. | [x] |
| 5 | [`PUT /api/admins/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L91) | ADMIN | admin | `PUT /api/admin/staff/{id}` | `port` | Identity only; plus suspend / reactivate. | [x] |
| 6 | [`DELETE /api/admins/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminController.java#L97) | ADMIN | admin | `DELETE /api/admin/staff/{id}` | `port` | Closes and anonymises (D-38). | [x] |
| 7 | [`GET /api/admin-data`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminDataController.java#L24) | ADMIN_DATA | — (no caller) | — | `drop` | No caller. ADMIN_DATA accounts are managed through /api/admin/admins. | — |
| 8 | [`GET /api/admin-data/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminDataController.java#L30) | ADMIN_DATA | — (no caller) | — | `drop` | No caller. | — |
| 9 | [`POST /api/admin-data`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminDataController.java#L36) | ADMIN_DATA | — (no caller) | — | `drop` | No caller. | — |
| 10 | [`PUT /api/admin-data/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminDataController.java#L42) | ADMIN_DATA | — (no caller) | — | `drop` | No caller. | — |
| 11 | [`DELETE /api/admin-data/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/AdminDataController.java#L48) | ADMIN_DATA | — (no caller) | — | `drop` | No caller. | — |

## — · Dropped with their collection (hotels, event traces)

| # | Legacy endpoint | Access today | Used by | New endpoint(s) | Status | Notes | Ported |
|---|---|---|---|---|---|---|---|
| 56 | [`GET /api/evenements-trace/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/EvenementTraceController.java#L22) | any logged-in user | — (no caller) | — | `drop` | No caller; `event_traces` collection not created. | — |
| 57 | [`POST /api/evenements-trace`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/EvenementTraceController.java#L28) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |
| 86 | [`GET /api/hotels/{id}`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/HotelController.java#L22) | any logged-in user | — (no caller) | — | `drop` | No caller; `hotels` collection not created. | — |
| 87 | [`POST /api/hotels`](https://github.com/kalynux/MarocSphereIntellegent/blob/0c88cc0/backend/src/main/java/ma/marocsphere/controller/HotelController.java#L28) | any logged-in user | — (no caller) | — | `drop` | No caller. | — |

## New capabilities (no legacy endpoint)

These come from the owner decisions, not from the legacy code, so they have no row above. Their endpoints are designed in plan task **2.4** (ADR-002) and built in Step 3.

| Capability | Decision | Plan step |
|---|---|---|
| Product **sale** and **workshop** options on one product; draft → publish | D-17, D-24 | 3.3 ✅ |
| Product images stored on **Cloudflare R2** (keys, not URLs; type read from the bytes; at most 10), and **reordering** them (`PUT /api/artisan/products/{id}/images/order`) | ADR-001, D-52 | 3.3 ✅ |
| Marketplace **search and filters**: words in the name or description, category, sale or workshop, price range, sorts by date and price (the rating sort left with P2.8) | D-52 | 3.3 ✅ |
| Itinerary **creation and editing** by clients: days of stops at landmarks, experiences, artisans, guides, or notes; stops outlive their target | D-16, D-60 | 3.8 ✅ |
| Landmarks: public **map** markers (`/api/public/landmarks/map`), **zones** (`/zones`), one landmark (`/{id}`), `near` filter; fixed category codes; CSV import that **updates** and reports every wrong line | D-60, D-61 | 3.8 ✅ |
| AI assistant: every exchange **saved**, history from the database; replies may carry a **trip draft** the client saves as an itinerary (`generatedByAi`); the n8n webhook contract (`docs/n8n/N8N-CONTRACT.md`) | D-62, D-63 | 3.9 ✅ |
| Price predictions: `GET /api/admin/pricing/tiers`; the evolution as a `GET` for both admin roles, through an n8n workflow | D-62, D-63 | 3.9 ✅ |
| Experience editing + image management | D-19 | 3.4 ✅ (rows above) |
| An experience's **public page** (`GET /api/public/experiences/{id}`), marketplace **filters** (words, category, city ignoring accents, language, price) and sorts; experiences hidden while their guide is not listed | D-53 | 3.4 ✅ |
| Workshop **time slots** set by the artisan; client books inside a slot; artisan confirms | D-23 | 3.5 ✅ |
| **Availability** for experiences and guides' private tours too (weekly windows, blocked days); public **slots**; one session at a time per provider across all their offerings; card held at booking, charged when the provider accepts (fake provider until Stripe); jobs expire unpaid and unanswered bookings and complete past ones | D-54, D-55 | 3.5 ✅ |
| **Reviews** of artisans and guides only after a completed booking, one per client and provider (editable, deletable); the provider's rating recomputed from visible ones; `GET /api/client/reviews/to-write`; public artisan reviews `GET /api/public/artisans/{id}/reviews`; admin list, **hide / unhide** with a reason (`/api/admin/reviews`) | D-56, D-57 | 3.6 ✅ |
| `DELETE /api/account/platform-review` (own review of MarocSphere); edits go back to moderation | D-57 | 3.6 ✅ |
| **When to ask a client** for a review of MarocSphere: `GET /api/client/platform-review/prompt`, `POST /api/client/platform-review/prompt/later`; my review of one artisan or guide: `GET /api/client/reviews?targetType=&targetId=` | D-89 | P2.7 ✅ |
| **Reminders** (answer, ship, session), one invitation to review by mail, payouts prepared and failed; `provider.phone` on a client's confirmed booking; no new route | D-90 | P2.6 ✅ |
| **The money of a period** for staff, in total and per month: `GET /api/admin/stats/money` (`STATS_VIEW`); `capturedAt` on the payments staff read | D-91 | launch plan P3.3 |
| Favorites with their marketplace **cards** and an `available` flag; `GET /api/client/favorites/ids?itemType=` for the hearts; at most 500 | D-57 | 3.6 ✅ |
| Notifications as a stable **`kind` + `data`** (French fallback text), written when bookings move and on a first review | D-56, D-57 | 3.6 ✅ |
| **Artisans** in conversations with clients (`/api/artisan/conversations`); a provider starts one only with a client who booked them; unread counts per side; messages paged with `before` / `after` cursors for polling and history | D-58, D-59 | 3.7 ✅ |
| **Shared support inbox**: `QUEUE` / `MINE` / `CLOSED`, the first answer takes the conversation; support for artisans and guides as well as clients; `MESSAGE_RECEIVED` and `SUPPORT_CONVERSATION_CLOSED` notifications | D-58, D-59 | 3.7 ✅ |
| Support agents: admin `GET /api/admin/support-agents/{id}`, **suspend / reactivate** | D-59 | 3.7 ✅ |
| The provider's booking view carries `client.id`, to write to the client | D-59 | 3.7 ✅ |
| Client **orders**: place, list, cancel, track | D-17, D-22 | 3.5, after 3.11–3.13 (D-54) |
| **Cart** with several artisans, grouped per artisan (`/api/client/cart`), visitor cart merged at sign-in; the split into one order per artisan happens at checkout | D-22, D-66 | 3.11 ✅ |
| **Checkout and orders**: a quote per address (`/api/client/checkout/quote`), checkout into one order per artisan and one payment charged at once, the client's orders and cancel (`/api/client/orders`), staff list, cancel and refund (`/api/admin/orders`); order earnings on delivery | D-4, D-5, D-68 | 3.13 ✅ |
| **Payments**: Stripe, online only, for orders and bookings: Stripe provider over its REST API, signed webhook `/api/webhooks/stripe` (each event once), the fake running the same events; Stripe's fee recorded; admin `GET /api/admin/payments`; admin refund of a closed booking (`POST /api/admin/reservations/{id}/refund`) | D-20, D-67 | 3.12 ✅ bookings, 3.13 ✅ orders |
| **Earnings ledger and payouts** outside Stripe: an earning per charged booking (held 7 days, then released; refunds lower it or add an adjustment), bank account per artisan and guide (password to change it), payouts made by the team (`/api/admin/payouts`, prepared the 1st and 15th), the provider's `/earnings`, `/payouts`, `/payout-account` | D-31, D-46, D-67 | 3.12 ✅ |
| Prices shown in EUR / USD next to MAD (`GET /api/public/fx-rates`), display only | D-39, D-68 | 3.13 ✅ |
| **Shipping** through carrier partners (DHL, FedEx…), Morocco + international: `ShippingCarrier`, quote, label, pick-up, tracking job, `/api/admin/shipments` | D-21, D-68 | 3.13 ✅ with the fake carrier (DHL when its account exists) |
| **Cooperatives** managed by admins (`/api/admin/cooperatives` list, create, edit, merge) **and** created by an artisan at sign-up when theirs is missing | D-37 | 3.2 ✅ |
| Admin `DELETE` on clients, artisans, guides, DMCs **closes and anonymises** the account (keeps its records); hard delete only without history (deferred until there is history to check, D-51) | D-38 | 3.2 ✅ |
| **Login redirect** to the role's dashboard; session in an httpOnly cookie on `.marocsphere.com` | D-36, D-40 | 3.1 ✅ |
| `GET /api/account/me`: who is signed in (the frontends call it on load) | D-36, D-40 | 3.1 ✅ |
| `admin create-main` command: production's main admin account (a SUPER_ADMIN since 3.10) | D-33, D-64 | 3.1 ✅ |
| **Staff levels** DEVELOPER 0 · SUPER_ADMIN 1 · ADMIN 2 · SUPPORT 3 (+ ADMIN_DATA read only); downward-only management; `admin create-developer` (server only) | D-64 | 3.10 ✅ |
| **Permission matrix** per staff member (level defaults + grants − revocations, changed by a SUPER_ADMIN): `/api/admin/staff/{id}/permissions`, `GET /api/account/permissions`; every admin route names its permission (`docs/ADMIN-PERMISSIONS.md`) | D-64, D-65 | 3.10 ✅ |
| **Audit log** of every staff change (`GET /api/admin/audit`) | D-65 | 3.10 ✅ |
| Staff suspend / reactivate (`/api/admin/staff/{id}/suspend`, `/reactivate`); SUPPORT manages marketplace accounts by default | D-64 | 3.10 ✅ |
| Staff **see, hide and show again** products and experiences: `GET /api/admin/products` and `/api/admin/experiences` (list, one), `POST …/{id}/hide` (reason), `POST …/{id}/unhide` | D-80 | launch plan P1.9 |
| **Reports**: `POST /api/account/reports` (a client, artisan or guide reports an item); staff: `GET /api/admin/report-cases` (list, one), `GET …/{id}/messages` (the conversation of a reported message), `POST …/{id}/dismiss`, `/hide`, `/suspend` | D-94 | launch plan P3.4 |
| The **choices of the marketplace's filters**, with the number of results of each: `GET /api/public/experiences/filters`, `/api/public/guides/filters`, `/api/public/artisans/filters` | D-88 | launch plan P2.8 |
| The **pages search engines should know**, id and date of the last change, for the site's `sitemap.xml`: `GET /api/public/sitemap/{type}` | D-96 | launch plan P4.4 |
| The **commercial invoice** of a parcel sent abroad, for its artisan: `GET /api/artisan/orders/{id}/commercial-invoice` | D-97 | launch plan P2.2 |
| Remove the "undeliverable" mark of an address: `DELETE /api/admin/accounts/{id}/email-undeliverable` | D-79 | launch plan P1.1 |
| **Switch off** the mails about reviews or messages: `GET` and `PUT /api/account/email-preferences`, and from the link of a mail `POST /api/public/email-preferences/stop` | D-78 | launch plan P1.2 |
| **Confirmation of an address**: `POST /api/auth/email-verification/confirm` (the link), `POST /api/account/email-verification` (send again), `PUT /api/admin/accounts/{id}/email-verified` (by hand). Until then seven existing calls answer `403 EMAIL_NOT_VERIFIED` | D-84 | launch plan P1.4 |
| **Change of the email address**: `POST /api/account/email` (password, then a link to the new address), `GET` and `DELETE /api/account/email/change` (the one that waits), `POST /api/account/email/confirm` (the link, signed in) | D-86 | launch plan P1.5 |
| **Forgotten password**: `POST /api/auth/password-reset` (a link by mail, the same answer without an account), `POST /api/auth/password-reset/confirm` (the new password) | D-83 | launch plan P1.3 |
| **Errors of the apps**: `POST /api/public/error-reports` (sent on to the error service, nothing about the visitor) | D-85 | launch plan P1.13 |
| `PUT /api/account/me` (own identity, every role) and `PUT /api/account/password` (ends the other sessions) | D-51 | 3.2 ✅ |
| Admin **suspend / reactivate** of clients, artisans, guides (ends the sessions, hides from the marketplace) | D-51 | 3.2 ✅ |
| Client **delivery addresses** (`/api/client/addresses`, one default, at most 10) | ADR-002 D-5 | 3.2 ✅ |
| Guide **private tour** offer (`/api/guide/private-tour`: price per hour in MAD, hours, notice) | ADR-002 D-1 | 3.2 ✅ |
| Guide **certification** by an admin; only certified guides are listed | D-50 | 3.2 ✅ |

## Regenerating

The raw extraction (controller parsing, frontend call tracing) was done with scripts kept outside
the repo. If the legacy code changes before Step 3 starts, ask for the inventory to be
regenerated rather than editing counts by hand.
