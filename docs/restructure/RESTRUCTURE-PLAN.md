# MarocSphere — Restructuring Plan

> The single source of truth for restructuring MarocSphere so that its **code, database and
> deployment** follow the structure of the wi-mall workspace
> (a separate local workspace, not in this repo).
>
> Started: 2026-12-21 · Owner: kalynux · New repo: `github.com/kalynux/marocsphere-api` ·
> Legacy (reference only): `github.com/kalynux/MarocSphereIntellegent`
>
> This file and [`ENDPOINT-INVENTORY.md`](ENDPOINT-INVENTORY.md) live in
> `marocsphere-api/docs/restructure/` since 2026-12-22 (D-32). Before that they were in the
> legacy repo.

---

## How we use this file

1. **One task at a time.** A task is only `[x]` when its *Done when* line is true and verified,
   not when the code is written.
2. **Every working session ends with a line in the [Progress log](#progress-log)** — what was
   done, what was verified, what is next.
3. **Ambiguity stops the work.** If a task is unclear, contradicts a decision, or needs a
   choice, it goes to [Open questions](#open-questions) and gets answered *before* we continue.
   Nobody guesses.
4. **Decisions are written down** in the [Decisions register](#decisions-register) with a date.
   Changing a decision means a new dated entry, not editing the old one.
5. **The current production is a test environment** (D-8): nobody uses it, its data is
   disposable, and legacy code or endpoints that have no place in the new structure may be
   deleted. Still, change the Aiven database only through a task in this file, so we always
   know what was done to it.

Status legend: `[ ]` todo · `[~]` in progress · `[x]` done · `[-]` dropped (with a reason)

---

## Decisions register

| ID | Date | Decision |
|---|---|---|
| D-1 | 2026-12-21 | **Backend stays Spring Boot (Java)**, reorganized into wi-mall/jovi-mall-style modules (`api/`, `config/`, `core/`, `modules/<domain>/…`). |
| D-2 | 2026-12-21 | **Database moves from PostgreSQL (Aiven) to MongoDB**, single-member replica set `rs0` (like wi-mall), **self-hosted on the VPS**. Flyway is removed; replaced by a wi-mall-style ordered, ledgered, forward-only migration runner. |
| D-3 | 2026-12-21 | **Hosting moves from Cloudflare (Containers + Pages) to Dokploy on a new dedicated VPS.** Images built by GitHub Actions, pushed to GHCR, deployed by pressing Deploy. DNS stays at Cloudflare. |
| D-4 | 2026-12-21 | **Polyrepo, like wi-mall**: one backend repo + one repo per frontend audience (`landing`, `partner-dash`, `admin-dash`). |
| D-5 | 2026-12-21 | **Repos live under an account the owner controls** (`kalynux`). The previous developers' repo (`MouadBourquouquou/MarocSphereIntellegent`, 187 commits) is kept only as a read-only history reference. |
| D-6 | 2026-12-22 | This repo was re-initialised with a fresh history (`0c88cc0`) and is the **legacy system** we keep alive until cutover (Step 5). |
| D-7 | 2026-12-21 | Python AI services (chat assistant, price prediction) are **out of scope**; the API only relays to them by URL. |
| D-8 | 2026-12-22 | **The current production is a test environment.** No real users. All data can be re-provided; legacy code and endpoints not needed in the new structure may be deleted. Real users only arrive after the restructuring. |
| D-9 | 2026-12-22 | The authorization holes on the legacy API are **accepted until cutover** (answer to Q-2). Fixed by design in the new backend (Step 3). |
| D-10 | 2026-12-22 | **VPS is deferred** until the work is finished and ready to deploy (answer to Q-5). Until then everything is built and tested **locally with Docker Compose**. The VPS tasks moved from 0.5 to Step 5. |
| D-11 | 2026-12-22 | **No data import.** The existing Postgres data is exported once as a snapshot for reference only; the new MongoDB starts empty and is filled by a seed script (answer to Q-3 and the Step 2 question). |
| D-12 | 2026-12-22 | Old numeric-id URLs do **not** need to keep working (answer to Q-4). No `legacyId` field. |
| D-13 | 2026-12-22 | **We do not wait for the previous developers' `.env`.** We create our own (new secrets, new resources where needed). `.env.example` stays the contract. |
| D-14 | 2026-12-22 | **The legacy backend is not run locally.** Porting works from the code and [`ENDPOINT-INVENTORY.md`](ENDPOINT-INVENTORY.md) only (Q-7a). |
| D-15 | 2026-12-22 | **The old data is dropped entirely — no snapshot.** Supersedes the snapshot part of D-11; the new MongoDB starts empty + seed (Q-7b). |
| D-16 | 2026-12-22 | **Itineraries kept; creation gets built** (inventory D-a). |
| D-17 | 2026-12-22 | **Orders and reservations are two different things** (inventory D-b). *Order*: the client buys an artisanal product and has it **delivered**. *Reservation*: the client **goes to the artisan's workshop** to make the product with the artisan. Implementation design: Q-8. |
| D-18 | 2026-12-22 | **DMC role kept, minimal** (inventory D-c): DMCs are travel agencies offering routes and guides. For now the platform itself suggests routes and guides; DMCs only get admin CRUD and grow later. |
| D-19 | 2026-12-22 | **Guides can edit experiences and manage experience images**, like artisans do for products (inventory D-d). |
| D-20 | 2026-12-22 | **Payment is online only, with Stripe**, for orders and bookings (Q-8a). See Q-11 (Stripe availability for a Moroccan business) and Q-13 (when a booking that needs confirmation is charged). |
| D-21 | 2026-12-22 | **Delivery is done by carrier partners** (DHL, FedEx, …) through their APIs: the platform sends them the order details. **Morocco and international** (Q-8b). Integration details: Q-12. |
| D-22 | 2026-12-22 | **Cart holds products from several artisans; checkout splits it into one order per artisan**, like wi-mall (Q-8c). |
| D-23 | 2026-12-22 | **Workshop scheduling**: the artisan sets up time slots; the client books a date inside an available slot; **the artisan must confirm** the booking (Q-8d). |
| D-24 | 2026-12-22 | **Products have a draft → publish / unpublish workflow**: the artisan decides when a product goes live and can hide it later (Q-9). |
| D-25 | 2026-12-22 | API conventions (Q-10): **English resource names** (R-1); **marketplace browsable without login** — products, artisans, guides, experiences, landmarks under `/api/public` (R-2); **`/api/account`** prefix for what every role shares (R-3). |
| D-26 | 2026-12-22 | **The Stripe account is held by the owner's Hong Kong company** (Q-11). Hong Kong is a Stripe-supported country. How artisans in Morocco get paid from it is Q-14. |
| D-27 | 2026-12-22 | **Carrier integration** (Q-12): the platform creates each shipment through the carrier's API and receives tracking/status updates back (webhook or polling). **DHL first**; FedEx and others later behind the same `shipping` interface. |
| D-28 | 2026-12-22 | **Bookings that need artisan confirmation are paid by authorise-then-capture** (Q-13a): the card is authorised at booking and charged only when the artisan confirms; a rejection or no answer releases the authorisation. Authorisations expire after about 7 days, so an unconfirmed booking must be auto-cancelled before that (exact delay in 2.4). |
| D-29 | 2026-12-22 | **New local workspace** `marocsphere/` (`backend/`, `frontend/`, like wi-mall); legacy repo stays where it is as the reference. **`kalynux/marocsphere-api` is a public GitHub repo** created with `gh`. **Java 21** (LTS). |
| D-30 | 2026-12-22 | Step 1 technical choices (no owner input needed, can be vetoed): **Spring Boot 4.2.1**, **MongoDB 8.0**; JWT via Spring Security's resource server (HS256, our own secret), no Lombok (Java records). **No `toolbox` image**: migrations are Java classes compiled into `app.jar`, so the runtime image runs them (`docker compose run --rm api migrate up`). **No Actuator**: our own `/api/health/live` and `/ready`. R2 and AI settings are added with the modules that use them (3.3, 3.9), not in 1.5. |
| D-31 | 2026-12-22 | **Artisan and guide payouts** (Q-14): the platform collects every payment on its Stripe account (D-26) and pays artisans and guides their share outside Stripe Connect (method decided in 2.4). **Platform commission: 5 %**, set by the env variable `PLATFORM_COMMISSION_PERCENT` so it can change at launch. Each order or booking records the rate it was charged at, so a later change never rewrites past sales. |
| D-32 | 2026-12-22 | **Production compose and shared docs live in `marocsphere-api`** (Q-15 (b)): `deploy/` holds `docker-compose.prod.yml` + its README (like the frontends will); `docs/` holds this plan, the inventory, ADRs and the runbook. No separate workspace repo. |
| D-33 | 2026-12-22 | **Production starts empty except for the main admin account.** The seed (2.3) is for development and test only and refuses to run when `APP_ENV=production`. The main admin is created by a one-off command built with auth (3.1). |
| D-34 | 2026-12-22 | **Guide and experience bookings use the same flow as artisan workshops** (D-23, D-28): the guide sets time slots, the client books inside one, the guide confirms; the card is authorised at booking and charged on confirmation. |
| D-35 | 2026-12-22 | **Commerce is designed fresh, not ported.** Legacy reservations (`PRODUCT` / `EXPERIENCE` / `GUIDE` types) and orders give no shape to the new design; ADR-002 (2.4) starts from the decisions and from wi-mall's modules. No products or other data carry over (D-15). The legacy repo is left as it is: a read-only reference, with no further commits. |
| D-36 | 2026-12-22 | **One role per account** (Q-16). After login the user is sent to the dashboard of their role: CLIENT → `landing` client area, ARTISAN / GUIDE → `partner-dash`, ADMIN / ADMIN_DATA / SUPPORT → `admin-dash` (like wi-mall's `ROLE_SUBDOMAIN_MAP`). DMC has no dashboard yet (D-18): its login is refused with a clear error. |
| D-37 | 2026-12-22 | **Cooperatives** (Q-17 (c)): admins manage the list (`/api/admin/cooperatives` CRUD + merge duplicates), **and** an artisan who does not find theirs at sign-up types its name and it is created (deduplicated by normalised name). |
| D-38 | 2026-12-22 | **"Delete a user" closes and anonymises the account and keeps its records** (Q-18), like wi-mall ADR-A02: `status: CLOSED`, identifiers removed, orders / bookings / payouts / reviews kept. A hard delete only for an account with no history. |
| D-39 | 2026-12-22 | **Currency** (Q-19): prices are set and **charged in MAD**. Foreign visitors see an approximate EUR / USD amount next to it, for display only (rate source in ADR-002). |
| D-40 | 2026-12-22 | *Technical, can be vetoed.* **Login travels between the apps in an httpOnly cookie on the parent domain** (`.marocsphere.com`), like jovi-mall (`AUTH_COOKIE_DOMAIN`, `sameSite: lax`), instead of a token in `localStorage`. It is what makes D-36 work across `marocsphere.com` and the dashboard subdomains, and keeps the token away from page scripts. The API keeps accepting `Authorization: Bearer` (tests, tools). Built in 3.1. |
| D-41 | 2026-12-22 | **ADR-001 accepted** (owner sign-off), with Q-16…Q-18 answered as above. |
| D-42 | 2026-12-22 | **ADR-002 accepted** (owner sign-off). Still to check outside the code: that the Hong Kong Stripe account can charge in MAD (ADR-002, last row), before 3.12. |
| D-43 | 2026-12-22 | **Orders are charged at checkout, with no artisan acceptance** (Q-20 (a)). The artisan has `ORDER_SHIP_DAYS` (5) to ship, otherwise the order is cancelled and refunded. |
| D-44 | 2026-12-22 | **Cancellation policy** (Q-21): a client may cancel a confirmed booking with a full refund up to **48 h before the start**, and with no refund after. A provider cancellation is always a full refund. Orders: free cancellation until shipped. **No returns at launch**, except damaged or not received (support + admin refund). |
| D-45 | 2026-12-22 | **The platform absorbs Stripe's card fee and the currency-conversion fee** from its commission (Q-22 (a)). Every payment records the fees Stripe reports, so the choice can be revisited from real numbers. |
| D-46 | 2026-12-22 | **Payouts twice a month, on the 1st and the 15th**, by bank transfer: every `RELEASED` earning (Q-23). |
| D-47 | 2026-12-22 | *Technical, can be vetoed.* **The seed grows module by module**, like migrations: `java -jar app.jar seed [--dry-run]`, one `SeedSet` per module, fixed `5eed…` ids, insert-if-absent (a re-run changes nothing and never overwrites an edit), refused when `APP_ENV=production` (D-33). Every seeded account logs in with **`SEED_PASSWORD`** (required, ≥ 12 characters), never a password written in the public repo, because the `:test` image may run on a reachable server. Accounts, cooperatives and landmarks are seeded now; products, experiences and availability come with 3.3 / 3.4 / 3.5, written against their real models. Reference fields are stored as ObjectId (ADR-001 D-1, clarified). |
| D-48 | 2026-12-22 | **D-40 and D-47 confirmed by the owner.** |
| D-49 | 2026-12-22 | **Stripe, DHL and the accountant are deferred; everything is built against fakes that can be swapped for the real thing** (owner). Payments go through a `PaymentProvider` interface and shipping through `ShippingCarrier` (ADR-002). Each has a **fake** implementation, chosen by env (`PAYMENT_PROVIDER=fake`, `SHIPPING_CARRIER=fake`), whose outcome is set by env for testing (`FAKE_PAYMENT_RESULT=succeeded · requires_action · failed · canceled…`, mirroring Stripe's PaymentIntent statuses; the same for fake tracking). The real `stripe` / `dhl` implementations are plugged in later with no change elsewhere. **A fake refuses to start when `APP_ENV=production`**, so production can never mark an order paid without a charge. Invoicing / tax waits for the accountant. The checks "MAD on the HK Stripe account" and "which entity holds the DHL account" wait for that time too. |
| D-50 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.1 choices.** One session cookie `ms_session` (httpOnly, `Secure`, `SameSite=Lax`, parent domain) holding the access token, valid `JWT_TTL` (24 h); **no refresh token yet** (jovi-mall has one; add it if 24 h proves short). The token is never in a response body. **Sign-up signs the user in** (the legacy app did not), so the frontend goes straight to the dashboard. Every authenticated request also checks the account (exists, `ENABLED`, password unchanged since the token), so suspending or closing an account ends its sessions at once. A new guide starts `PENDING` and not bookable until certified (3.2). The main admin is created by `admin create-main --email …` with the password in `MAIN_ADMIN_PASSWORD` (≥ 12), and does nothing once any ADMIN exists. `CORS_ALLOWED_ORIGINS` may not contain `*`. No login rate limit yet (to add before launch, with the other abuse limits). |
| D-51 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.2 choices.** Every role changes its own identity with `PUT /api/account/me` (replaces the planned `PUT /api/client/me`) and its password with `PUT /api/account/password`, which ends the other sessions. **Accounts an admin creates get an initial password chosen by the admin**, changed by the person afterwards (no invitation email until there is email sending); DMC accounts have none. Suspend / reactivate are their own admin endpoints; admin `DELETE` always closes and anonymises (D-38), a hard delete waits until there is history to check. Admin lists hide closed accounts unless `status=CLOSED`, and ADMIN_DATA only reads (`GET`; any other method on `/api/admin/**` is ADMIN). The marketplace lists only enabled accounts, through `accountEnabled` copied onto artisans and guides (migration 0003), and only **certified + available** guides; a guide who changes their licence goes back to `PENDING`. Paging is `page` + `limit` (ADR-001 D-5 said `size`). New: client addresses (ADR-002 D-5), the guide private tour (ADR-002 D-1), cooperative admin with merge (D-37). Rows moved to the module they depend on: #78 → 3.4, #79 → 3.6, #163 / #164 → 3.3. |
| D-52 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.3 choices.** **Images:** `STORAGE_PROVIDER=local` (development, served by `/api/public/files/…`) or `r2` (Cloudflare R2 through the S3 API); production refuses local storage and an `http://` image address. Documents keep the key (`products/<id>/<uuid>.<ext>`), never the URL; a replaced image gets a new key, so URLs are cached for a year. At most **10 images** (ADR-001; the legacy frontend allowed 3), JPEG / PNG / WebP up to 10 MB, the type read from the bytes. New `PUT …/images/order`. **No image is required to publish.** **Products:** a fixed category list (the legacy frontend's 13); an option switched on must be complete (sale: price, stock, weight, box size; workshop: price per person, duration, participants, meeting address in Morocco, notice default 24 h); publishing needs at least one option on, and a published product cannot be edited into one that has none (unpublish first). The public view of a workshop shows the city only. `artisanEnabled` is copied onto products (event `AccountEnabledChanged` from `UserService`), so a suspended artisan's products leave the marketplace at once. Optimistic locking (`version`): two simultaneous edits → `409 CONFLICT`. Text search: a Mongo text index with no language (names are French, Arabic, English), name weighted 3. **Sustainability:** the legacy formulas, unchanged except transport `INTERNATIONAL` (legacy's unreachable `IMPORTED` case, multiplier 1.8); the artisan's totals are **computed when read**, not stored (ADR-001 said stored); the public totals count published products, the artisan's dashboard counts every product not deleted. Inventory #161, #162, #165 stay dropped. |
| D-53 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.4 choices.** **Visibility:** a guide's experiences are public only while the guide is **listed** (certified + available + account enabled, the guide marketplace's rule from D-51), through `guideListed` copied onto experiences and kept in step by a new `GuideListingChanged` event that `GuideService` publishes after suspend, reactivate, close, certification and the guide's own `available` switch. A guide who is not certified may still create and publish; `onMarketplace` in their own view says whether visitors see it. **Drafts:** only `title` + `category` are needed to save; publishing needs city, meeting point, duration (15–720 min, a session fits in a day), participants (1–50) and price per person; a published experience cannot be edited into an unpublishable one. **Toggle → routes:** legacy `PATCH …/toggle-status` (inventory #64) becomes `POST …/publish` and `/unpublish`, like products. **Public page:** `GET /api/public/experiences/{id}` is added back (inventory #61 was dropped), since bookings start from it. **Meeting point** is shown publicly (free text, as in the legacy marketplace), unlike a workshop's full address. **Categories:** the legacy form's six + `OTHER`. **City filter** ignores case and accents (`cityKey` = `NameKey`). **Images:** product and experience images share one implementation (`core/images/ImageGallery`, `GalleryImage`), with the same rules and new replace + reorder routes for experiences. Optimistic locking (`version`) as on products. |
| D-54 | 2026-12-22 | **Step 3.5 is bookings now, orders later; a provider gives one session at a time.** (Owner, when 3.5 started.) **Scope:** workshop, experience and private-tour bookings are built now, on the fake payment provider (D-49) and the expiry / completion jobs; orders (inventory #45, #47) wait until the cart, payments and shipping exist (3.11–3.13), so 3.5 stays partly open. **Overlaps:** any active booking makes the artisan or guide busy at that time on **all** their offerings (a guide booked for an experience cannot be booked for a private tour at the same hour); two bookings made at the same moment can never both succeed. Only clients sharing one session of one offering sit side by side, up to its capacity. |
| D-55 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.5 choices.** **Availability:** one rule per offering (workshop, experience, private tour), weekly windows on a quarter-hour grid plus blocked whole days, in `Africa/Casablanca`, replaced whole by `PUT`; a window must fit one session and not overlap another the same day; no rule or an empty week means nothing to book. **Slots:** a window is cut into consecutive sessions from its start; a private tour starts on the hour or half hour, lasts its min–max hours and fits inside one window (one booking at a time; `participants` only tells the guide the group size). Bookable from `max(notice, 3 h)` ahead (the provider must answer 2 h before the start) up to 90 days; slots asked for at most 31 days at once. **One session at a time** (D-54): every booking runs in a MongoDB transaction that first writes the provider's document in `provider_locks`, so two bookings of one provider conflict and the loser retries (up to 8 times) and sees the winner; seats are counted from the active bookings. This replaces ADR-002's `slot_occupancy` counter, which only covered one slot of one offering. An unpaid booking stops holding its time as soon as `paymentDueBy` passes, before the job expires it. **Payments** (part of 3.12 pulled forward, bookings only): a `PaymentProvider` interface with the fake (D-49): the client "pays" with `POST /api/public/fake-payments/confirm {clientSecret, result?}`; `PAYMENT_PROVIDER=fake` is **refused in production**, so production cannot start until Stripe is plugged in (3.12). Payments keep `provider` + `providerIntentId` (not `stripePaymentIntentId`). A declined card ends the booking (the client books again); paying after the payment time releases the card at once. **Money and status (ADR-002 D-3, D-44):** card held at booking, charged when the provider accepts; `confirmBy` = the earliest of payment + `BOOKING_CONFIRM_HOURS`, the hold's end − 12 h, the start − 2 h; reject (reason required) releases; the client may cancel until the start: nothing is charged before acceptance, a confirmed booking is refunded in full at least `BOOKING_FREE_CANCEL_HOURS` before the start and not at all after; a provider's cancel (reason required, confirmed bookings) and an admin's cancel (any active booking, reason required) always refund in full. **Admin `DELETE` (#129) becomes `POST …/cancel`**: bookings and payments stay on record. Completed / no-show after the end; a job completes confirmed bookings `BOOKING_AUTO_COMPLETE_HOURS` after the end. Each move is saved first (optimistic lock), then the payment provider is called, and the move is undone if that call fails. **Privacy:** the client sees the workshop's address, and the provider the client's phone, only once confirmed. **Reference** `MS-B-` + 6 characters without look-alikes (0/O, 1/I/L, U). **Commission:** each booking records the `PLATFORM_COMMISSION_PERCENT` it was made at. An experience's `bookingsCount` counts completed bookings. **Time zone:** local times go through `ZoneId.of("Africa/Casablanca")` and the Java runtime's time zone data, never a fixed offset (that data has Morocco at UTC+0 from September 2026; an older runtime still says UTC+1, so the image must keep a current JDK). **Jobs:** ShedLock on MongoDB (`shedlock` collection), only in the HTTP API and when `JOBS_ENABLED`; unpaid and unanswered bookings every 5 min, completion hourly. New variables: `BOOKING_PAYMENT_MINUTES` (30), `BOOKING_CONFIRM_HOURS` (48), `BOOKING_AUTO_COMPLETE_HOURS` (48), `BOOKING_FREE_CANCEL_HOURS` (48), `PAYMENT_PROVIDER` (fake), `FAKE_PAYMENT_RESULT` (succeeded), `JOBS_ENABLED` (true). |
| D-56 | 2026-12-22 | **Step 3.6: verified reviews of providers, one each; notifications as codes.** (Owner, when 3.6 started.) **Who reviews:** only a client whose booking with that artisan or guide is `COMPLETED` (a no-show or a cancellation does not count); delivered orders will qualify too (3.12–3.13). **What is reviewed:** one review per client per artisan or guide, which the client can edit; only artisans' and guides' ratings move: **experiences and products keep no rating**. **Notifications:** each stores a stable `kind` and its `data`, which the frontends translate; a French `title` and `message` are stored as a fallback. |
| D-57 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.6 choices.** **Reviews:** writing again replaces the review (same id, `200`); the client can delete theirs; `rating` 1–5, `comment` optional (≤ 2000). The provider's `ratingAverage` (one decimal) / `ratingCount` are recomputed from the visible reviews after each change; artisans and guides now carry `version` (migration 0007 backfills it), so a profile edit and a rating update never undo each other. Authors show as "first name + initial" (null once the account is closed; the review stays, D-38). Admins **hide** a review with a reason (it stops counting; its author sees why) and can show it again (new capability, replaces a delete); editing does not unhide. Public review lists answer `404` while the artisan is suspended or the guide unlisted. `GET /api/client/reviews/to-write` lists who the client can review. **Platform reviews:** one per client, artisan or guide; every write goes back to `PENDING`; approve / reject (optional reason) / delete and the list are ADMIN only; deleted when the account closes. **Favorites:** products, experiences, artisans, guides; only what is on the marketplace can be added (`404` otherwise); adding twice is harmless (`200`); a favorite stays when its item leaves the marketplace and shows `available: false`; at most 500; no notification to the item's owner (the legacy one is dropped); deleted when the account closes. **Notifications:** written by a listener on booking moves (after the payment provider agreed) and on a first review; a failure is logged, never undoes the move. Who hears what is in `api-doc/notifications`; an unpaid booking that ends and a no-show tell no one. No push or e-mail yet (poll `unread-count`); deleted when the account closes. |
| D-58 | 2026-12-22 | **Step 3.7: clients write to artisans and guides; one shared support inbox.** (Owner, when 3.7 started.) **Who talks:** clients with **guides and artisans** (the legacy app had guides only). **Who starts:** a client may write to any artisan or guide on the marketplace; an artisan or guide may write first only to a client who booked them, and otherwise answers. **Support:** a shared inbox: every agent sees the open requests nobody took, the **first agent to answer takes the conversation** and only they continue it. |
| D-59 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.7 choices.** **Conversations:** type `DIRECT` (one per client and provider, kept for good; ADR-001 said `CLIENT_GUIDE`) or `SUPPORT` (at most one open per user, enforced by a partial unique index; closed by an agent, the user then opens a new one). `POST` finds or starts (`201` / `200`), nothing is sent until the first message; an existing conversation reopens even when the provider left the marketplace. "Booked" for a provider means any reservation of theirs, whatever became of it; the provider's booking view now carries `client.id` for this. Unread counts are kept **per side** on the conversation; reading the messages (`GET …/messages`) or writing marks my side read. **Messages:** 1–4000 characters; pages always oldest first, `after` a message id to poll, `before` to scroll back (default 50, max 100); no WebSocket, as in the legacy app. No sender-name copy: names are read from the accounts, so closing one hides it (D-38). Writing to a closed account answers `409 ACCOUNT_CLOSED`; a suspended one still receives. **Notifications:** `MESSAGE_RECEIVED` only when the recipient had nothing unread in that conversation (a burst notifies once); nobody is notified of a request in the queue; `SUPPORT_CONVERSATION_CLOSED` to the requester. **Support:** only clients, artisans and guides ask (other roles `403`); agents see `QUEUE`, `MINE`, `CLOSED`; any agent may read any conversation, but a read marks it read only for its owner or while nobody has it; any agent may close one nobody took (spam); a suspended or closed agent's open conversations go back to the queue; a requester who closes their account has their open one closed. No list of a user's past support conversations (legacy #167 stays dropped). **Agents admin:** `/api/admin/support-agents` follows the shared admin shape, plus `GET /{id}` and suspend / reactivate (new capabilities). |
| D-60 | 2026-12-22 | **Step 3.8: itineraries built by the client; landmarks with fixed categories.** (Owner, when 3.8 started.) **Itineraries:** a full builder: the client creates, edits (days and stops, reordered), renames and deletes; the assistant (3.9) saves its own through the same model, marked `generatedByAi`. **Stops** point at a landmark, an experience, an artisan or a guide, or are a free note. **Landmark categories** are fixed codes the frontends translate; the CSV import refuses others. **CSV re-import:** a row with the same name and zone **updates** the landmark. |
| D-61 | 2026-12-22 | *Technical, can be vetoed.* **Step 3.8 choices.** **Landmarks:** public under `/api/public/landmarks` (list with `q`, `category`, `zone` ignoring accents, `unesco`, `near` + `radiusKm`; sorts `name` / `newest`, relevance with `q`), plus `/map` (unpaged markers, at most 2000, for the client map that loaded everything), `/zones` (the zone filter) and `/{id}` (legacy #102 had no caller; the map and itinerary stops open it). Admin `GET /{id}` too (legacy #96 had no caller). Name + zone unique ignoring case and accents (`409 LANDMARK_EXISTS`); `PUT` replaces every field (legacy patched); `DELETE` removes it, itineraries keep the stop. `entryFee` in centimes; `priceCategory` `FREE` / `LOW` (≤ 100 MAD) / `MEDIUM` (≤ 300) / `HIGH` is worked out from the fee, no longer typed. **CSV import:** the legacy columns (`entry_price_mad` in MAD, `price_category` ignored); RFC 4180 quoting, BOM, `;` with decimal commas; an update keeps the values of the optional columns the file leaves out (an empty cell clears); all or nothing in one transaction, every wrong line listed (`400 LANDMARK_IMPORT_INVALID`, `details.lines`); at most 5000 rows and 10 MB; the answer counts created / updated / unchanged. **Itineraries:** the whole itinerary on each save (`PUT`), up to 30 days of 20 stops, 100 itineraries per client; a new linked stop must exist (landmark) or be on the marketplace, a saved one stays and reads `available: false` once its target is gone; a linked stop shows its target's current name, the saved one only once the target is gone; available landmark stops carry their coordinates; `startDate` optional, day dates follow from it. Deleted when the client's account closes. |

---

## Open questions

Answer these before the task that needs them starts.

| ID | Needed by | Question | Answer |
|---|---|---|---|
| Q-1 | 0.3, Step 2 | Access to the **Cloudflare account** (Worker, Pages, R2 `marocsphere-images`, DNS for `marocsphere.com`) and to **Aiven**? | **Yes**, owner has access. (2026-12-22) |
| Q-2 | 0.3.e | Patch the legacy authorization holes now, or accept the risk until cutover? | **Accept until cutover** → D-9. (2026-12-22) |
| Q-3 | 0.3.f | Has migration V7 already run on production? | **Irrelevant**: all production data can be re-provided → D-8, D-11. (2026-12-22) |
| Q-4 | Step 5 | Must old numeric-id URLs keep working? | **No** → D-12. (2026-12-22) |
| Q-5 | Step 5 | VPS provider and size? | **Deferred** until deployment → D-10. (2026-12-22) |
| Q-6 | Step 2 | What happens to the existing Postgres data? | **Export a snapshot only**, start Mongo empty + seed → D-11. (2026-12-22) |
| Q-7 | 0.3.c, 0.3.d, 0.6, 2.2 | Run the legacy backend locally? Keep a snapshot of the old data? | (a) **Skip it**, work from code + inventory → D-14. (b) **Drop the old data entirely** → D-15. (2026-12-22) |
| Q-8 | 3.3, 3.5 | Order vs. reservation design: payment, delivery, cart scope, workshop scheduling. | Stripe online only · carrier partners, Morocco + international · multi-artisan cart split per artisan · artisan slots + client books + artisan confirms → D-20…D-23. (2026-12-22) |
| Q-9 | 3.3 | Keep the draft → publish/unpublish workflow, or no drafts? | **Keep the workflow** → D-24. (2026-12-22) |
| Q-10 | 0.4.c | Conventions R-1, R-2, R-3. | **All OK**; marketplace browsable without login → D-25. (2026-12-22) |
| Q-11 | 3.12 (start early) | **Stripe and Morocco.** Stripe does not appear to offer accounts to businesses registered in Morocco (the usual route is a company registered in a supported country, e.g. US or UK). Paying artisans out (Stripe Connect) has the same question. Which legal entity will hold the Stripe account, and can it pay out to Moroccan artisans? *To verify on stripe.com/global — legal/business lead time, not code.* | **Hong Kong company** → D-26. (2026-12-22) |
| Q-12 | 3.13 | **Carrier integration.** Reading of D-21: the platform creates the shipment through each carrier's API (DHL, FedEx…) and receives tracking/status updates back (webhook or polling) — "we will expose API" = the endpoints carriers call back. Correct? Which carrier first? | **Correct; DHL first** → D-27. (2026-12-22) |
| Q-13 | 3.5, 3.12 | **When is a booking charged**, since the artisan must confirm it (D-23)? (a) Card authorised at booking, charged only when the artisan confirms (Stripe manual capture; an authorisation expires after about 7 days), or (b) charged at booking, refunded if the artisan rejects. Same question for orders if the artisan must accept them. | **(a) authorise, capture on confirmation** → D-28. Whether orders also need artisan acceptance is settled in 2.4. (2026-12-22) |
| Q-14 | 2.4, 3.12 | **Artisan payouts.** With the Stripe account in Hong Kong (D-26), how is each artisan in Morocco paid: Stripe Connect payouts to Moroccan bank accounts (to verify — Morocco may not be a supported payout country), or the platform collects everything and pays artisans another way (bank transfer, a payout provider)? Platform commission per sale? | **The platform collects everything and pays artisans another way; commission 5 %, in an env variable** → D-31. (2026-12-22) |
| Q-15 | 1.10 | **Where do the production compose file and the shared docs (this plan, runbook, ADRs) live?** wi-mall uses a separate workspace repo (`kalynux/backend`) next to the service repos. With a single backend service, the alternative is a `deploy/` folder inside `marocsphere-api`, like the frontends will have. | **(b) `deploy/` inside `marocsphere-api`** → D-32. (2026-12-22) |
| Q-16 | 2.1, 3.1 | **One role per account?** Someone who is both artisan and guide would need two accounts. The alternative is several roles per account (jovi-mall), with a role switcher. *Recommended: one role for now* ([ADR-001](../ADR-001-MONGO-DATA-MODEL.md)). | **One role per account**; after login the user lands on their own dashboard → D-36, D-40. (2026-12-22) |
| Q-17 | 2.1, 3.2 | **Who creates cooperatives?** Sign-up searches them, but no create endpoint survived and production starts empty. (a) admin CRUD, (b) artisan creates at sign-up, (c) both. *Recommended: (c).* | **(c) both** → D-37. (2026-12-22) |
| Q-18 | 2.1, 3.2 | **What does an admin "delete user" do** once orders, bookings and payouts exist? *Recommended: close + anonymise, keep the records (like wi-mall ADR-A02); hard delete only with no history.* | **Close + anonymise, keep the records, like wi-mall** → D-38. (2026-12-22) |
| Q-19 | 2.4, 3.3 | **Currency** prices are set and charged in: MAD, MAD + displayed conversions, or EUR/USD? Every amount already stores its `currency`. *Recommended: MAD, if the HK Stripe account can charge MAD (verify in 2.4).* | **MAD; shown in EUR/USD to foreign visitors** → D-39. (2026-12-22) |
| Q-20 | 2.4, 3.5 | **Must the artisan accept an order before it is charged?** (a) no: charged at checkout, 5 days to ship or refunded; (b) yes: authorise, capture on acceptance. *Recommended: (a)* ([ADR-002](../ADR-002-COMMERCE-FLOWS.md)). | **(a)** charged at checkout, 5 days to ship → D-43. (2026-12-22) |
| Q-21 | 2.4, 3.5 | **Cancellation / refund policy** for confirmed bookings and for orders. *Recommended: bookings, full refund up to 48 h before; orders, free cancel until shipped, no returns at launch except damaged / not received (support + admin refund).* | **As recommended** → D-44. (2026-12-22) |
| Q-22 | 2.4, 3.12 | **Who pays Stripe's card fee and the MAD→HKD conversion fee** (together possibly 4–6 %, close to the 5 % commission)? (a) platform, (b) deducted from the artisan's share, (c) a client service fee. *Recommended: (a) for now, fees recorded per payment, decide with real numbers.* | **(a) platform absorbs, fees recorded per payment** → D-45. (2026-12-22) |
| Q-23 | 2.4, 3.12 | **Payout rhythm** after the 7-day hold. *Recommended: twice a month (1st and 15th), by bank transfer.* | **Twice a month, 1st and 15th** → D-46. (2026-12-22) |

---

## Target shape (reference)

```
marocsphere/                         ← local workspace folder (like wi-mall/)
├── backend/
│   └── marocsphere-api/             ← repo · Spring Boot + MongoDB
│       ├── deploy/                  ← docker-compose.prod.yml (api · mongo rs0) + README (D-32)
│       └── docs/                    ← restructure/ (this plan, inventory) · ADR-*.md · RUNBOOK.md
└── frontend/
    ├── landing/                     ← repo · Angular SSR · public site, blog, login/sign-up, client area
    ├── partner-dash/                ← repo · Angular static · artisans + guides (like vendor-dash)
    ├── admin-dash/                  ← repo · Angular static · ADMIN, ADMIN_DATA, SUPPORT
    └── DEPLOY-FRONTENDS.md
```

Backend package layout:

```
ma/marocsphere/
├── api/        SecurityConfig · JwtFilter · RequestIdFilter · GlobalExceptionHandler · HealthController
├── config/     typed @ConfigurationProperties (Jwt, R2, Ai, Cors) + fail-fast env validation
├── core/       errors/ · responses/ · auth/ · database/ (MigrationRunner) · storage/ (R2)
└── modules/<domain>/  controllers/ services/ repositories/ models/ dto/ validators/ config/
```

API routes are grouped by audience: `/api/public`, `/api/auth`, `/api/client`, `/api/artisan`,
`/api/guide`, `/api/admin`, `/api/support`. The role check sits once on the controller class;
"my own data" comes from the token (`/me`), never from an `{id}` in the URL.

Spring ↔ wi-mall dictionary:

| wi-mall (Express) | MarocSphere (Spring) |
|---|---|
| `routes.ts` + `requireRole([...])` | `@RequestMapping("/api/client")` + `@PreAuthorize("hasRole('CLIENT')")` on the class |
| zod schema `.parse(req.body)` | DTO `record` + `@Valid` / `@NotBlank` / `@Email` |
| `asyncHandler` + error middleware | `@RestControllerAdvice` → `{success:false, requestId, error:{code,message}}` |
| `responses.ts` `{success, data, meta}` | `ApiResponse<T>` |
| mongoose `*.model.ts` | `@Document` class in `models/` |
| `*.repository.ts` | `interface XRepository extends MongoRepository<X, String>` |
| `npm run migrate:up` + `schema_migrations` | `java -jar app.jar migrate` + `schema_migrations` collection |

---

## Step 0 — Safety and groundwork

| | Task | Status |
|---|---|---|
| 0.1 | Take control of the code: fresh git history, pushed to `kalynux/MarocSphereIntellegent`. | [x] 2026-12-22 |
| 0.2 | Repos under an account we control; old repo kept as read-only reference. | [x] 2026-12-22 |
| 0.3 | Stabilise the legacy system (feature freeze + blocking fixes) — see below. | [x] 2026-12-22 |
| 0.4 | Endpoint inventory (`docs/restructure/ENDPOINT-INVENTORY.md`). | [x] 2026-12-22 |
| 0.5 | ~~New VPS + Dokploy~~ — moved to Step 5 (D-10). | [-] |
| 0.6 | ~~Receive / create a `.env` for the legacy system~~ — dropped: legacy is not run (D-14). The new backend's `.env` is created in **1.5**. | [-] |

### 0.3 — Stabilise the legacy system

Rule from now on: **no new features on the legacy system.** The legacy code is kept compiling and
runnable only because it is the reference we port from, and its frontend code is carried into
the new repos in Step 4.

- [x] **0.3.a** Local toolchain: install Node **≥ 22.22.3 or 24 LTS** (machine had 22.18; Angular 22 refuses to run). 2026-12-22
  *Done when:* `node -v` satisfies Angular and `npx ng version` runs in `frontend/`. ✅ Node 26.15.1, Angular CLI 22.0.6.
  *Note:* Docker Desktop was not running on 2026-12-22 — start it before the first task that runs containers.
- [x] **0.3.b** Fix the 4 frontend TypeScript build errors. 2026-12-22
  - `marketplace.ts:180` — API returns `PagedResponse<Produit>`; now reads `page.content`.
  - `services/marketplace.service.ts` (3 errors) — file was imported nowhere (dead mock data); **deleted** (D-8).
  *Done when:* `npm run build` in `frontend/` exits 0. ✅ Verified with Node 24 (0 errors; warnings only: CSS budgets, 2 unused imports, CommonJS libs — left for Step 4).
  *Known limitation:* the client marketplace loads only the **first 20 products** (backend default page size). Proper pagination comes with the new API (Step 3.3) and the new `landing` app (Step 4.1).
- [-] **0.3.c** ~~Fix the local port mismatch (8080/8081)~~ — dropped: legacy is not run locally (D-14).
- [-] **0.3.d** ~~Run the legacy backend locally~~ — dropped (D-14).
- [-] **0.3.e** ~~Patch the legacy authorization holes~~ — dropped, risk accepted until cutover (D-9).
- [-] **0.3.f** ~~Record whether V7 ran on production~~ — dropped, data is disposable (D-8).
- [x] **0.3.g** Access to Cloudflare and Aiven confirmed by the owner (Q-1). 2026-12-22

### 0.4 — Endpoint inventory

The checklist for Step 3. **169 endpoints across 33 controllers.**

- [x] **0.4.a** Generate [`ENDPOINT-INVENTORY.md`](ENDPOINT-INVENTORY.md): one row per endpoint — method, current path (linked to source), current access rule, dashboard that calls it, target module, **new path**, status (`port` / `split` / `merge` / `decide` / `drop`). 2026-12-22
  Result: 169 rows — 108 port · 8 split · 7 merge · 11 decide · 35 drop → about 134 endpoints in the new API.
- [x] **0.4.b** Every endpoint without a caller marked `drop`, except unused-but-intended features, marked `decide`. 2026-12-22
- [x] **0.4.c** Owner review: answer **D-a…D-e** (itineraries, orders, DMC, experience editing/images, product publish) and confirm **R-1…R-3** (English names, public marketplace data, `/api/account` prefix) in the inventory. 2026-12-22
  All answered (→ D-16…D-19, D-24, D-25). ✅ 0 `decide` rows left: 119 port · 8 split · 7 merge · 35 drop.
  *Done when:* every row has a target module, a new path and a status, no `decide` row is left, and the owner has signed off.

---

## Step 1 — Backend skeleton (new repo `marocsphere-api`, no business code)

- [x] **1.1** Repo `kalynux/marocsphere-api` created (public, D-29) in `marocsphere/backend/marocsphere-api`; Spring Boot 4.2.1, **Java 21**, Spring Data MongoDB, Spring Security (+ OAuth2 resource server for JWT). No JPA, no Flyway, no Actuator (D-30). 2026-12-22
- [x] **1.2** `core/responses`: `ApiResponse<T>`, `PageMeta` — success envelope `{success, data, meta?, message?}`. 2026-12-22
- [x] **1.3** `core/errors`: `ErrorCode` registry, `AppException`, `ApiError`; `api/GlobalExceptionHandler` + `ErrorEnvelopeController` → `{success:false, requestId, error:{code, message, statusCode, details?}}`. 2026-12-22
- [x] **1.4** `api/` security: JWT (HS256) issue + verify, token blacklist (TTL index), route-prefix role rules + `@EnableMethodSecurity`, 401/403 in the envelope with precise codes (missing / invalid / expired / revoked / forbidden), CORS from config, `RequestIdFilter`. Public routes ignore a stale token. 2026-12-22
- [x] **1.5** `config/`: typed `@Validated` properties (App, Jwt, Cors, Commerce) — the app refuses to start and names the missing variable. `.env.example` is the contract; **our own local `.env`** created with a new random JWT secret (git-ignored). 2026-12-22
  Added 2026-12-22: `PLATFORM_COMMISSION_PERCENT` (required, 0–100, in percent; D-31), with fail-fast tests.
- [x] **1.6** `core/database/MigrationRunner` + `MigrationCli`: `java -jar app.jar migrate status | up [--dry-run]`; ordered by id, append-only `schema_migrations` ledger (checksum, environment, who, duration, outcome), forward-only, stops at first failure. First migration `0001-token-blacklist-indexes`. 2026-12-22
- [x] **1.7** Health: `/api/health/live` (touches nothing) and `/api/health/ready` (pings Mongo, 503 in ≤ 5 s when down). 2026-12-22
- [x] **1.8** Dockerfile: `builder` + `runtime` (JRE 21, non-root, HEALTHCHECK on `/live`, exec-form entrypoint). No `toolbox` target (D-30). 2026-12-22
- [x] **1.9** `.github/workflows/ci.yml` (`mvnw verify` + image build) and `release.yml` (`main` → `:test`, `production` → `:production` + `:latest`, always `:sha-xxxxxxx`, GHCR). 2026-12-22
  ✅ First push (`d09af60`): CI green; Release green and `ghcr.io/kalynux/marocsphere-api:test` published. The first Release run failed because a Maven download from Maven Central failed once; a plain re-run passed. Re-run once before debugging if it happens again.
- [x] **1.10** `deploy/docker-compose.prod.yml` (D-32): api + mongo 8.0 `rs0` + init, Traefik labels (HTTPS, HTTP→HTTPS, depooling on `/live`), memory caps for compose and Swarm, log rotation, Mongo bound to `BIND_ADDR`, env file at Dokploy's `../files/api/.env`. `deploy/README.md`: config split, first deploy, release, rollback, verify. 2026-12-22
  ✅ `docker compose config` passes in the Dokploy layout and fails clearly on a missing `GHCR_OWNER` / `API_HOST`. Not yet run on a real host: that happens at Step 5 (D-10).
- [x] **1.11** `docker-compose.dev.yml`: mongo 8.0 `rs0` + init + api, ports on 127.0.0.1 only. 2026-12-22
- [x] **1.12** `CLAUDE.md` + `README.md` for the repo. 2026-12-22
  *Done when:* CI is green, the image builds, and with `docker compose -f docker-compose.dev.yml up` locally, `/api/health/ready` returns UP against Mongo.
  ✅ Local part verified 2026-12-22: `./mvnw verify` 33/33 tests pass (real Mongo via Testcontainers); image builds; dev stack healthy, `/ready` = UP, 503 in 5 s with Mongo stopped; `migrate status → up → up` (second is a no-op), dry-run writes nothing. ✅ CI green on GitHub (1.9). After 1.5's commission setting: 36/36. **Step 1 complete.**

---

## Step 2 — Data model and seed (no import, no snapshot — D-11, D-15)

- [x] **2.1** ADR [`ADR-001-MONGO-DATA-MODEL.md`](../ADR-001-MONGO-DATA-MODEL.md): final collection list, embeddings, indexes, id strategy (`_id` ObjectId only — D-12).
  **Written 2026-12-22, status Proposed.** Conventions (camelCase fields, money in minor units + currency, R2 keys not URLs, indexes by migration), `users` + one profile collection per role, embed/reference rules, soft delete for products/experiences, 20 collections with fields and indexes, commerce collections listed for ADR-002, dropped legacy fields.
  *Done when:* the owner has signed off and answered Q-16, Q-17, Q-18. ✅ Accepted 2026-12-22 (D-41).
- [-] **2.2** ~~Export a snapshot of the Aiven database~~ — dropped: old data is dropped entirely (D-15).
- [x] **2.4** ADR [`ADR-002-COMMERCE-FLOWS.md`](../ADR-002-COMMERCE-FLOWS.md): design the flows with no legacy equivalent — product `sale` + `workshop` options (D-17, D-24), workshop slots and bookings with artisan confirmation (D-23), cart split per artisan (D-22), order lifecycle (payment status + delivery status), Stripe payments (D-20, needs Q-13), carrier shipping (D-21, D-27: DHL first), authorise-then-capture for bookings (D-28), the same slot + confirm + authorise-then-capture flow for guide and experience bookings (D-34), payouts to artisans and guides outside Stripe with the commission rate recorded per sale (D-31), designed fresh with no legacy shape (D-35). Uses wi-mall's `catalog`, `cart`, `orders`, `booking`, `payments`, `shipments` modules as the reference.
  *Done when:* every capability in the inventory's "New capabilities" section has its collections, statuses and endpoints written down, and the owner has signed off.
  **Written 2026-12-22, status Proposed.** Offerings (WORKSHOP, EXPERIENCE, GUIDE private tour), weekly availability + computed slots + atomic seats, booking status machine with `confirmBy` from Stripe's `capture_before`, cart → quote → one PaymentIntent → one order per artisan, order fulfilment + payment statuses, DHL behind `ShippingCarrier`, Stripe webhooks + idempotency, earnings ledger + manual payouts, display-only EUR/USD, background jobs with a Mongo lock, ~40 new endpoints. Waiting on Q-20…Q-23, and the check that the HK Stripe account can charge MAD. ✅ Accepted 2026-12-22 (D-42…D-46).
- [~] **2.3** Dev/test seed, a `java -jar app.jar seed` command next to `migrate` (no toolbox, D-30): one account per role, a few cooperatives, artisans with products, guides with experiences, landmarks — enough to click through every screen. **Refuses to run when `APP_ENV=production`** (D-33). Replaces `db/seed/seed_test.sql`.
  *Done when:* an empty Mongo + `migrate up` + `seed` gives a usable app, running `seed` twice changes nothing, and `seed` with `APP_ENV=production` exits non-zero without writing.
  **2026-12-22 (D-47):** framework + 3 sets done — `01-cooperatives` (3), `02-accounts` (11 users, one per role and more, with client addresses, artisan pick-up addresses, the guides' private tours, DMC and support profiles), `03-landmarks` (10, GeoJSON). ✅ 9 seed tests (idempotent, never overwrites, dry-run, production refused, password rules, ObjectId refs, GeoJSON) + 50/50 suite. ✅ On the dev stack: `migrate up` → `seed` inserted 33 → `seed` again inserted 0; production and a short password both exit 1. **Still to come with their modules:** products + workshops (3.3), experiences (3.4), availability rules (3.5). The *usable app* part of *Done when* is checked at the end of Step 3.

Collection mapping (draft, finalised in 2.1). "From" says which legacy table each collection's
**shape** comes from; no data is copied (D-11).

| Collection | From |
|---|---|
| `users` | `utilisateurs` (credentials, role, status) |
| `clients`, `artisans`, `guides`, `dmcs` | role subtables, each with `user_id`; artisan sustainability profile embedded |
| `cooperatives` | `cooperatives` |
| `products` | `produits` + `product_images` (embedded) + sustainability data (embedded) |
| `experiences` | `experiences` + `experience_images` (embedded) |
| `reservations` | *redesigned* (D-35) — workshop / experience / guide bookings, `type` field, status history (D-17, D-23, D-34) |
| `availability_rules` | *new* — time slots of artisan workshops and of guides (D-23, D-34) |
| `carts` | *new* — per client, several artisans (D-22) |
| `orders` | `commandes` + `commande_items` (embedded); one order per artisan; payment status + delivery status (D-17, D-22) |
| `payments`, `payment_webhook_events`, `shipments` | *new* — Stripe payments (D-20), deduplicated webhooks, carrier shipments (D-21) — ADR-002 |
| `slot_occupancy`, `checkout_quotes`, `earnings`, `payouts`, `fx_rates` | *new* — seats per slot, checkout quotes (TTL), the ledger of what each artisan / guide is owed, bank-transfer payouts (D-31), display rates (D-39) — ADR-002 |
| `reviews`, `platform_reviews`, `favorites`, `notifications` | same-named tables |
| `conversations` + `messages` | guide / support / client / AI chats, `type` field |
| `landmarks`, `itineraries` | same-named tables (itineraries kept and creation built — D-16; `hotels` and `event_traces` dropped — no caller) |
| `token_blacklist` | TTL index |
| `schema_migrations` | migration ledger |

---

## Step 3 — Port the modules (dependency order)

Each module is done when it has: model · repository · service · controller (audience-prefixed, role on class) · DTOs with validation · tests · `api-doc` page — **and every inventory row assigned to it is ported or dropped**.

| # | Module | Covers (legacy controllers) | Status |
|---|---|---|---|
| 3.1 | auth + users | Auth · plus the one-off command that creates the main admin account in production (D-33) | [x] 2026-12-22 (D-50) |
| 3.2 | clients · artisans · guides · cooperatives · dmcs | Client, Artisan, Guide, Cooperative, DMC | [x] 2026-12-22 (D-51) |
| 3.3 | catalog | Produit, Image, Sustainability | [x] 2026-12-22 (D-52) |
| 3.4 | experiences | Experience, ExperienceImage | [x] 2026-12-22 (D-53) |
| 3.5 | reservations (bookings) + orders | Reservation, Commande — two distinct flows (D-17): workshop/experience/guide **bookings** with slots + confirmation by the artisan or guide (D-23, D-34); **orders** with their lifecycle. Client order placement completes once 3.11–3.13 exist | [~] 2026-12-22 bookings (D-54, D-55); orders wait for 3.11–3.13 |
| 3.6 | reviews · favorites · notifications | Avis, Review, Favorite, Notification | [x] 2026-12-22 (D-56, D-57) |
| 3.7 | messaging + support | ClientMessage, GuideMessage, SupportMessage, UserSupportMessage, Support (agents) | [x] 2026-12-22 (D-58, D-59) |
| 3.8 | landmarks · itineraries | Landmark, LandmarkPublic, Itineraire *(itinerary creation is new — D-16)* | [x] 2026-12-22 (D-60, D-61) |
| 3.9 | assistant + pricing | AiConversation, Message, Chat, Pricing | [ ] |
| 3.10 | admins | Admin, AdminData *(AdminData endpoints are all dropped)* | [ ] |
| 3.11 | cart | *new* — several artisans, split per artisan at checkout (D-22) | [ ] |
| 3.12 | payments | *new* — Stripe via the Hong Kong company (D-20, D-26); authorise-then-capture for bookings (D-28, D-34); payouts to artisans and guides outside Stripe, `PLATFORM_COMMISSION_PERCENT` recorded per sale (D-31) | [ ] |
| 3.13 | shipping | *new* — carrier APIs, **DHL first** (D-21, D-27), Morocco + international | [ ] |

Hotel and EvenementTrace have no caller and are dropped with their collections (inventory, last section).
Module ↔ row assignment is the inventory's section headings.

*Done when:* every row of `ENDPOINT-INVENTORY.md` is `ported` or `dropped`.

---

## Step 4 — Split the frontends

Each repo gets: Dockerfile · `deploy/docker-compose.prod.yml` (Traefik labels) · `ci.yml` + `release.yml` · `CLAUDE.md` · Node pinned in `engines`, Dockerfile and CI · services pointing at the new `/api/<audience>` paths.

- [ ] **4.1** `landing` (Angular SSR, Node container): landing page, blog (prerendered), login, sign-up, client area (marketplace, product details, favourites, chat, notifications, profile, support chat).
- [ ] **4.2** `partner-dash` (Angular static, nginx): artisan dashboard + product details + sustainability; guide dashboard.
- [ ] **4.3** `admin-dash` (Angular static, nginx): admin, adminData, support dashboards.
- [ ] **4.4** Remove dead code during the split (`pages/explore`, `pages/guides`, `pages/home`, `pages/marketplace` are unused today).
  *Done when:* all three apps run locally against the local API stack.

---

## Step 5 — Deploy and switch over

No maintenance window or rollback period is needed: nobody uses the legacy system (D-8).

- [ ] **5.1** Choose VPS provider and size *(Q-5, discussed at this point — D-10)*. Install Dokploy.
- [ ] **5.2** Create Dokploy projects `MarocSphere-Backend` and `MarocSphere-Frontend`; deploy the `:production` images.
- [ ] **5.3** Run `migrate up` on the production Mongo and create the main admin account (D-33). **No seed** in production.
- [ ] **5.4** DNS switch at Cloudflare: `api.marocsphere.com` (Worker custom domain → VPS A record, grey cloud), `marocsphere.com` (Pages → VPS), partner/admin subdomains.
- [ ] **5.5** Smoke test every app on the real domains.
- [ ] **5.6** Decommission: Cloudflare Worker/Container, Pages project, Aiven database (no snapshot — D-15).

---

## Step 6 — Operations

- [ ] **6.1** Daily `mongodump` to R2 + one **restore drill** (a backup is only real once restored).
- [ ] **6.2** `RUNBOOK.md`: deploy · migrate · rollback · secret rotation.
- [ ] **6.3** Memory caps + healthchecks verified in every compose file.

---

## Progress log

| Date | Task | What happened | Next |
|---|---|---|---|
| 2026-12-21 | — | Audited legacy repo: backend unit tests pass; frontend build fails (4 TS errors) and needs Node ≥ 22.22.3; worker typechecks; local port mismatch 8080/8081; authorization holes found. Studied wi-mall; decisions D-1…D-5 taken. | Plan file |
| 2026-12-22 | 0.1, 0.2 | Owner re-initialised the repo and pushed to `kalynux/MarocSphereIntellegent` (`0c88cc0`, 615 files, no secrets tracked). Plan file created. | 0.3 — answer Q-1, Q-2 first |
| 2026-12-22 | Q-1…Q-6, 0.3 | Owner answered all open questions → D-8…D-12 (prod is a test env, data disposable, VPS deferred, snapshot-only, no legacyId). Plan rewritten for Steps 0, 1, 2, 5. 0.3.e/0.3.f dropped, 0.3.g done. **0.3.b done**: frontend builds with 0 errors. Not committed (owner's choice). | 0.3.a (owner: Node ≥ 22.22.3), then 0.4 endpoint inventory; 0.3.c/0.3.d and 2.2 wait for the `.env` (0.6) |
| 2026-12-22 | 0.3.a, 0.4.a, 0.4.b | Node 26.15.1 installed (0.3.a done; Docker Desktop not running yet). Owner: no waiting for the old `.env`, we make our own → D-13, Q-7 opened. **Endpoint inventory generated** from the code: 169 endpoints, 173 frontend calls all traced; 108 port · 8 split · 7 merge · 11 decide · 35 drop → ~134 new endpoints. Step 3 table re-aligned (assistant → 3.9; hotels, event traces dropped). Not committed. | Owner: 0.4.c review (D-a…D-e, R-1…R-3) and Q-7 |
| 2026-12-22 | 0.4.c, Q-7 | Owner answered D-a…D-d and Q-7 → D-14…D-19. Inventory regenerated: 117 port · 8 split · 7 merge · 2 decide · 35 drop. Legacy local run (0.3.c/d), legacy `.env` (0.6) and the data snapshot (2.2) dropped; **0.3 complete**. Order-vs-reservation design proposed (wi-mall: cart → order for delivered goods, booking module for time-slot sessions). | Owner: Q-8 (order/reservation design), Q-9 (publish), Q-10 (R-1…R-3) |
| 2026-12-22 | 0.4.c, Q-8…Q-10 | Owner answered all → D-20…D-25 (Stripe online only; carrier partners, Morocco + international; multi-artisan cart; artisan slots + confirmation; publish workflow; English names, public marketplace, `/api/account`). **Step 0 complete**: inventory has 0 `decide` rows (119 port · 8 split · 7 merge · 35 drop) and a "New capabilities" section. Added task 2.4 (ADR-002 commerce flows) and Step 3 modules 3.11 cart, 3.12 payments, 3.13 shipping. Web check: Stripe does not appear to support Morocco-registered businesses → Q-11. Opened Q-12 (carrier integration), Q-13 (charge timing). | **Step 1** (backend skeleton). Q-11…Q-13 only block 2.4 / 3.5 / 3.12 / 3.13 |
| 2026-12-22 | Q-11…Q-13, Step 1 | Owner answered Q-11 (Hong Kong company), Q-12 (correct, DHL first), Q-13 (authorise then capture) and the Step 1 setup → D-26…D-29; opened Q-14 (artisan payouts). **Step 1 built** in `marocsphere/backend/marocsphere-api` (D-30): 1.1–1.8, 1.11, 1.12 done and verified locally (33 tests green, dev stack healthy). Public repo `kalynux/marocsphere-api` created; files staged, **not committed or pushed** (waiting for owner's go). | Owner: OK to commit + push (→ 1.9 CI run), Q-15 (→ 1.10). Then Step 2.1 (ADR-001 data model) |
| 2026-12-22 | Q-14, Q-15, 1.5, 1.9, 1.10 | Owner answered Q-14 (platform collects, pays artisans another way, 5 % commission in env), Q-15 (b) and the open points → D-31…D-35 (production empty except main admin; guide bookings same flow; commerce designed fresh; legacy left as is). **First commit + push** of `marocsphere-api` (`d09af60`): CI green, image `:test` published (first Release run hit a one-off Maven Central download failure; re-run passed). Added `PLATFORM_COMMISSION_PERCENT` (required, 0–100) + 3 fail-fast tests → 36/36. Wrote `deploy/docker-compose.prod.yml` + `deploy/README.md` (`compose config` valid). Plan and inventory moved here into `docs/restructure/`; inventory source links now point at the legacy repo on GitHub at `0c88cc0`. **Step 1 complete.** | Step 2.1 (ADR-001 data model), then 2.4 (ADR-002 commerce flows) |
| 2026-12-22 | docs, 2.1 | Removed local paths from the plan; docs pushed (`94a666a`). **ADR-001 written** (Proposed): conventions, accounts model, embed/reference, deletion, search, every non-commerce collection with fields and indexes, dropped legacy fields. Opened Q-16 (one role per account), Q-17 (who creates cooperatives), Q-18 (what "delete user" does), Q-19 (currency, for 2.4). | Owner: sign off ADR-001 + Q-16…Q-18. Then 2.4 (ADR-002 commerce flows; needs Q-19) |
| 2026-12-22 | Q-16…Q-19, 2.1, 2.4 | Owner answered Q-16…Q-19 and **accepted ADR-001** → D-36…D-41 (one role, login → own dashboard; cooperatives by admins and at sign-up; close + anonymise; MAD, EUR/USD shown). Checked wi-mall's cross-app login: httpOnly cookie on the parent domain → D-40 (vetoable). Inventory: 3 new capability rows. Checked Stripe (authorisation 7 days for customer-initiated online, `capture_before`; MAD presentment depends on account country) and DHL (MyDHL: rate, ship, pickup, pull tracking). **ADR-002 written** (Proposed). Opened Q-20…Q-23. | Owner: sign off ADR-002 + Q-20…Q-23; check MAD on the HK Stripe account. Then 2.3 (seed), then Step 3 |
| 2026-12-22 | ADR-002, 2.3 | Owner **accepted ADR-002** with every recommendation → D-42…D-46 (orders charged at checkout; 48 h booking cancellation; no returns at launch; platform absorbs Stripe fees; payouts 1st and 15th). **Seed built** (D-47): `seed [--dry-run]` command, `SeedSet` per module, production refusal, `SEED_PASSWORD`, accounts / cooperatives / landmarks; `NameKey` for cooperative names (D-37). ADR-001 D-1 clarified: references stored as ObjectId. 50/50 tests; verified end to end on the dev stack. | **Step 3.1** (auth + users: login with role redirect, httpOnly cookie on the parent domain D-40, main-admin command D-33, account close D-38) |
| 2026-12-22 | D-48, D-49, 3.1 | Owner confirmed D-40 and D-47 (→ D-48) and deferred Stripe, DHL and the accountant: build against env-selected fakes, refused in production (→ D-49). **Step 3.1 built** (D-50): `POST /api/auth/register` (CLIENT / ARTISAN / GUIDE, profile created in a transaction, artisan cooperative by id, by typed name or none, signs in), `POST /api/auth/login` (httpOnly `ms_session` cookie on the parent domain, DMC refused, suspended → 403), `POST /api/auth/logout` (revokes + clears), `GET /api/account/me`; every request checks the account is still enabled; close + anonymise service (D-38, endpoint in 3.2); `admin create-main` command (D-33); migration `0002-accounts-indexes`; profile models for clients, artisans, guides, cooperatives; `ProductionSafetyCheck` (cookie must be Secure + on a domain in production); CORS sends credentials and refuses `*`; test Mongo is now a replica set. First `api-doc/` pages (shared contract + auth). Inventory #23–#25 ported. 83/83 tests; checked on the dev stack (`migrate up` applied 0002; login → `/me` → logout → revoked; DMC refused; admin command exit codes). | **Step 3.2** (client / artisan / guide / cooperative / DMC endpoints, admin close = D-38) |
| 2026-12-22 | 3.2 | **Step 3.2 built** (D-51). Clients: `/api/client/me`, addresses (one default, max 10). Artisans: own profile with pick-up address in Morocco, public list and page (filters city, craft, cooperative; best rated first). Guides: own profile, private tour (price per hour in MAD), public list and page (listed = certified + available + enabled), admin certification. Cooperatives: public search, admin list with artisan counts, create, rename, delete when empty, merge. DMCs: admin only, no password. Every kind: admin list (status, `q`, paging), create, update, suspend / reactivate, close + anonymise. `PUT /api/account/me` and `PUT /api/account/password` (other sessions end; a login in the same second stays valid). Migration `0003-public-profiles` (fills `accountEnabled`, marketplace indexes); seed updated. `api-doc` pages for clients, artisans, guides, cooperatives, DMCs; inventory: 22 more rows ported, 4 moved. 136/136 tests. | **Step 3.3** (catalog: products with sale and workshop options, draft → publish, images on R2) |
| 2026-12-22 | 3.3 | **Step 3.3 built** (D-52). Catalog: the artisan's products (create, replace, delete, draft → publish → unpublish) with **sale** and **workshop** options (ADR-002 D-1; an option switched on must be complete; publishing needs one); up to 10 images per product (upload, replace, remove, cover, new reorder), the type read from the bytes, stored through `FileStorage`: local in development, **Cloudflare R2** required in production. Public marketplace with text search, category, sale or workshop, price range and sorts; a product's public page; an artisan's published products. Sustainability form scored with the legacy formulas; the artisan's totals computed when read (public: published products; dashboard: all). Suspending or closing an artisan hides their products at once (`AccountEnabledChanged` event). Migration `0004-catalog-indexes`; seed set `04-products` (6). `api-doc/catalog`; inventory: 16 more rows ported (41). 174/174 tests (R2 path tested against S3Mock: MinIO no longer publishes images). Checked on the dev stack: `migrate up` applied 0004, seed inserted 6, login → upload → the file served back, public list and search. | **Step 3.4** (experiences and their images). Before Step 5: an R2 bucket, its public address and an API token. |
| 2026-12-22 | 3.4 | **Step 3.4 built** (D-53). Experiences: the guide's own (create, replace, delete, draft → publish → unpublish, the legacy toggle split into two routes); a draft needs only a title and a category, publishing needs city, meeting point, duration, group size and price per person (MAD). Images with the product rules, now shared (`core/images/ImageGallery`; products refactored onto it, unchanged for the API). Marketplace with text search, category, city (ignoring accents), language, price range and sorts; an experience's public page (re-added); a guide's published experiences (inventory #78). Experiences are public only while their guide is listed: new `GuideListingChanged` event from `GuideService` keeps `guideListed` in step (suspend, reactivate, close, certification, the guide's `available` switch). Migration `0005-experience-indexes`; seed set `05-experiences` (4). `api-doc/experiences`; inventory: 11 more rows ported (52). 190/190 tests. Checked on the dev stack: `migrate up` applied 0005, seed inserted 4, filters and search, a draft refused with its problems, upload → cover served, the guide switching off hides and shows their experiences. | **Step 3.5** (bookings and orders: availability rules, slots, reservations; the order half after 3.11–3.13) |
| 2026-12-22 | 3.5 | **Step 3.5, bookings half, built** (D-54, D-55). Availability for workshops, experiences and private tours (weekly windows, blocked days) and public slots; bookings for all three with the card held at booking (fake provider, D-49), the provider accepting (charged) or rejecting, cancellations with the D-44 refunds, completed / no-show; admin list, detail and cancel (replaces the hard delete). One provider, one session at a time across all their offerings, safe under concurrent bookings (provider lock in a transaction; tested with 8 clients racing for 4 seats). Jobs with ShedLock: expire unpaid and unanswered bookings, complete past ones. Production now refuses the fake payment provider. Migration `0006-booking-indexes`; seed set `06-availability` (7 rules). `api-doc/bookings`; inventory: 11 more rows ported (63). 224/224 tests. Checked on the dev stack: `migrate up` applied 0006, seed inserted 7 rules, book → fake payment → accept → address shown → cancel refunded in full; an experience booking closed the guide's private tour at that time; the three jobs ran under their ShedLock locks. Found there: the time zone data of the end of 2026 (2026f) has Morocco at UTC+0 since September 2026; the code follows it, a test that assumed UTC+1 was fixed. | **Step 3.6** (reviews). Orders (#45, #47) with 3.11–3.13; Stripe (3.12) before production. |
| 2026-12-22 | 3.6 | **Step 3.6 built** (D-56, D-57). Reviews of artisans and guides after a completed booking (one per client and provider, editable, deletable), with the provider's rating recomputed from visible ones; admin hide / unhide; public, provider and client lists, and who the client can still review. Reviews of MarocSphere with moderation. Favorites of products, experiences, artisans and guides with their marketplace cards. Notifications for every booking move that someone must know and for a first review, as `kind` + `data` with a French fallback; read, read-all, unread count, delete. Artisans and guides gained `version`. Migration `0007-reviews-favorites-notifications` (version backfill + indexes); seed set `07-feedback` (3 platform reviews, 4 favorites). `api-doc/reviews`, `api-doc/favorites`, `api-doc/notifications`; inventory: rows #27–#29, #70, #72, #73, #79, #106–#110, #142, #143, #145, #146, #148–#150 ported. 247/247 tests. Checked on the dev stack: 0007 backfilled the existing profiles; book → pay → the guide notified → accept → the client notified → completed → review → the guide's rating 5.0 (1) and their notification; a later private-tour edit kept the rating. | **Step 3.7**. Open: the `rating` sort of products and experiences (no rating of their own now). |
| 2026-12-22 | 3.7 | **Step 3.7 built** (D-58, D-59). Conversations between a client and an artisan or guide (one per pair; the client writes to anyone on the marketplace, the provider first only to a client who booked them) and support conversations (one open per client, artisan or guide; a shared inbox where the first agent to answer takes it; agents close). Unread counts per side, messages paged oldest first with `before` / `after` cursors, `MESSAGE_RECEIVED` once per burst and `SUPPORT_CONVERSATION_CLOSED` notifications; a suspended or closed agent's conversations go back to the queue. Support agents admin (`/api/admin/support-agents`, with `GET /{id}` and suspend / reactivate). The provider's booking view gained `client.id`. Migration `0008-messaging-indexes`; seed set `08-messaging` (2 conversations, 4 messages). `api-doc/messaging`, `api-doc/support`; inventory: 19 more rows ported (101). 260/260 tests. Checked on the dev stack: `migrate up` applied 0008, seed inserted 6; guide1's unread 1 cleared by reading; a reply notified client1; the support queue showed client2's request, an answer took it (queue empty), client2 was notified as *Le support MarocSphere*; closing it notified client2, refused a new message (`SUPPORT_CONVERSATION_CLOSED`) and let a new request open (`201`); another client got `404`. | **Step 3.8** (landmarks, itineraries). |
| 2026-12-22 | 3.8 | **Step 3.8 built** (D-60, D-61). Landmarks for everyone: a filtered list (words, category, zone ignoring accents, UNESCO, near a point), map markers, zones, one landmark; admin create / replace / delete with name + zone unique, and a CSV import that keeps the legacy columns, reads quoted fields and French-locale files, updates by name and zone (a column the file leaves out keeps its value), and refuses the whole file listing every wrong line. Fixed category codes; the price band follows the fee. Itineraries: the client builds, edits and deletes them, days of stops at landmarks, experiences, artisans, guides or notes; a new stop must point at something that exists, a saved one stays and shows as unavailable once its target is gone. Migration `0009-landmarks-itineraries` (keys and version on the seeded landmarks, indexes); seed set `09-itineraries` (1). `api-doc/landmarks`, `api-doc/itineraries`; inventory: 9 more rows ported (110). 269/269 tests. Checked on the dev stack: 0009 added the keys to the 10 seeded landmarks; public list, map, zones, `near` (4 within 3 km of Jemaa el-Fna), `zone=fes`; a CSV import created 1 and updated 2; a wrong file listed its line and changed nothing; client1's seeded itinerary read back with every stop available; a new itinerary's landmark, once deleted, stayed as an unavailable stop. Found there: a re-import without the description column cleared the descriptions; fixed (a missing column keeps the value) and tested. | **Step 3.9** (assistant). |
