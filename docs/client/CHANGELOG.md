# Changelog

Every change to this folder, newest first. **Breaking** means code that works today must
change.

| Date | Task | Document | What changed | Breaking |
|---|---|---|---|---|
| 2026-12-30 | D-217 | partner-space.md | `POST /api/public/network/applications`: ask to work with MarocSphere. A sixth kind, `COOPERATIVE`, and `cooperativeId` on `me`. A page "work with us" to build | no |
| 2026-12-30 | D-217 | assistant.md | `links`: the kinds `DEPARTURE`, `TRAVEL_GROUP` and `PASSPORT`, and five more pages. Give them their address | no |
| 2026-12-30 | D-216 | partner-space.md, departures.md | New document: the private page of a partner. On a departure: `seller`, `paused`, `?via=` with `via` and `shareName` when joining, a review and the agency's receipt afterwards | no |
| 2026-12-30 | D-215 | passports.md | New document: the page an object's QR code opens. Page to build | no |
| 2026-12-30 | D-214 | departures.md | A waiting list (`waitlist` when joining, `waitable`, `mine.status` `WAITING`), "do you still come?" three days before (`mine.askedToConfirm`, `POST …/{id}/seat/coming`); `CONFIRMED` is shown as "Guaranteed"; `decideBy` is earlier | no |
| 2026-12-30 | D-214 | notifications.md | Two more kinds, `CLIENT_DEPARTURE_PLACE_FOUND` and `CLIENT_DEPARTURE_STILL_COMING`: translate them | no |
| 2026-12-30 | D-214 | travel-groups.md | A discussion is erased 90 days after the trip: say it | no |
| 2026-12-30 | D-213 | departures.md | New document: a guide or a cooperative opens a departure on a fixed date, travellers join, it leaves once enough people are in; nothing is paid online. Pages to build: the list, one departure at `/departures/{id}`, "my departures", a block on the home page, on a guide's page and on a cooperative's | no |
| 2026-12-30 | D-213 | travel-groups.md | A change of city or dates asks the members whether they still come (`changeToAccept` on a group and on a member, `POST …/{id}/change/accept`); the organiser can give the group to a member (`POST …/{id}/members/{memberId}/organiser`) | no |
| 2026-12-30 | D-213 | notifications.md, email-verification.md | Four more `TRIP_…` kinds and three `CLIENT_DEPARTURE_…`: translate them. `TRIP_HIDDEN` and `TRIP_SHOWN` go to every member. Joining a departure needs a confirmed address | no |
| 2026-12-30 | D-212 | travel-groups.md | New document: clients open a group for a trip, others join, they talk, vote on the stops and a guide. Pages to build: the list, a group, "new group", "my groups", a block on the home page | no |
| 2026-12-30 | D-212 | notifications.md, reports.md, email-verification.md | Eight kinds `TRIP_…` that open the group; two more `itemType`, `TRIP` and `TRIP_MESSAGE`; joining and writing need a confirmed address | no |
| 2026-12-30 | D-211 | cooperatives.md | New document: the cooperatives have a page: story, artisans, products, workshops, licences declared or verified. Pages to build: the list with its map, one cooperative | no |
| 2026-12-30 | D-211 | artisans-and-guides.md, sign-up.md | `cooperative` has a new field, `hasPage`: link its name to its page when it is true | no |
| 2026-12-30 | D-211 | sitemap.md | One more `type`, `COOPERATIVE` | no |
| 2026-12-30 | D-211 | assistant.md | One more `kind` in `links`, `COOPERATIVE` | no |
| 2026-12-30 | D-210 | assistant.md | A reply has a new field, `links`: the items, the interest groups and the client's own pages it can open | no |
| 2026-12-30 | P6.1 | community.md | New document: travellers post text and photos, like, share, join interest groups, block a person. Everybody reads. Pages to build: the feed, a post (made on the server, for shared links), the groups, "new post", "my posts" | no |
| 2026-12-30 | P6.1 | reports.md | One more `itemType`, `POST` | no |
| 2026-12-30 | P6.1 | notifications.md | New kinds `CLIENT_POST_HIDDEN` and `CLIENT_POST_SHOWN`: translate them, they open "my posts" | no |
| 2026-12-30 | P6.1 | email-verification.md | A client's post waits for a confirmed address too | no |
| 2026-12-30 | P6.1 | basics.md | `disabled` can hold `COMMUNITY`; the limits of the posts, the likes and the uploads | no |
| 2026-12-29 | D-209 | assistant.md, basics.md | Messages to the assistant are also limited to 10 a day: `429 RATE_LIMITED` with a wait of hours | no |
| 2026-12-29 | D-208 | assistant.md | A reply has a new field, `products`: the cards of the products it proposes | no |
| 2026-12-29 | D-207 | itineraries.md | A trip can be shared by a link: `POST` and `DELETE /api/client/itineraries/{id}/share`, `GET /api/public/itineraries/{token}`, new field `shareToken` | no |
| 2026-12-29 | P4.3 | sign-up.md | `artisan.craftCategory` is a code of a list of 14 crafts, no longer a free text | yes: the form sends the codes; the French words are refused with `400 REQUEST_MALFORMED` |
| 2026-12-29 | P4.3 | artisans-and-guides.md | `craftCategory` and the choices of the craft filter are codes; the list, with suggested texts in English, French and Arabic. The favorites show the same artisan | yes: show the translation of the code, filter with the code; another text is refused with `400 REQUEST_MALFORMED` |
| 2026-12-29 | P5.2 | photos.md | New document: the three sizes of a photo (480, 960, 1600 pixels wide) and how to give them to the browser with `srcset`. One shared photo component to build | no |
| 2026-12-29 | P5.2 | products.md, experiences.md, favorites.md, cart-and-checkout.md | `coverSizes` beside each `coverUrl` and `images[].sizes`: a photo in three sizes. `url` and `coverUrl` now give a WebP of at most 1600 pixels | no |
| 2026-12-29 | P2.2 | cart-and-checkout.md | A quote to an address abroad may have a new `problem`, `NO_CUSTOMS_DATA`, on the group and on each product concerned (`items[].problem`, new) | yes: add its text in fr, en and ar before this version of the API, or the page shows a raw key |
| 2026-12-29 | P4.4 | sitemap.md | New document: `GET /api/public/sitemap/{type}` gives the pages search engines should know, with the date of their last change. To build: `sitemap.xml` written by the site's server, refreshed every hour | no |
| 2026-12-29 | P3.4 | reports.md | New document: a client reports a product, an experience, an artisan, a guide, a review or a message with `POST /api/account/reports`. A "Report" entry on each and one dialog to build | no |
| 2026-12-29 | P3.4 | notifications.md | New kind `REPORT_DECIDED`, one text per `data.outcome`: translate it. It opens nothing | no |
| 2026-12-29 | P3.4 | basics.md | Limit of the reports: 10 an hour | no |
| 2026-12-29 | P5.1 | security-headers.md | New document: the Content-Security-Policy of each app, `Permissions-Policy`, https only (HSTS), and the report of what is blocked. The landing site must ship its icons itself, give Angular's inline scripts a nonce, then send the policy | no |
| 2026-12-29 | P5.1 | error-reports.md | Also report what the Content-Security-Policy blocks | no |
| 2026-12-28 | D-204 | artisans-and-guides.md, assistant.md | New field `visitPoint` (artisans, guides), `null` when not shown; the assistant's `places` have two more fields, `directions` and `hours` | no |
| 2026-12-28 | D-203 | assistant.md | The assistant knows the last trip it drafted ("change day 2"). Sending a message is limited to 10 a minute: `429 RATE_LIMITED` | no |
| 2026-12-28 | D-203 | basics.md | Limit of the messages to the assistant | no |
| 2026-12-28 | P2.6 | notifications.md | New kind `CLIENT_BOOKING_REMINDER`, 24 hours before a session: translate it. Clients also get one email inviting them to review an artisan or a guide | no |
| 2026-12-28 | P2.6 | bookings.md | New field `provider.phone`, given once the booking is confirmed | no |
| 2026-12-28 | P2.6 | email-preferences.md | The `reviews` switch also stops the invitation to review: clients need the switch too | no |
| 2026-12-28 | P2.7 | platform-review-prompt.md | New document: `GET /api/client/platform-review/prompt` says when to ask a client to review MarocSphere, `POST …/later` puts it off for 14 days. The sign-in page must stop opening the window | no |
| 2026-12-28 | P2.7 | reviews.md, orders.md | `GET /api/client/reviews` takes `targetType` and `targetId`; closed accounts left the list of who to review. To build: that list in the profile, "Review this artisan" on a delivered order | no |
| 2026-12-28 | P2.7 | platform-review.md | After a deletion, a client is not asked for another review for 14 days. Corrected: deleting a review that does not exist answers `404 NOT_FOUND`, as it always did | no |
| 2026-12-28 | P2.8 | experiences.md, artisans-and-guides.md | New: `GET /api/public/experiences/filters`, `/api/public/artisans/filters` and `/api/public/guides/filters` give the choices of each filter, with the number of results. The city and craft filters ignore accents for artisans and guides too | no |
| 2026-12-28 | P2.8 | products.md, experiences.md, favorites.md | `ratingAverage` and `ratingCount` are gone from products and experiences (always `0`), and `sort=rating` is refused | yes, remove them; show the artisan's or the guide's rating |
| 2026-12-28 | P2.8 | products.md, favorites.md | A product's `artisan` has two more fields: `ratingAverage`, `ratingCount` | no |
| 2026-12-28 | P2.8 | products.md | A price range without `offering` finds a product by its sale price or by its workshop's price | no |
| 2026-12-27 | P1.5 | change-of-email.md | New document: a person changes the address of their account with a link sent to the new one. A form in the profile and the page `/change-email` to build, **online before this version of the API** | no |
| 2026-12-27 | P1.5 | sign-in-and-account.md, password-reset.md, email-verification.md | The email can be changed; a new password cancels a change that waits; a wrong address is corrected with a change | no |
| 2026-12-27 | P1.5 | basics.md | Limits of the change of address | no |
| 2026-12-27 | P1.13 | error-reports.md | New document: each app reports its unexpected errors to `POST /api/public/error-reports` | no |
| 2026-12-27 | P1.13 | basics.md | Limits of the error reports | no |
| 2026-12-27 | P1.14 | assistant.md | The assistant can be off: hide it when `disabled` holds `ASSISTANT`; its routes then answer `503 ASSISTANT_DISABLED`. Until the site does it, the client's home shows an assistant that never answers while it is off | no |
| 2026-12-27 | P1.14 | basics.md | `GET /api/public/platform` has a new list, `disabled`: what the owner turned off, for the app to hide. The section is now called "What this deployment runs" | no |
| 2026-12-27 | P1.4 | email-verification.md | New document: a new account confirms its address with a link by mail. Page `/verify-email` to build, **online before this version of the API**, and a banner | no |
| 2026-12-27 | P1.4 | bookings.md, cart-and-checkout.md, messages.md | Booking, paying, starting a conversation and sending a message answer `403 EMAIL_NOT_VERIFIED` until the address is confirmed | yes, handle the new error and offer "Send again" |
| 2026-12-27 | P1.4 | sign-in-and-account.md, sign-up.md, my-addresses.md | New field `emailVerifiedAt` in the account | no |
| 2026-12-27 | P1.4 | password-reset.md | A password reset confirms the address too | no |
| 2026-12-27 | P1.4 | basics.md | Limits of the confirmation | no |
| 2026-12-27 | P1.3 | password-reset.md | New document: ask for a link by email, choose a new password. Two pages to build, `/reset-password` is the address in the mail | no |
| 2026-12-27 | P1.3 | sign-in-and-account.md | An email tells the person that their password was changed; a password reset ends the wait after wrong passwords | no |
| 2026-12-27 | P1.3 | basics.md | Limits of the password reset | no |
| 2026-12-26 | P1.2 | email-preferences.md | New document: two switches for the emails about reviews and messages, and the link of a mail that switches one off. The page `/stop-emails` must be online before this version of the API | no |
| 2026-12-26 | P1.2 | notifications.md | Which kinds also send an email, the email of a client who cancels and is refunded, and the pages their buttons open; corrected: a support agent does receive `MESSAGE_RECEIVED` | no |
| 2026-12-26 | P1.2 | basics.md | "Limits": the link that stops a kind of email, 30 in 10 minutes per internet address | no |
| 2026-12-26 | P1.10 | basics.md | New section "Limits": a few routes answer `429 RATE_LIMITED` past a limit, with the seconds to wait in `details.retryAfterSeconds` and `Retry-After` | no |
| 2026-12-26 | P1.10 | sign-in-and-account.md | Sign-in: a growing wait after three wrong passwords, `429 RATE_LIMITED`; password change: 10 tries an hour | no |
| 2026-12-26 | P1.10 | artisans-and-guides.md, bookings.md, experiences.md, landmarks.md, messages.md, platform-review.md, platform-reviews.md, products.md, reviews.md, sign-up.md, support-chat.md | The limit of each limited route, and its `429 RATE_LIMITED` | no |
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
