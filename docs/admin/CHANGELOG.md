# Changelog

Every change to this folder, newest first. **Breaking** means code that works today must
change.

| Date | Task | Document | What changed | Breaking |
|---|---|---|---|---|
| 2026-12-30 | D-217 | statistics.md | New call `GET /api/admin/stats/todo`: what waits for the member, and the next departures. To show first on the dashboard | no |
| 2026-12-30 | D-217 | network.md | Applications to become a partner: read, accept, decline. A sixth kind, `COOPERATIVE`, with `cooperativeId`. Pages to complete | no |
| 2026-12-30 | D-216 | network.md, departures.md | New document: the partners around a departure, their private links, the agency that sells, the price shares, the reports, the results; a departure can be paused (`paused`). Pages to build | no |
| 2026-12-30 | D-215 | passports.md | New document: write the passport of an object, publish it, print its QR code. Pages to build | no |
| 2026-12-30 | D-214 | departures.md | The last day to join is at least 3 days before a one-day outing, 8 before a longer one. Seats: `WAITING` and `comingAt` | no |
| 2026-12-30 | D-214 | travel-groups.md | A discussion is erased 90 days after the trip | no |
| 2026-12-30 | D-214 | notifications.md | Two more kinds of the landing site: nothing to do | no |
| 2026-12-30 | D-213 | departures.md | New document: approve a guide's first departure, keep those of the cooperatives, cancel one. Pages to build | no |
| 2026-12-30 | D-213 | notifications.md | The kinds `TRIP_…` and `…_DEPARTURE_…` of the other apps: nothing to do | no |
| 2026-12-30 | D-212 | travel-groups.md | New document: the travellers' groups: see, invite, take out, hide. Page to build | no |
| 2026-12-30 | D-212 | report-cases.md | Two more `itemType`, `TRIP` and `TRIP_MESSAGE`: translate them | no |
| 2026-12-30 | D-211 | cooperatives.md | A cooperative has a page on the site: staff write it, add its cover and its licences, verify them, publish it. The list has a new field, `publishedAt` | no |
| 2026-12-30 | P6.1 | community-management.md | New document: staff hide a post with a reason, show it again, and keep the interest groups. Pages to build | no |
| 2026-12-30 | P6.1 | report-cases.md | One more `itemType`, `POST`; a post can be `HIDDEN` by its reports before staff decide, and dismissing shows it again | no |
| 2026-12-30 | P6.1 | staff-and-permissions.md | Three more permissions: `COMMUNITY_VIEW`, `COMMUNITY_MODERATE`, `COMMUNITY_GROUPS_EDIT` | no |
| 2026-12-30 | P6.1 | email-verification.md | A client's post waits for a confirmed address too | no |
| 2026-12-30 | P6.1 | notifications.md, basics.md | Two kinds for clients, nothing to do here; `disabled` can hold `COMMUNITY` | no |
| 2026-12-29 | P4.3 | artisan-accounts.md | `craftCategory` is a code of a list of 14 crafts, no longer a free text; the list, with suggested texts in English and French | yes: a list in place of the text field, translated also in the accounts list; another text is refused with `400 REQUEST_MALFORMED` |
| 2026-12-29 | P4.3 | statistics.md | The keys of `artisanCrafts` are codes | yes: show their translation in the chart |
| 2026-12-29 | P5.2 | photos.md | New document: the three sizes of a photo (480, 960, 1600 pixels wide) and how to give them to the browser with `srcset`. One shared photo component to build | no |
| 2026-12-29 | P5.2 | listing-moderation.md | `sizes` on each image and `coverSizes` beside `coverUrl`: show `card` in the lists | no |
| 2026-12-29 | P2.2 | listing-moderation.md | A product's `sale` has its customs data, `sale.customs`: show it. A published product may have `publishProblems` | no |
| 2026-12-29 | P3.4 | report-cases.md | New document: the items people reported, `/api/admin/report-cases`: list, one case, the conversation of a reported message, dismiss, hide, suspend. The pages to build | no |
| 2026-12-29 | P3.4 | staff-and-permissions.md | Three more permissions: `REPORTS_VIEW`, `REPORTS_HANDLE`, `REPORTED_CONVERSATIONS_VIEW` | no |
| 2026-12-29 | P3.4 | audit-log.md | Each reading of a reported message or its conversation is an entry too, with the method `GET`: two sentences to add | no |
| 2026-12-29 | P3.4 | notifications.md | New kind `REPORT_DECIDED`, for clients, artisans and guides only: nothing to build | no |
| 2026-12-29 | P5.1 | security-headers.md | New document: the Content-Security-Policy of each app, `Permissions-Policy`, https only (HSTS), and the report of what is blocked. The production build must stop putting an inline script in `index.html`, or the policy removes the styles | no |
| 2026-12-29 | P5.1 | error-reports.md | Also report what the Content-Security-Policy blocks | no |
| 2026-12-28 | D-204 | artisan-accounts.md, guide-accounts.md | New field `visitPoint`: where travellers may come; only the artisan or the guide changes it | no |
| 2026-12-28 | P3.3 | statistics.md | New call: `GET /api/admin/stats/money`, the money of a period in total and per month, what partners are owed, the best sellers. Tiles, a month chart and its table to build on the overview | no |
| 2026-12-28 | P3.3 | staff-and-permissions.md | `STATS_VIEW` also shows the money of the platform: say so where it is given | no |
| 2026-12-28 | P3.3 | payments.md | New field `capturedAt`: when the client was charged | no |
| 2026-12-28 | P2.6 | payout-management.md | The artisan or guide is told when a payout is prepared, and when it is marked failed, **with the reason as typed**: say so next to that field | no |
| 2026-12-28 | P2.6 | notifications.md, email-preferences.md | New kinds and a new email, for clients, artisans and guides only: nothing to build | no |
| 2026-12-28 | P2.7 | review-moderation.md | A client whose review of MarocSphere is deleted is not asked for another one for 14 days | no |
| 2026-12-28 | P2.8 | listing-moderation.md | `ratingAverage` and `ratingCount` are gone from products and experiences: they were always `0` | yes, remove them where a screen shows them |
| 2026-12-27 | P1.5 | change-of-email.md | New document: a person changes the address of their account with a link sent to the new one. A form in the profile and the page `/change-email` to build, **online before this version of the API** | no |
| 2026-12-27 | P1.5 | sign-in-and-account.md, password-reset.md, email-verification.md | The email can be changed; a new password cancels a change that waits; a wrong address is corrected with a change | no |
| 2026-12-27 | P1.5 | basics.md | Limits of the change of address | no |
| 2026-12-27 | P1.13 | error-reports.md | New document: each app reports its unexpected errors to `POST /api/public/error-reports` | no |
| 2026-12-27 | P1.13 | basics.md | Limits of the error reports | no |
| 2026-12-27 | P1.14 | price-predictions.md | The predictions can be off: hide the page when `disabled` holds `PRICE_PREDICTIONS`; its routes then answer `503 PRICING_DISABLED`. Until the app does it, the page shows an error while they are off | no |
| 2026-12-27 | P1.14 | basics.md | `GET /api/public/platform` has a new list, `disabled`: what the owner turned off, for the app to hide. The section is now called "What this deployment runs" | no |
| 2026-12-27 | P1.4 | email-verification.md | New document: a new account confirms its address with a link by mail. Nothing to build here: staff accounts are confirmed when they are created | no |
| 2026-12-27 | P1.4 | email-delivery.md | New button: confirm an address by hand, `PUT /api/admin/accounts/{id}/email-verified` | no |
| 2026-12-27 | P1.4 | sign-in-and-account.md, client-accounts.md, artisan-accounts.md, guide-accounts.md, dmc-accounts.md, support-agents.md, staff-and-permissions.md | New field `emailVerifiedAt` in the account; a client, artisan or guide created by staff receives a link by mail | no |
| 2026-12-27 | P1.4 | password-reset.md | A password reset confirms the address too | no |
| 2026-12-27 | P1.4 | basics.md | Limits of the confirmation | no |
| 2026-12-27 | P1.3 | password-reset.md | New document: ask for a link by email, choose a new password. Two pages to build, `/reset-password` is the address in the mail | no |
| 2026-12-27 | P1.3 | sign-in-and-account.md | A new staff password has at least 12 characters (was 8), or `400 VALIDATION_ERROR`; an email tells the person that their password was changed; a password reset ends the wait after wrong passwords | yes, ask for 12 in the password form of the profile |
| 2026-12-27 | P1.3 | support-agents.md | The first password of a support agent has at least 12 characters (was 8), or `400 VALIDATION_ERROR` | yes, ask for 12 in the form that creates an agent |
| 2026-12-27 | P1.3 | basics.md | Limits of the password reset | no |
| 2026-12-26 | P1.2 | email-preferences.md | New document: two switches for the emails about reviews and messages, and the link of a mail that switches one off | no |
| 2026-12-26 | P1.2 | notifications.md | Which kinds also send an email, the email of a client who cancels and is refunded, and the pages their buttons open; corrected: a support agent does receive `MESSAGE_RECEIVED` | no |
| 2026-12-26 | P1.2 | basics.md | "Limits": the link that stops a kind of email, 30 in 10 minutes per internet address | no |
| 2026-12-26 | P1.10 | basics.md | New section "Limits": a few routes answer `429 RATE_LIMITED` past a limit, with the seconds to wait in `details.retryAfterSeconds` and `Retry-After` | no |
| 2026-12-26 | P1.10 | sign-in-and-account.md | Sign-in: a growing wait after three wrong passwords, `429 RATE_LIMITED`; password change: 10 tries an hour | no |
| 2026-12-26 | P1.10 | cooperatives.md, landmark-management.md | The limit of each limited route, and its `429 RATE_LIMITED` | no |
| 2026-12-26 | P1.11 | payout-management.md | Someone with `PAYOUTS_MANAGE` may exceptionally read a masked RIB (`masked: true`): the server cannot read it | no |
| 2026-12-26 | P1.9 | listing-moderation.md | New document: every product and experience, hide one with a reason, show it again | no |
| 2026-12-26 | P1.9 | staff-and-permissions.md | Two more permissions: `CATALOG_VIEW`, `CATALOG_MODERATE` | no |
| 2026-12-26 | P1.9 | statistics.md | A product or an experience hidden by staff is not counted as published | no |
| 2026-12-26 | P1.9 | notifications.md | Two more kinds, for artisans and guides: `PROVIDER_LISTING_HIDDEN`, `PROVIDER_LISTING_SHOWN`; `refType` can be `PRODUCT` or `EXPERIENCE` | no |
| 2026-12-26 | P1.1 | email-delivery.md | New document: an address that receives no mail, and how staff remove the mark | no |
| 2026-12-26 | P1.1 | client-accounts.md, artisan-accounts.md, guide-accounts.md, dmc-accounts.md, support-agents.md, staff-and-permissions.md | `account` has two more fields: `emailUndeliverableAt`, `emailUndeliverableReason` | no |
| 2026-12-26 | P1.15 | payments.md | An id filter that is not a valid id answers `400 VALIDATION_ERROR` (was `500`) | no |
| 2026-12-26 | P1.15 | payout-management.md | Earnings and payouts lists: an id filter that is not a valid id answers `400 VALIDATION_ERROR` (was `500`) | no |
| 2026-12-26 | P1.15 | statistics.md | Published products and experiences, and their categories, count only what visitors see on the marketplace: no deleted items, none of suspended artisans or of guides not shown | no |
| 2026-12-26 | P1.15 | landmark-management.md | Two saves of a landmark at the same moment: one answers `409 CONFLICT` (was `500`) | no |
| 2026-12-25 | P1.0 | sign-in-and-account.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | notifications.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | client-accounts.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | artisan-accounts.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | guide-accounts.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | dmc-accounts.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | support-agents.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | support-inbox.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | staff-and-permissions.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | audit-log.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | cooperatives.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | landmark-management.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | bookings-management.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | orders-management.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | payments.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | payout-management.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | review-moderation.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | price-predictions.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | statistics.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | basics.md | Corrected: a `DMC`'s sign-in, wrong parameters in the address, times with more or fewer decimals | no |
| 2026-12-25 | — | basics.md | Folder created with the basics | no |
