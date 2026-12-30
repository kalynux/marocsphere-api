# marocsphere-api — working notes

Spring Boot 4.2 · Java 21 · MongoDB (replica set `rs0`) · stateless JWT. It is being rebuilt
from the legacy `MarocSphereIntellegent` repo (Spring + Postgres + Flyway) following
[`docs/restructure/RESTRUCTURE-PLAN.md`](docs/restructure/RESTRUCTURE-PLAN.md), the single source
of truth: decisions (D-n), open questions (Q-n), tasks and the progress log. Every legacy endpoint
and its new path is listed in [`docs/restructure/ENDPOINT-INVENTORY.md`](docs/restructure/ENDPOINT-INVENTORY.md).
The target shape is wi-mall's `jovi-mall` (a separate local workspace, not in this repo).

Ambiguity stops the work: an unclear task goes to the plan's Open questions, not into a guess.
Each working session ends with a line in the plan's Progress log.

## Layout

```
src/main/java/ma/marocsphere/
├── MarocSphereApplication.java   main(); `migrate …` / `seed …` / `admin …` run a command instead of the API
├── api/        HTTP plumbing: SecurityConfig, RequestIdFilter, GlobalExceptionHandler,
│               SecurityErrorHandlers, ErrorEnvelopeController, HealthController, ErrorReportController (P1.13)
├── config/     typed, validated settings from env vars (AppProperties, JwtProperties, CorsProperties,
│               CommerceProperties, AuthCookieProperties, StorageProperties, BookingProperties,
│               PaymentProperties, AiProperties, CommunityProperties, EncryptionProperties, RateLimitProperties, MonitoringProperties), ProductionSafetyCheck, JobsConfig (Clock bean, @Scheduled + ShedLock)
├── core/
│   ├── ai/         AiClient (assistant + pricing), FakeAiClient, N8nAiClient (webhooks), AiConfig (3.9);
│   │               NoAiClient and AiOffRoutes: both turned off (P1.14)
│   ├── ratelimit/  RouteLimits (the limited routes, one line each), RateLimiter (counts in MongoDB), ClientAddress,
│   │               Fingerprints (P1.10)
│   ├── responses/  ApiResponse<T>, PageMeta: the success envelope; PageQuery (`page` + `limit`)
│   ├── errors/     ErrorCode (registry), AppException, ApiError: the error envelope
│   ├── auth/       Role (ranks, staff levels), Permission + PermissionMatrix, @RequiresPermission, @StaffOnly (3.10),
│   │               JwtService (issue), JwtConfig (verify), token blacklist, TokenSubjectCheck, PasswordConfig (BCrypt)
│   ├── crypto/     FieldCipher: short personal values encrypted before the database (P1.11)
│   ├── common/     value types shared by modules (Address, AddressRequest, CustomsData, PublicationStatus, FilterChoice)
│   ├── database/   Collections (names), Transactions (a change and its mails, saved together), FilterChoices (what a list can be filtered by, P2.8), Migration, MigrationRunner, MigrationCli, migrations/
│   ├── jobs/       Job (every background job and how late it may be), JobRuns (runs one, records how it ended),
│   │               JobCheck (late jobs, sign of life), JobCheckTimer (P1.13)
│   ├── reminders/  Reminders: sends each reminder once, and when (P2.6)
│   ├── monitoring/ ErrorAppender (each ERROR line → GlitchTip), ErrorTracking, AppErrors (the apps' errors),
│   │               PersonalData (what is masked) (P1.13)
│   ├── images/     ImageGallery (the image-list rules: ≤ 10, one cover, order, store → save → undo),
│   │               GalleryImage, HasGallery, ImageView, ImageOrderRequest — products and experiences;
│   │               Photos (one photo in every size, all its files or none), PhotoResizer, PhotoContent (what a library may see
│   │               of an uploaded file), PhotoSize (P5.2)
│   ├── seed/       SeedSet, SeedRunner, SeedCli, SeedIds, sets/ (dev/test data)
│   ├── storage/    FileStorage (local or R2), StoredFiles (keys, URLs), ImageFile (type from the bytes),
│   │               LocalFileController (serves the local store in development)
│   └── text/       NameKey (normalised names for search and uniqueness)
└── modules/<domain>/   controllers/ services/ repositories/ models/ dto/  (added in Step 3)
    ├── auth/           register, login, logout, PUT /api/account/password; SessionCookies (ms_session);
    │                   LoginGuard: the login delay, the mail to the account's owner (P1.10);
    │                   PasswordResetService: the reset link (P1.3), PasswordChanges: what goes with a new password;
    │                   EmailVerificationService: the confirmation link, VerifiedEmailRoutes: what waits for it (P1.4);
    │                   EmailChangeService: the change of an address, its link, the change that waits (P1.5)
    ├── users/          User, /api/account/me (GET, PUT), suspend, close + anonymise, AccountProfile,
    │                   events/AccountEnabledChanged and AccountCreated, `admin create-main | create-developer` (cli/)
    ├── clients/ artisans/ guides/ cooperatives/ dmcs/   own, public and admin endpoints (3.2)
    ├── catalog/        products (sale and workshop options), images, sustainability/ (engine, totals) (3.3);
    │                   staff list, hide and show again, events/ProductEvents.Moderated (P1.9)
    ├── experiences/    a guide's experiences and their images; guides/events/GuideListingChanged (3.4);
    │                   staff list, hide and show again, events/ExperienceEvents.Moderated (P1.9)
    ├── bookings/       availability rules, slots (SlotCalculator), reservations and their status machine,
    │                   jobs/ (expire, complete, remind) (3.5, P2.6)
    │                   events/ReservationEvents.Moved (3.6)
    ├── payments/       PaymentProvider (fake, Stripe), payments, events/ (Authorized, Captured, Failed, Refunded) (3.5);
    │                   webhooks/ (StripeSignature, StripeEventHandler, StripeWebhookService), admin list (3.12)
    ├── orders/         checkout (quote, CheckoutService), orders and their status machine, OrderViewer,
    │                   events/OrderEvents, jobs/ (expire unpaid, ship deadline, remind) (3.13, P2.6)
    ├── shipping/       ShippingCarrier (fake until DHL), shipments, private labels, jobs/ (tracking),
    │                   events/ShippingEvents, admin shipments (3.13)
    ├── fx/             display rates MAD → EUR / USD: sources (fake, url), daily refresh, public endpoint (3.13)
    ├── reviews/        reviews of artisans and guides (rating), platform reviews, events/ReviewEvents (3.6);
    │                   PlatformReviewPrompts: when to ask a client for one (P2.7); ReviewInvitations, jobs/ (P2.6)
    ├── favorites/      a client's favorites with their marketplace cards (3.6)
    ├── notifications/  notifications; NotificationProducers turns booking, review and message events into them (3.6);
    │                   MailProducers turns the same events into mails, MailFormats (dates, amounts) (P1.2)
    ├── reports/        "report this item": ReportService (one open case per item), ReportCaseService (the staff's one decision,
    │                   the reported conversation), ReportedItems (who sees what, hide), events/ReportEvents, jobs/ (erase) (P3.4)
    ├── community/      the travellers' posts, likes, interest groups and blocks: PostService, InterestGroupService, BlockService,
    │                   CommunityAccounts (an account's end), CommunityOffRoutes, events/, jobs/ (forgotten drafts) (P6.1)
    ├── passports/      the passport of an object behind its QR code: facts declared or verified, on a day (D-215)
    ├── network/        the partners around a departure, by private link: who proposes, who sells, who receives; shares, receipts (D-216)
    ├── whatsapp/       the assistant on WhatsApp through WAHA, off until it has a number (D-217, docs/no-role/whatsapp): it only answers;
    │                   a number is never kept, logged or put in an exception
    ├── support/        support agents (role SUPPORT): profile and admin endpoints (3.7)
    ├── messaging/      conversations (DIRECT client ↔ artisan or guide, SUPPORT) and messages,
    │                   events/MessagingEvents (3.7)
    ├── landmarks/      landmarks: public list, map, zones; admin CRUD and CSV import (LandmarkCsv) (3.8)
    ├── itineraries/    a client's itineraries: days of stops at landmarks and marketplace items (3.8)
    ├── assistant/      the client's AI assistant: conversations, messages, trip drafts saved as itineraries (3.9)
    ├── cart/           a client's cart, grouped per artisan; visitor cart merge (3.11)
    ├── payouts/        earnings ledger (bookings 3.12, delivered orders 3.13), payout accounts (encrypted RIB, `payouts encrypt-ribs`),
    │                   payouts, jobs/ (release, 1st/15th) (3.12)
    ├── pricing/        admin price predictions month by month; PricingCatalog (the model's lists) (3.9)
    ├── mail/           emails (launch plan P1.1): MailService (outbox), MailSender (job, retries), mailers/ (fake, SMTP),
    │                   templates/ (one layout; words in resources/mail/messages_{fr,en,ar}.properties), cli/ (`mail test`);
    │                   EmailPreferences (the two switches), StopLinks (P1.2)
    ├── staff/          staff accounts and permission matrices, StaffAccess, PermissionInterceptor, audit log (3.10)
    ├── sitemap/        the pages search engines should know, for the landing site's sitemap.xml (P4.4)
    └── stats/          GET /api/admin/stats: counts and breakdowns for the dashboards (3.10);
                        MoneyStatsService, GET /api/admin/stats/money: the money of a period (P3.3);
                        TodoService, GET /api/admin/stats/todo: what waits for the member who asks (D-217)

deploy/   docker-compose.prod.yml (Dokploy stack) + README.md (deploy, release, rollback) ·
          backup/ (the image of the nightly backup and of the restore, P1.12) · rehearsal/ (the server on a laptop, the restore drill) ·
          monitoring/ (GlitchTip stack, uptime checks, what to do when an alert arrives)
docs/     client/ (landing) · partner/ (partner-dash) · admin/ (admin-dash): one folder per frontend developer ·
          no-role/ (Stripe webhook, WhatsApp, health checks) · n8n/ (the workflows' contract) ·
          restructure/ (plan, inventory) · ADR-*.md (from Step 2) · ADMIN-PERMISSIONS.md (3.10)
```

