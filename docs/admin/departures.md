# Departures

> For: the admin dashboard. Added 2026-12-30 (D-213).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A certified guide or a cooperative offers an outing or a workshop of one to three days on a fixed date: a programme, a price per
person, a minimum and a maximum. Neither the transport nor the nights are part of it: say so on the page.

- Travellers who do not know each other join, alone or for several people (8 at most).
- **The one who completes the minimum confirms it.** It then stays confirmed, even if someone leaves.
- The day after `decideBy`, one that still has too few people **is cancelled by itself** and everyone in it is told.
- **Full, one can wait** (D-214). Places given back go at once to the first who waits and fits; they are told by mail.
- **Three days before, each traveller is asked whether they still come** (D-214). Who does not answer keeps their places: the host
  reads who said yes.
- What travellers wrote to the host is erased 90 days after the end.
- **No money moves on MarocSphere.** The price is paid to the host on the spot. Never show a payment screen for it.

A guide writes their own; staff **read a guide's first one** (`PROPOSED`) and approve it, or cancel it with a reason. A cooperative has
no account: staff open, change and confirm its departures, with the artisan who receives the travellers. That artisan's calendar is kept
for these days: agree with them first. Staff cancel any departure, and take a traveller out.

Reading needs `COMMUNITY_VIEW`; writing a cooperative's `COOPERATIVES_EDIT`; approving, cancelling and taking out
`COMMUNITY_MODERATE`.

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/admin/departures` | Every one, the last to leave first. Paged. `q` (title, city, description), `hostType`, `status`, `cooperativeId` | `200`, a list of `{departure, onSite}` |
| `GET /api/admin/departures/summary` | `proposed` (wait for staff), `open`, `confirmed`, `travellers`, `deciding` (too few people and a week or less), `cancelled` | `200` |
| `GET /api/admin/departures/{id}` | One | `200`, `{departure, onSite}` |
| `GET …/{id}/seats` | Who joined, those who left too: `seat` (`id`, `name`, `people`, `note`, `status`, `since`, `comingAt`), `userId`, `email` | `200`, a list |
| `POST /api/admin/departures` | A cooperative's: `cooperativeId` (its page is on the site), `artisanId` (one of its members), `departure` (`title`, `description`, `city`, `meetingPoint`, `startDate`, `startTime`, `endDate`, `decideBy`, `minPeople`, `maxPeople`, `pricePerPerson` (100 to 10,000,000 centimes), `included`, `programme` (`day`, `title`, `details`), `languages` (1 to 5)) | `201` |
| `PUT …/{id}` | Changes a cooperative's: the `departure` fields alone | `200` |
| `POST …/{id}/confirm` | A cooperative's leaves with fewer people | `200` |
| `POST …/{id}/approve` | A guide's first one goes on the site | `200` |
| `POST …/{id}/cancel` | Any, for good: `reason`, which the travellers and the guide read | `200` |
| `DELETE …/{id}/seats/{seatId}` | Takes a traveller out; they cannot join it again | `200`, the seats |

## A departure

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `host` | object | no | `type` (`GUIDE`, `COOPERATIVE`), `id` (of the guide or the cooperative), `name`, `city` (both may be null), `onSite` (their page can be opened) |
| `artisan` | object | yes | A cooperative's: `id` and `name` of its member who receives the travellers |
| `status` | string | no | `PROPOSED` (staff read it first), `OPEN` (it needs people), `CONFIRMED` (it leaves: show **Guaranteed**), `CANCELLED` |
| `title`, `description`, `city`, `meetingPoint` | string | no | Plain text: 80, 2,000, 80 and 200 characters at most |
| `startDate`, `startTime`, `endDate` | date, `09:00`, date | no | Morocco time; one to three days |
| `decideBy` | date | no | The last day to reach the minimum, at least 3 days before the first one, 8 when it lasts two or three days: it is then cancelled 48 hours, or a week, before |
| `minPeople`, `maxPeople`, `peopleCount` | integer | no | 30 at most |
| `pricePerPerson`, `currency` | integer, string | no | In centimes, `MAD`. **Paid to the host on the spot, never on MarocSphere** |
| `included` | string array | no | What the price pays, 1 to 12 lines |
| `programme` | array | no | `day` (from 1), `title`, `details` (may be null), day by day |
| `languages` | string array | no | `fr`, `en`, `ar`… |
| `joinable` | boolean | no | Places are left and it is still time |
| `waitable` | boolean | no | It is still time, with places or not: offer the waiting list when they are too few |
| `past` | boolean | no | The last day is over |
| `paused` | boolean | no | Staff took it off the site while they check something (D-216): `POST /api/admin/departures/{id}/pause` and `…/resume`, `COMMUNITY_MODERATE`. Who is in it stays in it |
| `seller` | object | yes | The agency that sells it: [network.md](network.md) |
| `mine` | object | yes | The reader's places: `status` (`JOINED`, `WAITING`, `LEFT`, `REMOVED`), `people`, `note`, `askedToConfirm` (ask "do you still come?") |
| `cancelCause` | string | yes | `MINIMUM_NOT_REACHED`, `NOT_APPROVED`, `HOST`, `STAFF`, `HOST_LEFT`: translate it |
| `cancelReason` | string | yes | What the host or staff wrote |
| `createdAt` | string (UTC time) | no | When |

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | No such departure, traveller or artisan; the cooperative has no page on the site |
| `DEPARTURE_GUIDE_ONLY` | 409 | Writing or confirming a guide's |
| `PROVIDER_BUSY` | 409 | The artisan has a booking or another departure on these days |
| `DEPARTURE_LOCKED` | 409 | Someone joined: the dates, the city, the price and the minimum no longer change |
| `DEPARTURE_EMPTY`, `DEPARTURE_CLOSED`, `DEPARTURE_LIMIT_REACHED` | 409 | Nobody joined; cancelled, started or too late; 10 to come already |
| `COOPERATIVE_IN_USE` | 409 | Deleting a cooperative with departures to come (`details.departureCount`) |
