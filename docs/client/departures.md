# Departures

> For: the landing site (visitors and clients). Added 2026-12-30 (D-213).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A certified guide or a cooperative offers an outing or a workshop of one to three days on a fixed date: a programme, a price per
person, a minimum and a maximum. Neither the transport nor the nights are part of it: say so on the page.

- Travellers who do not know each other join, alone or for several people (8 at most).
- **The one who completes the minimum confirms it.** It then stays confirmed, even if someone leaves.
- The day after `decideBy`, one that still has too few people **is cancelled by itself** and everyone in it is told.
- **No money moves on MarocSphere.** The price is paid to the host on the spot. Never show a payment screen for it.

A traveller reads how many people come, never who. Joining is for people of 18 or older and needs a
[confirmed address](email-verification.md).

**Screens that need it:** the list with its filters, one departure, "my departures", a block on the home page, on a guide's page and on
a cooperative's.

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

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/public/departures` | Those to come, the first to leave first; full ones stay in it. Paged. Filters: `city` (without case or accents), `from`, `to` (one day at least is in between), `language`, `guideId`, `cooperativeId` | `200`, departures |
| `GET /api/public/departures/{id}` | One that is to come | `200`, a departure |
| `GET /api/client/departures` | Those the client is in, the ended and cancelled ones too. Not paged | `200`, departures |
| `GET /api/client/departures/{id}` | One, with `mine`; who joined it also reads an ended or cancelled one | `200`, a departure |
| `POST /api/client/departures/{id}/seat` | Joins: `people` (1 to 8, the client included), `note` for the host (500 characters, may be null), `adult: true` | `200`, the departure |
| `DELETE /api/client/departures/{id}/seat` | Gives the places back, until it starts. To change how many, give them back and join again | `200` |

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | No such departure, or it is over, cancelled or not on the site |
| `EMAIL_NOT_VERIFIED` | 403 | [Confirm the address first](email-verification.md) |
| `DEPARTURE_FULL` | 409 | Not that many places left |
| `DEPARTURE_CLOSED` | 409 | Cancelled, started, or the day to decide is over |
| `DEPARTURE_JOIN_REFUSED` | 409 | Support took them out |
| `DEPARTURE_JOIN_LIMIT_REACHED` | 409 | They are in 10 departures to come |

**Notifications** ([notifications.md](notifications.md)): the `CLIENT_DEPARTURE_…` kinds open the departure, `data.departureId`. A mail
also tells that it is confirmed or cancelled; its button opens `/departures/{id}`: keep this address.