## Rules

**Responses.** Every endpoint returns `ApiResponse<T>`, which gives
`{success:true, data, meta?, message?}`. Lists use `ApiResponse.page(items, PageMeta.from(page))`.
Never return a bare object or a hand-built map.

**Errors.** Services throw `new AppException(ErrorCode.X, "message", details?)`. Never build an
error response by hand, and never catch-and-swallow. The client receives
`{success:false, requestId, error:{code, message, statusCode, details?}}`. A new failure case
gets a new `ErrorCode` constant prefixed by its module or entity (`PRODUCT_IMAGE_LIMIT_REACHED`). Once a
frontend uses a code, never rename it.

**Routes are grouped by audience** (see `SecurityConfig` and the inventory's conventions):
`/api/auth`, `/api/public`, `/api/account`, `/api/client`, `/api/artisan`, `/api/guide`,
`/api/support`, `/api/admin`. One controller per audience. The role check is written twice:
- the URL-prefix rule in `SecurityConfig`;
- `@PreAuthorize("hasRole('ARTISAN')")` on the controller class.

Anything outside these prefixes is refused.

**Admin routes need a permission, not a role** (3.10, D-64, D-65, `docs/ADMIN-PERMISSIONS.md`).
`/api/admin/**` lets every staff role in, and the controller class carries `@StaffOnly`. Each
handler then carries `@RequiresPermission(Permission.X)`, checked by `PermissionInterceptor`
against the caller's matrix (level defaults + grants − revocations, read from the database on
each request). A handler without the annotation is refused at run time, and `AdminRoutesTests`
fails the build. When the permission depends on the record (a staff target's role, a guide's
certification), use `@RequiresPermission(inService = true)` and call `StaffAccess.require(...)`
in the service. A new admin action gets a new `Permission` constant with its default level and
ceiling, and a row in `docs/ADMIN-PERMISSIONS.md`. Writes made through `/api/admin/**` are
audited automatically (`audit_log`); add context with `StaffAccess.note(key, value)`. A read of private messages is audited too:
the service that reads them calls `StaffAccess.requireAudited(X)`.

