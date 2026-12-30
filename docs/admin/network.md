# The partners around a departure

> For: the admin dashboard. Added 2026-12-30 (D-216).
> Sign-in, the response format, errors and paging: [basics.md](basics.md). What partners see: `docs/client/partner-space.md`.

## What it does

Hosts of riads, ambassadors, showcases, animators, cooperatives and licensed agencies work around the [departures](departures.md) without an account:
staff write them and send them a private link.

- **An agency sells only when staff saw its licence** (`licenceVerifiedOn`) and it agreed itself. Another price, agency or amount: it agrees again.
- **An animator receives a group only once trained** (`trainedOn`). An attestation, never "certified": they do not guide.
- **`PROPOSER` and `PLATFORM` stay at 0** until the ministry has answered in writing (`commissionsAllowed`, a setting of the server).
- A report stops nothing by itself. Staff look, and may pause the departure meanwhile.

**Permissions:** reading `COOPERATIVES_VIEW`, writing `COOPERATIVES_EDIT`; pausing `COMMUNITY_MODERATE`.

**Screens that need it:** the partners, one partner with its link shown once, the shares on a departure's page, the reports, the results.

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/admin/network/partners` | Paged, the last first. `q` (name, city, code), `kind` | `200`, partners |
| `GET …/partners/{id}` | One | `200` |
| `GET …/applications` | Those who ask to work with MarocSphere (D-217), the first first, paged: `id`, `kind`, `name`, `city`, `contact`, `licenceNumber`, `message` (the last two may be null), `createdAt` | `200` |
| `POST …/applications/{id}/accept` | They become a partner; `cooperativeId` for a `COOPERATIVE`. A licence they wrote still has to be seen. What they wrote is erased | `200`, the partner |
| `DELETE …/applications/{id}` | Not for now: what they wrote is erased. Answer them first | `200` |
| `POST …/partners` | `kind` (`HOST`, `AMBASSADOR`, `SHOWCASE`, `ANIMATOR`, `COOPERATIVE`, `AGENCY`: never changes), `cooperativeId` (a cooperative's page on the site, else null) and `partner`: `name` (80), `city` (80), `contact` (120, or null), `licenceNumber` (60) and `licenceVerifiedOn` (an agency's, or null), `trainedOn` (an animator's, or null). It gets its `code` | `201`, the partner |
| `PUT …/partners/{id}` | The `partner` fields alone. Another licence number has to be seen again, on another day | `200` |
| `POST …/partners/{id}/key` | A new secret, `key`: **the only time it is read**. The link is `{site}/partner-space#key={key}`; the one before stops | `200` |
| `POST …/partners/{id}/suspend`, `…/resume` | `text`: why. The link and the code stop at once | `200` |
| `GET …/departures/{id}` | Who sells a departure and how the price is shared | `200`, see below |
| `PUT …/departures/{id}` | `agencyId`, `animatorId` (or null), `shares`: `role` once each, `amount` in centimes, `per` (`GROUP`, `PERSON`), `shown` (they agreed that travellers read it) | `200`, the same |
| `GET …/reports` | Paged, the last first. `open=true`: those to look at | `200`, reports |
| `POST …/reports/{id}/close` | `text`: what was found and decided | `200` |
| `GET …/results?from=&to=` | Of the departures whose first day is between the two, a year at most | `200` |
| `POST /api/admin/departures/{id}/pause`, `…/resume` | Off the site and on it again; who joined keeps their places | `200`, as in [departures.md](departures.md) |

A partner also has `id`, `code`, `cooperativeId` (or null), `hasLink`, `linkMadeAt`, `suspendedAt`, `suspendedReason`, `createdAt` (all but the first three may be null, `createdAt` excepted).

**The sale of a departure**: `agency`, `animator` (partners, or null), `accepted`, `acceptedAt`, `shares` (with `paidOn`, or null), `atMinimum` and `atMaximum`
(`people`, `income`, `paidOut`, `left`: below 0 the price is too low), `commissionsAllowed`, `seats` (`seatId`, `proposerName`, `present`, `review`; all but the first may be
null), `receipts` (the cancelled ones too).

**A report**: `id`, `partnerId`, `partnerName`, `partnerKind`, `departureId`, `departureTitle`, `departureDate`, `departurePaused`, `text`, `createdAt`, `closedAt` and `answer` (or null).

**The results**: `departures`, `guaranteed`, `cancelled`, `people`, `present`, `sharesToPay` and `sharesPaid` (of those that left with an agency), `receipts`, `received`
(centimes), `reviews`, `averageRating` (or null), `priceDifferences` (did not pay the price of the page), `openReports` (all), `passports` (published in between),
`partners` (`id`, `name`, `kind`, `departures`, `people`, `present`).

## Errors

| Code | Status | When |
|---|---|---|
| `NETWORK_COMMISSION_NOT_ALLOWED` | 409 | `PROPOSER` or `PLATFORM` above 0 |
| `NETWORK_PARTNER_NOT_READY` | 409 | Suspended, licence not seen, or not trained |
| `CONFLICT` | 409 | The agency already gave receipts, or it changed meanwhile |
| `DEPARTURE_CLOSED` | 409 | Pausing one that is cancelled or started |
| `VALIDATION_ERROR` | 400 | A day to come, a role twice, more than a year |
