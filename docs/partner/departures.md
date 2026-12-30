# Departures

> For: the partner dashboard, guides only. Added 2026-12-30 (D-213).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A certified guide or a cooperative offers an outing or a workshop of one to three days on a fixed date: a programme, a price per
person, a minimum and a maximum. Neither the transport nor the nights are part of it: say so on the page.

- Travellers who do not know each other join, alone or for several people (8 at most).
- **The one who completes the minimum confirms it.** It then stays confirmed, even if someone leaves.
- The day after `decideBy`, one that still has too few people **is cancelled by itself** and everyone in it is told.
- **No money moves on MarocSphere.** The price is paid to the host on the spot. Never show a payment screen for it.

Only a certified guide who is available opens one. **Staff read a guide's first one** (`PROPOSED`) before it is on the site; the next
are on it at once. The days of a departure are kept in the guide's calendar: nobody books them then, and it cannot be opened over a
booking. Once someone joined, the dates, the city, the price and the minimum no longer change.

**Screens that need it:** the list, the form, one departure with who comes, "leave with fewer people" and "cancel".

## A departure

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `host` | object | no | `type` (`GUIDE`, `COOPERATIVE`), `id` (of the guide or the cooperative), `name`, `city` (both may be null), `onSite` (their page can be opened) |
| `artisan` | object | yes | A cooperative's: `id` and `name` of its member who receives the travellers |
| `status` | string | no | `PROPOSED` (staff read it first), `OPEN` (it needs people), `CONFIRMED` (it leaves), `CANCELLED` |
| `title`, `description`, `city`, `meetingPoint` | string | no | Plain text: 80, 2,000, 80 and 200 characters at most |
| `startDate`, `startTime`, `endDate` | date, `09:00`, date | no | Morocco time; one to three days |
| `decideBy` | date | no | The last day to reach the minimum, at least two days before the first one |
| `minPeople`, `maxPeople`, `peopleCount` | integer | no | 30 at most |
| `pricePerPerson`, `currency` | integer, string | no | In centimes, `MAD`. **Paid to the host on the spot, never on MarocSphere** |
| `included` | string array | no | What the price pays, 1 to 12 lines |
| `programme` | array | no | `day` (from 1), `title`, `details` (may be null), day by day |
| `languages` | string array | no | `fr`, `en`, `ar`… |
| `joinable` | boolean | no | Places are left and it is still time |
| `past` | boolean | no | The last day is over |
| `mine` | object | yes | The reader's places: `status` (`JOINED`, `LEFT`, `REMOVED`), `people`, `note` |
| `cancelCause` | string | yes | `MINIMUM_NOT_REACHED`, `NOT_APPROVED`, `HOST`, `STAFF`, `HOST_LEFT`: translate it |
| `cancelReason` | string | yes | What the host or staff wrote |
| `createdAt` | string (UTC time) | no | When |

`mine` is always `null` here.

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/guide/departures` | Mine, the last to leave first. Paged | `200`, departures |
| `POST /api/guide/departures` | Opens one: `title`, `description`, `city`, `meetingPoint`, `startDate`, `startTime`, `endDate`, `decideBy`, `minPeople`, `maxPeople`, `pricePerPerson` (100 to 10,000,000 centimes), `included`, `programme` (`day`, `title`, `details`), `languages` (1 to 5). All are required, `details` excepted | `201`, the departure |
| `GET /api/guide/departures/{id}` | One of mine | `200`, a departure |
| `PUT /api/guide/departures/{id}` | Changes it, same body | `200`, the departure |
| `GET /api/guide/departures/{id}/seats` | Who comes: `id`, `name` (may be null), `people`, `note` (may be null), `status`, `since` | `200`, a list |
| `POST /api/guide/departures/{id}/confirm` | Leaves with fewer people than the minimum | `200`, the departure |
| `POST /api/guide/departures/{id}/cancel` | For good: `reason` (500 characters), which the travellers read | `200`, the departure |

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | Not one of mine |
| `EMAIL_NOT_VERIFIED` | 403 | [Confirm the address first](email-verification.md) |
| `DEPARTURE_HOST_NOT_LISTED` | 409 | Not certified, or not available |
| `PROVIDER_BUSY` | 409 | A booking or another departure on these days |
| `DEPARTURE_LOCKED` | 409 | Someone joined: these fields no longer change |
| `DEPARTURE_EMPTY` | 409 | Nobody to leave with |
| `DEPARTURE_CLOSED` | 409 | Cancelled, started, or the day to decide is over |
| `DEPARTURE_LIMIT_REACHED` | 409 | 10 departures to come already |

**Notifications** ([notifications.md](notifications.md)): the `PROVIDER_DEPARTURE_…` kinds open the departure, `data.departureId`.