**"My own data" comes from the token**, never from an id in the URL. Use
`@AuthenticationPrincipal Jwt jwt`, then `jwt.getSubject()` for the user id, in
`GET /api/artisan/products`. Never write `/api/artisans/{id}/products`.

**Validation.** Request bodies are `record` DTOs with `@Valid` plus `@NotBlank`, `@Email`,
`@Size`, etc. A failure becomes `VALIDATION_ERROR` with `details.fields`.

**MongoDB.**
- Collection names come from `core.database.Collections`.
- Ids are `String` (ObjectId); no numeric ids.
- Indexes are created by migrations, never by `@Indexed` auto-creation.
- `@Document` models are plain classes with getters and setters (auditing fills
  `@CreatedDate` / `@LastModifiedDate` in place); embedded values may be records.
- A reference to another document is `@Field(targetType = FieldType.OBJECT_ID) String xId`
  (ADR-001 D-1). A property named `id` inside an embedded value needs `@Field(name = "id")`,
  or Spring Data reads and writes it as `_id`.
- Writes that must succeed together go in one transaction (`TransactionTemplate` on the
  `MongoTransactionManager`). A change whose event writes a mail goes through `core.database.Transactions`:
  `write` turns MongoDB's write conflict into `OptimisticLockingFailureException` (→ `CONFLICT`),
  `writeAgainOnConflict` is for an atomic update that may simply run again (inside another transaction it runs once: the outer one runs the whole again). No transaction around an insert that may hit a
  unique index on purpose: the duplicate-key error aborts everything.

