# Changelog

Every change to this folder, newest first. **Breaking** means code that works today must
change.

| Date | Task | Document | What changed | Breaking |
|---|---|---|---|---|
| 2026-12-30 | D-217 | departures.md | An artisan reads the departures they receive for their cooperative: `GET /api/artisan/departures`. A block on the dashboard | no |
| 2026-12-30 | D-216 | departures.md | `seller` (the agency that sells the departure and pays the guide) and `paused`: show them | no |
| 2026-12-30 | D-214 | departures.md | The last day to join is at least 3 days before a one-day outing, 8 before a longer one. Who comes: `WAITING` and `comingAt` | no |
| 2026-12-30 | D-214 | notifications.md | Two more kinds of the landing site: nothing to do | no |
| 2026-12-30 | D-213 | departures.md | New document: a certified guide opens a departure on a fixed date, travellers join, it leaves once enough people are in; nothing is paid online. Pages to build: the list, the form, one departure | no |
| 2026-12-30 | D-213 | notifications.md, email-verification.md | Five kinds `PROVIDER_DEPARTURE_…`: translate them, they open the departure. Opening one needs a confirmed address | no |
| 2026-12-30 | D-212 | notifications.md, reports.md, email-verification.md | The travel groups of the landing site: nothing to do | no |
| 2026-12-30 | P6.1 | notifications.md, reports.md | The posts of the travellers, on the landing site only: nothing to do here | no |
| 2026-12-30 | P6.1 | email-verification.md | A client's post waits for a confirmed address too | no |
| 2026-12-30 | P6.1 | basics.md | `disabled` can hold `COMMUNITY`, which this app does not show | no |
| 2026-12-29 | P4.3 | artisan-profile.md | `craftCategory` is a code of a list of 14 crafts, no longer a free text; the list, with suggested texts in English, French and Arabic | yes: a list in place of the text field, translated; another text is refused with `400 REQUEST_MALFORMED` |
| 2026-12-29 | P5.2 | photos.md | New document: the three sizes of a photo (480, 960, 1600 pixels wide) and how to give them to the browser with `srcset`. One shared photo component to build | no |
| 2026-12-29 | P5.2 | my-products.md, my-experiences.md | `sizes` on each image and `coverSizes` beside `coverUrl`. An upload lasts a few seconds more. Three new errors to translate: `UPLOAD_IMAGE_UNREADABLE`, `UPLOAD_IMAGE_TOO_MANY_PIXELS`, `UPLOAD_BUSY` | no |
| 2026-12-29 | P2.2 | my-products.md | Customs data on the sale option, `sale.customs`: required to publish, or to save a published product, when the artisan ships abroad | yes: the product form must send `sale.customs`, or it erases it and an artisan who ships abroad cannot publish. Online before this version of the API, or with it |
| 2026-12-29 | P2.2 | my-orders.md | New call: `GET /api/artisan/orders/{id}/commercial-invoice`, a PDF to print for a parcel sent abroad | no |
| 2026-12-29 | P3.4 | reports.md | New document: an artisan or a guide reports a review or a message received with `POST /api/account/reports`. A "Report" entry on each and one dialog to build | no |
| 2026-12-29 | P3.4 | notifications.md | New kind `REPORT_DECIDED`, one text per `data.outcome`: translate it. It opens nothing | no |
| 2026-12-29 | P3.4 | basics.md | Limit of the reports: 10 an hour | no |
| 2026-12-29 | P5.1 | security-headers.md | New document: the Content-Security-Policy of each app, `Permissions-Policy`, https only (HSTS), and the report of what is blocked. The production build must stop putting an inline script in `index.html`, or the policy removes the styles | no |
| 2026-12-29 | P5.1 | error-reports.md | Also report what the Content-Security-Policy blocks | no |
| 2026-12-28 | D-204 | artisan-profile.md, guide-profile.md | New: `PUT` and `DELETE /api/artisan/visit-point`, `/api/guide/visit-point`: where travellers may come, shown only if the partner agrees; new field `visitPoint` in the profile | no |
| 2026-12-28 | P2.6 | notifications.md | Four new kinds to translate: `PROVIDER_BOOKING_REMINDER`, `PROVIDER_ORDER_REMINDER`, `PROVIDER_PAYOUT_PREPARED`, `PROVIDER_PAYOUT_FAILED` | no |
| 2026-12-28 | P2.6 | my-bookings.md, my-orders.md | One reminder of a booking to answer, of an order to ship. The client now reads the phone number of the artisan or guide once the booking is confirmed: tell them | no |
| 2026-12-28 | P2.6 | earnings-and-payouts.md | The person is told when a transfer is prepared and when it failed: show `failureReason` on the payout | no |
| 2026-12-28 | P2.6 | email-preferences.md | What the `reviews` switch stops for clients; nothing changes for artisans and guides | no |
| 2026-12-28 | P2.7 | platform-review.md | After a deletion, a client is not asked for another review for 14 days. Corrected: deleting a review that does not exist answers `404 NOT_FOUND`, as it always did | no |
| 2026-12-28 | P2.8 | my-products.md, my-experiences.md | `ratingAverage` and `ratingCount` are gone from products and experiences: they were always `0` | yes, remove them where a screen shows them |
| 2026-12-27 | P1.5 | change-of-email.md | New document: a person changes the address of their account with a link sent to the new one. A form in the profile and the page `/change-email` to build, **online before this version of the API** | no |
| 2026-12-27 | P1.5 | sign-in-and-account.md, password-reset.md, email-verification.md | The email can be changed; a new password cancels a change that waits; a wrong address is corrected with a change | no |
| 2026-12-27 | P1.5 | basics.md | Limits of the change of address | no |
| 2026-12-27 | P1.13 | error-reports.md | New document: each app reports its unexpected errors to `POST /api/public/error-reports` | no |
| 2026-12-27 | P1.13 | basics.md | Limits of the error reports | no |
| 2026-12-27 | P1.14 | basics.md | `GET /api/public/platform` has a new list, `disabled`: what the owner turned off. Nothing of partner-dash is concerned today. The section is now called "What this deployment runs" | no |
| 2026-12-27 | P1.4 | email-verification.md | New document: a new account confirms its address with a link by mail. Page `/verify-email` to build, **online before this version of the API**, and a banner | no |
| 2026-12-27 | P1.4 | my-products.md, my-experiences.md, guide-profile.md | Publishing, and switching the private tour on, answer `403 EMAIL_NOT_VERIFIED` until the address is confirmed | yes, handle the new error and offer "Send again" |
| 2026-12-27 | P1.4 | sign-in-and-account.md, artisan-profile.md, guide-profile.md | New field `emailVerifiedAt` in the account | no |
| 2026-12-27 | P1.4 | password-reset.md | A password reset confirms the address too | no |
| 2026-12-27 | P1.4 | basics.md | Limits of the confirmation | no |
| 2026-12-27 | P1.3 | password-reset.md | New document: ask for a link by email, choose a new password. Two pages to build, `/reset-password` is the address in the mail | no |
| 2026-12-27 | P1.3 | sign-in-and-account.md | An email tells the person that their password was changed; a password reset ends the wait after wrong passwords | no |
| 2026-12-27 | P1.3 | basics.md | Limits of the password reset | no |
| 2026-12-26 | P1.2 | email-preferences.md | New document: two switches for the emails about reviews and messages, and the link of a mail that switches one off | no |
| 2026-12-26 | P1.2 | notifications.md | Which kinds also send an email, the email of a client who cancels and is refunded, and the pages their buttons open; corrected: a support agent does receive `MESSAGE_RECEIVED` | no |
| 2026-12-26 | P1.2 | basics.md | "Limits": the link that stops a kind of email, 30 in 10 minutes per internet address | no |
| 2026-12-26 | P1.10 | basics.md | New section "Limits": a few routes answer `429 RATE_LIMITED` past a limit, with the seconds to wait in `details.retryAfterSeconds` and `Retry-After` | no |
| 2026-12-26 | P1.10 | sign-in-and-account.md | Sign-in: a growing wait after three wrong passwords, `429 RATE_LIMITED`; password change: 10 tries an hour | no |
| 2026-12-26 | P1.10 | artisan-profile.md, client-messages.md, my-experiences.md, my-products.md, platform-review.md, support-chat.md | The limit of each limited route, and its `429 RATE_LIMITED` | no |
| 2026-12-26 | P1.11 | earnings-and-payouts.md | Saving the bank account refuses a mistyped RIB: `400 PAYOUT_ACCOUNT_RIB_INVALID` (it was accepted). One new code to translate | no |
| 2026-12-26 | P1.9 | my-products.md | MarocSphere can hide a product: new fields `hiddenAt`, `hiddenReason`; publishing it answers `409 PRODUCT_HIDDEN` | no |
| 2026-12-26 | P1.9 | my-experiences.md | MarocSphere can hide an experience: new fields `hiddenAt`, `hiddenReason`; publishing it answers `409 EXPERIENCE_HIDDEN` | no |
| 2026-12-26 | P1.9 | notifications.md | Two more kinds, for artisans and guides: `PROVIDER_LISTING_HIDDEN`, `PROVIDER_LISTING_SHOWN`; `refType` can be `PRODUCT` or `EXPERIENCE` | no |
| 2026-12-26 | P1.1 | artisan-profile.md, guide-profile.md | `account` has two more fields: `emailUndeliverableAt`, `emailUndeliverableReason` | no |
| 2026-12-25 | P1.0 | sign-in-and-account.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | notifications.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | support-chat.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | platform-review.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | artisan-profile.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | guide-profile.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | my-products.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | sustainability.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | my-experiences.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | availability.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | my-bookings.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | my-orders.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | reviews-received.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | client-messages.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | earnings-and-payouts.md | New document: the API as it already is | no |
| 2026-12-25 | P1.0 | basics.md | Corrected: a `DMC`'s sign-in, wrong parameters in the address, times with more or fewer decimals | no |
| 2026-12-25 | — | basics.md | Folder created with the basics | no |
