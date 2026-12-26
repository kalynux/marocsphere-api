# Changelog

Every change to this folder, newest first. **Breaking** means code that works today must
change.

| Date | Task | Document | What changed | Breaking |
|---|---|---|---|---|
| 2026-12-26 | P1.10 | basics.md | New section "Limits": a few routes answer `429 RATE_LIMITED` past a limit, with the seconds to wait in `details.retryAfterSeconds` and `Retry-After` | no, but translate the new code |
| 2026-12-26 | P1.10 | sign-in-and-account.md | Sign-in: a growing wait after three wrong passwords, `429 RATE_LIMITED`; password change: 10 tries an hour | no, but translate the new code |
| 2026-12-26 | P1.10 | artisans-and-guides.md, bookings.md, experiences.md, landmarks.md, messages.md, platform-review.md, platform-reviews.md, products.md, reviews.md, sign-up.md, support-chat.md | The limit of each limited route, and its `429 RATE_LIMITED` | no, but translate the new code |
| 2026-12-26 | P1.9 | products.md, experiences.md | MarocSphere can hide a listing: it leaves the lists and its page answers the same `404` as one that is not published | no |
| 2026-12-26 | P1.9 | notifications.md | Two more kinds, for artisans and guides: `PROVIDER_LISTING_HIDDEN`, `PROVIDER_LISTING_SHOWN`; `refType` can be `PRODUCT` or `EXPERIENCE` | no |
| 2026-12-26 | P1.1 | my-addresses.md | `data.account` has two more fields: `emailUndeliverableAt`, `emailUndeliverableReason` | no |
| 2026-12-26 | P1.15 | itineraries.md | Two saves of an itinerary at the same moment: one answers `409 CONFLICT` (was `500`) | no |
| 2026-12-25 | P1.0 | sign-in-and-account.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | notifications.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | support-chat.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | platform-review.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | sign-up.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | my-addresses.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | products.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | artisans-and-guides.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | experiences.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | landmarks.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | platform-reviews.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | bookings.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | cart-and-checkout.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | orders.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | favorites.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | reviews.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | messages.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | itineraries.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | assistant.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | exchange-rates.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | basics.md | Corrected: a `DMC`'s sign-in, wrong parameters in the address, times with more or fewer decimals | no |
| 2026-12-25 | — | basics.md | Folder created with the basics | no |