**Sessions** (D-40). Login sets the httpOnly `ms_session` cookie; `Authorization: Bearer` is
also read, and wins. Every authenticated request also checks the user (exists, ENABLED, no
password change since the token): suspending or closing an account ends its sessions at once.

**Limits against abuse** (P1.10, D-82). Past a limit the API answers `429 RATE_LIMITED` with
`details.retryAfterSeconds` and `Retry-After`. A route is limited by one line in `RouteLimits.ROUTES`; a new
kind of limit is a `LimitedAction` plus its `RATE_LIMIT_*` setting. An open route that writes, sends a mail
or searches gets one (not the fake payment, which production refuses). Only new conversations are counted in the messaging services (`RateLimiter.count`,
outside any transaction), because their route also finds an existing one, and reset links, per email. The visitor's address comes from
`ClientAddress` only. Every password sign-in passes through `LoginGuard`: `countTry` before the password
is read, `forget(email)` once it is right (a password reset calls it too). Counts hold fingerprints, never an email or an
address. A test about a period moves `support/MovingClock` instead of waiting.

**Headers for browsers** (P5.1, D-95). Every answer carries `SecurityConfig.ANSWERS_LOAD_NOTHING`, save the bare `400` of an address
refused before Spring's filters (`/api//x`): the API never serves a page, and one that did would need a policy of its own. HSTS comes from Traefik only (`HSTS_SECONDS`), never from here. When a browser must reach a new
address (a payment provider, a map, another host for the images), the policy of each app concerned changes first:
`security-headers.md` in the three role folders.

**Passwords** (P1.3, D-83). A person's password is replaced only through `PasswordChanges.replace`, in a transaction and
with the user read in it: it ends the sessions, cancels a reset link and a change of address still waiting and writes the mail to the owner.
Any other change of a `User` also reads it in the transaction that saves it (`Transactions.writeAgainOnConflict`): a save
replaces the whole document, so one based on an old read would bring the old password back. The
staff minimum (12, `UserService.STAFF_PASSWORD_MIN`) is checked in `UserService`, never in a controller. An open route
that depends on an account existing answers the same without one, and never makes the answer wait for the account's part, as
`PasswordResetService.ask` does. A token in a mail is stored as its hash and goes after the `#` of the link.

**Confirmed addresses** (P1.4, D-84). What an unconfirmed account may not do is one line per route in
`VerifiedEmailRoutes.ROUTES`; a rule that depends on the body calls `UserService.requireConfirmedEmail` in its service (the
private tour). `emailVerifiedAt` is set only by `UserService.confirmEmail` (the link, for the address it was sent to),
`confirmEmailByHand` (staff), `changeEmail` (P1.5), a password reset, and at creation for staff; `User.setEmail` removes it. An account is inserted
through `insertWithProfile`, which tells `AccountCreated` in its transaction: the link is written there. In tests,
`TestUsers` accounts are confirmed.

**Change of address** (P1.5, D-86). The address of an account is replaced only through `EmailChangeService` (the link, used by the
signed-in account that asked), which calls `UserService.changeEmail`. What was sent to the old address and gives access must stop
working there: a new kind of link by mail is cancelled in `EmailChangeService.confirm` too, and the transaction that writes such a
link ends with `UserService.runAgainIfChanged`, or one asked at the very moment of the change would survive it.

**Errors and jobs that warn the owner** (P1.13, D-85). `log.error` sends an alert: use it only for what a person must look
at, `log.warn` otherwise. Its message is a constant with `{}` for the values (it says which errors are one problem, with the exception's class and
place), and holds ids and
references, never a name, an email or an address: `PersonalData` masks what has a shape, and a name has none. A scheduled method takes its
lock, then only calls `JobRuns.run(Job.X, …)`; a new job is a `Job` constant with its patience. A loop that skips an item and goes on
logs a `warn` and calls `JobRuns.itemFailed(reference, ex)`: the run then counts as failed. A run that does nothing because a service is away calls
`JobRuns.onlyWaiting()`. Only GlitchTip and Better Stack receive
anything, through `ErrorTracking`; an event never carries a request's content, a header, an account or an address.

**Backups** (P1.12, D-87). `deploy/backup/backup.sh` runs in a container of its own and writes its runs in `job_runs` under
`Job.DATABASE_BACKUP`, the one job outside the API: `JobCheck` tells its failures, on a server only. It copies the whole database, so a new collection needs
nothing, unless the API fills it by itself in an empty database: then it joins the list in `data()`. What acts on old data (a mail, a payment, a payout) gets a line in "Restoring a backup" (`deploy/README.md`). A new secret the data
cannot be read without goes there too. `BackupTests` runs the real image; the whole path is `deploy/rehearsal/rehearse.sh drill`.

**Account profiles.** Each role with a profile collection has a service implementing
`AccountProfile`; `UserService` calls it on suspend / reactivate (`onAccountEnabledChanged`:
artisans and guides keep an `accountEnabled` copy for the marketplace) and on close
(`anonymise`). A new profile kind implements it too. A module that only keeps a copy of
"is this account enabled" (catalog: `products.artisanEnabled`) listens to the
`AccountEnabledChanged` event instead, published inside the same transaction.
Experiences copy "is this guide listed" (certified + available + enabled) as `guideListed`:
`GuideService` publishes `GuideListingChanged` after every change that can move it.
Admin lists go through `UserService.page`
(role, status, `q`), then load the profiles of that page.

**Hidden listings** (P1.9, D-80). Staff hide a product or an experience through `ProductService` /
`ExperienceService.hide` and `unhide` only: a mark of its own (`hiddenAt`), never a `status`.
"On the marketplace" is one rule per module, written twice, `isPublic()` for a loaded document and
`publicCriteria()` for a query: change both together, and build every public query on
`publicCriteria()`, never on `status`. A hidden listing is refused by `publish`
(`PRODUCT_HIDDEN`, `EXPERIENCE_HIDDEN`); its owner's views carry the reason, never `hiddenBy`.
Each decision publishes `ProductEvents.Moderated` / `ExperienceEvents.Moderated`.

**Sitemap** (P4.4, D-96). `SitemapService` gives the pages for search engines, built on each module's own criteria. A new kind of
public page is a `PageType`, its line there and its address in `docs/client/sitemap.md`.

**Marketplace filters** (P2.8, D-88). The choices of a public list's filter come from `core/database/FilterChoices`, given the
criteria of the list itself, or a choice would lead to an empty page. A text that people type is filtered by a `NameKey` stored
beside it, set by the model's own setter (`Artisan.setCity`). A fixed list is an enum compared as it is (`ProductCategory`, `Craft`: P4.3, D-92);
never rename one of its codes: they are stored, and the apps translate them. Products and experiences have no rating (D-56): show the
artisan's or the guide's.

**Bookings and payments** (3.5, D-54, D-55). An offering is read through `OfferingResolver`,
never from another module's collection. A provider gives one session at a time: a booking
transaction writes `provider_locks` first, so do not insert a reservation any other way.
A status move is saved first (optimistic lock), then the payment provider is called, and the move
is undone if that call fails. Payments never call bookings: they publish `PaymentEvents`, and the
module that owns the payment listens. Code that needs "now" takes the `Clock` bean; a job method
takes `Instant now`, so tests call it directly (jobs are off in tests, `JOBS_ENABLED=false`).
Production refuses `PAYMENT_PROVIDER=fake` and Stripe test keys.

**Stripe, earnings, payouts** (3.12, D-67). Every Stripe event, from the webhook or built by the
fake's confirm, goes through `StripeEventHandler`: add a new event type there, never in the
controllers, and keep each branch safe to run twice. Stripe calls carry an idempotency key built
from our ids. Refunds go through what was paid for (`ReservationService.adminRefund`), so the
booking, the payment and the earning stay in step; `PaymentService` publishes `Refunded`.
Earnings are written only by `EarningService` (from `ReservationEvents.Moved` and
`PaymentEvents.Refunded`, plus the hourly catch-up): one per source, so a replay is harmless.
A payout takes its earnings and is written in one transaction; never set `payoutId` any other
way. The full RIB is shown only with `PAYOUTS_MANAGE`. It is stored encrypted (P1.11, D-81): write and
read it only through `PayoutRibs`, show `ribLast4` everywhere else, and never put a RIB in a log, an event or a
notification. Another short personal value to protect goes through `core/crypto/FieldCipher`, tied to its owner,
and into the command that encrypts again when `DATA_ENCRYPTION_KEY` changes.

**Money figures** (P3.3, D-91). Each amount counts on the day it moved: `payments.capturedAt` (set by `PaymentService`
wherever a payment is charged, never elsewhere), `refunds.at`, an earning's `createdAt` and `paidAt`. Net is the commission
less the fees; shipping is the carrier's and stays apart. Months are cut in `MoneyStatsService` with Java's time zone data,
never by the database's. What Stripe tells late keeps Stripe's own time (`StripeEventHandler.happenedAt`). A new kind of money movement gets its date, its index and its line there.

**Checkout, orders, shipping** (3.13, D-68). Stock is taken only by `ProductService.takeStock`
(conditional on what is left) inside checkout's transaction, and given back by `returnStock`.
A checkout's orders share one payment (`purpose: ORDER`, `purposeId` = `checkoutId`): money
back on an order goes through `OrderService` (cancel, `adminRefund`), which caps it at that
order's `refundable()`, never through `PaymentService.release` directly. Orders move only in
`OrderService`, which publishes `OrderEvents` (earnings, notifications); the carrier's tracking
moves them through `ShippingEvents`, so shipping never calls orders. A carrier is reached only
through `ShippingCarrier`; production refuses `SHIPPING_CARRIER=fake` and `FX_PROVIDER=fake`.
Labels and commercial invoices hold personal data: they stay in `shipping_labels`, never in the public image storage.

**Customs data** (P2.2, D-97). `CustomsData` (`core/common`) is on a product's sale option, copied on the order's items, and given
to the carrier. Whether it is needed is decided in `ProductRules.publishProblems` (the artisan exports, the sale is on) and in the
quote (`CustomsData.isComplete`, abroad only), never by a mark kept on the product: an artisan may start to export at any time,
and their published products then stay for sale in Morocco.

**Reviews, favorites, notifications** (3.6, D-56, D-57). Only a client with a `COMPLETED`
booking (or, for an artisan, a `DELIVERED` order, 3.13) reviews an artisan or guide; after any change to a review, `ReviewService` recomputes the
provider's rating through `ArtisanService` / `GuideService.setRating` (an update that moves
`version`). Artisans and guides carry `version`: save them through their service's `save`, which
turns a stale write into `CONFLICT`. Notifications are written only by `NotificationProducers`,
from events (`ReservationEvents.Moved`, `OrderEvents`, `ReviewEvents.Received`, `PayoutEvents`,
`ProductEvents.Moderated`, `ExperienceEvents.Moderated`, `ReportEvents.Decided`, `CommunityEvents.PostModerated`): a module that needs a new one
publishes an event and adds a `NotificationKind`; never rename a kind once a frontend uses it.
A booking move is published only once final (in `moveThenPay`, after the payment call). These listeners, and
the earnings', run after the commit (`@TransactionalEventListener(AFTER_COMMIT, fallbackExecution = true)`).
A client is asked to review MarocSphere only when `PlatformReviewPrompts.ask` says so (P2.7, D-89); a new way to lose
one's platform review goes through `PlatformReviewService.remove`, which counts as "later". A `Client` has no `version`:
after its creation, write only the field that changes, never the whole profile.
Favorites, notifications and the platform review are deleted when the account closes (listeners on
`AccountEnabledChanged`); reviews stay.

**Reports** (P3.4, D-94). A report joins the item's open case, or opens it, in one atomic upsert (`ReportService`); the unique index on
the open cases decides who was first. Staff decide once per case, only through `ReportCaseService.decide`: closing the case, the
effect and the event are one transaction, and the effect goes through the service that owns it (`hide`, `suspend`), with its own
permission. A new kind of item is a branch in each method of `ReportedItems`: what a person may report is what they can see. The reporter is
told the outcome, never the action; nobody is told who reported. Staff read a client's conversation only through
`ReportCaseService.messages`, while the case is open.

**Community** (P6.1, D-103). A post is saved whole only while a draft; once published it moves by atomic updates in `PostService`, never by a
save, which would lose likes. "On the site" is `Post.isPublic()` and `PostService.publicCriteria()`, changed together. A like and `likeCount` are one
transaction. Nobody but staff gets an author's account id: views give a short name, and a block starts from a post. What a post points at is read when
it is shown (`PostTags`): a new kind is a `PostTagType` and its line there. Reports hide a post through `PostService.reported`, never once staff left it on the site
(`checkedAt`). A new public or client route stays under `/api/public/community` or `/api/client/community`, so that `COMMUNITY_ENABLED=false` turns it off.

**Messaging** (3.7, D-58, D-59). Conversations have no `version`: every change is one atomic
update in `MessageService` (send moves the last-message fields and both `unread` counters) or
`SupportConversationService` (take and close with `findAndModify` guarded by `open` / no owner).
Who may open a conversation is decided in `DirectConversationService` / `SupportConversationService`
only; controllers pass the session's user id and their side. Names are never copied into
messages: `ConversationViewer` reads them from `users`, so D-38 anonymisation applies. Message
lists are always oldest first; `before` / `after` take a message id of the same conversation.
A listener on `AccountEnabledChanged` sends a disabled agent's conversations back to the queue
and closes a closed requester's open one.

**Landmarks, itineraries** (3.8, D-60, D-61). A landmark is unique by `nameKey` + `zoneKey`
(`NameKey`): `LandmarkService.save` checks it and turns a duplicate key into `LANDMARK_EXISTS`.
Always write landmarks through the service: it keeps the keys and `priceCategory` (from the fee)
in step. The CSV import validates every row with the same `LandmarkDtos.Request` rules as the
form, refuses the file on any wrong line, then writes in one transaction. An itinerary is saved
whole; a new linked stop must exist (landmark) or be on the marketplace, a stop already saved
is kept without that check. Views look targets up in one call per kind (current names,
availability, landmark coordinates). A closed client's itineraries are deleted.

**AI: assistant and pricing** (3.9, D-62, D-63). Both are n8n workflows behind `core/ai/AiClient`
(`AI_PROVIDER=fake`, `n8n` or `none`; the fake is refused in production). With `none` (P1.14, D-77)
`AiOffRoutes` answers `503 ASSISTANT_DISABLED` / `PRICING_DISABLED` for every route under their two prefixes, and
`/api/public/platform` lists them in `disabled`: a new route that needs the AI goes under one of these prefixes, or
gets its line there. A code that says "turned off on purpose" goes in `GlobalExceptionHandler.TURNED_OFF`, or each
call logs an error. The wire format is
`docs/n8n/N8N-CONTRACT.md`: change it and that page together, and keep `N8nWebhookTests`
in step. An exchange is saved only after the assistant answered (both messages in one
transaction), so a failure leaves nothing. The assistant gets the last 20 messages from the
database, and the conversation's last trip draft (`lastItinerary`, D-203). A reply's trip draft is checked in shape only (`ItineraryDtos.Request` rules) and dropped
if wrong; saving it goes through `ItineraryService.createGenerated`, which applies the itinerary
rules. Assistant conversations live in their own collections (`assistant_conversations`,
`assistant_messages`), not in `conversations`. A closed client's are deleted. `/api/health/ready`
shows `checks.ai` but never fails on it.

**Emails** (launch plan P1.1, D-79). A module sends a mail only with `MailService.write(user, NewMail)`,
**inside the transaction** of the change that causes it; never through a `Mailer`. The event key is made of
ids (`order-shipped:<id>`) and sends one mail per recipient, however often the event is told. A mail with a
link that stops working gets `expiringAt(...)`. A new mail is a `MailTemplate` constant plus its words in the
three `messages_*.properties` (write ’, never a plain '); links come from `AppLinksProperties`. The text is
erased once the mail is sent or given up. An address the server says does not exist is marked on `users`
(`emailUndeliverableAt`) and gets nothing more until staff clear it. Outside production, `EMAIL_ALLOW_LIST`
decides who may get mail. Never log an address or a mail's text. Production refuses `EMAIL_PROVIDER=fake`.

**Mails of events** (P1.2, D-78). `MailProducers` listens `BEFORE_COMMIT`: the publisher saves and tells in **one**
transaction, and an event told outside one writes no mail. A move that calls the payment provider tells
`Moving` / `Cancelling` in the saving transaction (its mail is held), then `Moved` once the provider agreed (released), or
`MoveUndone` / `CancellationUndone` with the undo (withdrawn). An event that can happen twice on one document
puts what differs in its key (the total refunded, the `version`). A mail that may be switched off gets an `EmailTopic` on
its `MailTemplate`, and nothing else: `MailService` checks the switch and adds the stop link. Amounts and dates in a
mail go through `MailFormats`; words that depend on the case are `phrase.*` lines. A mail's link must be a
page that exists in the app of its reader.

**Reminders** (P2.6, D-90). A reminder goes through `core/reminders/Reminders.send`: the module finds what is due, gives a key made
of ids (sent once, for ever) and, read again, the event that tells it, or nothing when the state moved. Never mark the booking or
the order: a write conflict would fail the action the reminder asks for. Its mail expires at the deadline (`expiringAt`) and is
withdrawn where the move becomes final (`onReservationMoveFinal`, `onOrderMoveFinal`). A phone number goes in the mail, never in a notification.

**Files.** An image list (products, experiences) goes through `core/images/ImageGallery`; a new
owner implements `HasGallery` and passes its own save. A single photo goes through `core/images/Photos`: the document keeps the
`Photo` it returns. Below them, `StoredFiles` stores the bytes under a new key (`folder/<uuid>.<ext>`) and documents keep the **key**,
never the URL (ADR-001); `url(key)` builds the public address.
A photo is shown only in the sizes of `PhotoSize`, made by `PhotoResizer` (P5.2, D-102). `Photo.original`, the file as it was sent, can hold
a GPS position: never put its key or its address in an answer, a mail or a module's event. A photo is prepared one at a time (`Photos`), because its
pixels take about 100 MB: never read an uploaded image's pixels anywhere else, and give a library only what `PhotoContent` keeps of the file
(a PNG of a few KB can open into gigabytes). A photo takes seconds: `ImageGallery` reads the owner again after it, so pass how to read it. Tests use real pictures (`support/Pictures`).
Replacing a file means a new key, then deleting the old one (`deleteQuietly`, after the save),
so a cached URL never changes. Read the type from the bytes
(`ImageFile.sniff`), never from the name. Production must use R2 (`ProductionSafetyCheck`).

**Frontend documentation** (D-74). Each app's developer receives one folder and nothing else:
`docs/client` (landing), `docs/partner` (partner-dash), `docs/admin` (admin-dash). A change to an
endpoint includes its document in the folder of every app that calls it, read from the code:
every field, limit, answer and error code. One document per feature; a feature in several folders
is the same file, byte for byte. Links stay inside the folder. Every change gets a line in each
folder's `CHANGELOG.md`.

**Migrations.**
- Each one is a `@Component` implementing `Migration` in `core/database/migrations/`, named
  `M000N…`, with id `000N-what-it-does`.
- Forward-only and idempotent: running it twice changes nothing.
- It honours `ctx.dryRun()`.
- Never rename an id.
- Run with `java -jar app.jar migrate up`, never at start-up.

**Seed** (`java -jar app.jar seed [--preview] [--dry-run]`, development and test; refused in production, D-33; in a preview only with `--preview`, without staff accounts, D-201: a set checks `ctx.staff()` before it names one).
- Each set is a `@Component` implementing `SeedSet` in `core/seed/sets/`, with id `NN-what`.
- A module that needs seed data adds its own set when it is ported (catalog came with 3.3,
  experiences with 3.4, availability with 3.5).
- Fixed ids come from `SeedIds` (prefix `5eed`), and documents are written with
  `ctx.insertIfAbsent(...)`, so a re-run changes nothing and never overwrites an edit.
- Shapes follow ADR-001 / ADR-002. When a module's model lands, its tests read the seeded
  documents back through the repository.
- Never put a password in a set: accounts use `ctx.passwordHash()` (from `SEED_PASSWORD`).

**Configuration.**
- A new variable gets a field in a `config/*Properties` record, with a validation message that
  names the variable.
- It gets a mapping in `application.yml` (`${VAR:}`).
- It gets a documented line in `.env.example`, which is the contract.
- Never commit `.env`. The repository is **public**.
- A variable the production stack needs is also listed in `deploy/README.md`. The production
  compose file is `deploy/docker-compose.prod.yml`.

## Commands

```bash
./mvnw verify                                        # build + all tests (Docker must be running)
docker compose -f docker-compose.dev.yml up --build  # local stack: mongo rs0 + api on :8080
docker compose -f docker-compose.dev.yml run --rm api migrate status|up [--dry-run]
docker compose -f docker-compose.dev.yml run --rm api seed [--dry-run]
docker compose -f docker-compose.dev.yml run --rm api payouts encrypt-ribs [--dry-run]  # after a key change (deploy/README.md)
MAIN_ADMIN_PASSWORD=… java -jar target/app.jar admin create-main --email <email>       # the main SUPER_ADMIN
DEVELOPER_PASSWORD=… java -jar target/app.jar admin create-developer --email <email>  # level 0; production needs --allow-production
```

## Tests

Tests start a real MongoDB with Testcontainers (`TestcontainersConfiguration`), using the
`test` profile (`src/test/resources/application-test.yml`).

`api/TestEndpoints` holds test-only endpoints that exercise the envelope, errors and security.
A token is only accepted for a real, enabled account: create one with `support/TestUsers`.
API tests extend `support/ApiTest`: it empties and migrates the database before each test and
has `getAs` / `postAs` / `putAs` / `deleteAs(user, …)` helpers (`null` = anonymous). The test Mongo is a
replica set, like production, so transactions work; it keeps its data in memory. `support/Mailbox` reads the
mails written to someone.
Each module adds its own tests:
- a controller test with MockMvc, covering each role and the 401/403 cases;
- a service test for the business rules.
