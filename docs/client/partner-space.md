# The private page of a partner

> For: the landing site. Added 2026-12-30 (D-216).
> The response format and errors: [basics.md](basics.md).

## What it does

The host of a riad, an ambassador, a showcase, an animator, a cooperative or a licensed agency works around the [departures](departures.md)
without an account. Staff write them and give them a link, `/partner-space#key=…`.

- **The secret stays after the `#`** and goes in the header `X-Partner-Key` of each call: never in the address of a call, never in a message
  or a link to share, never in a log.
- Who proposes (`HOST`, `AMBASSADOR`, `SHOWCASE`) shares `/departures/{id}?via={code}`. The code is public.
- **MarocSphere writes to nobody for them**: the page prepares a text, they send it. If they are paid, the text says so.
- A traveller's first name is given to them only when that traveller agreed.
- An `ANIMATOR` receives the group in the workshop. Never write that they guide, or that they are certified.
- A `COOPERATIVE` (D-217) receives the departures of its page on the site: it reads who comes and notes who came.
- MarocSphere takes no money: the agency writes what it received and paid.

**Screens that need it:** a public page that says what each one does and lets them ask (guides and artisans open an account instead), the private page, on a phone first and not for search engines.

## Routes

| Route | Who | What it does | Answer |
|---|---|---|---|
| `GET /api/public/network/codes/{code}` | everybody | Who proposes with this code: `code`, `name`, `kind` | `200`; `404` when nobody does |
| `POST /api/public/network/applications` | everybody | Asks to work with MarocSphere (D-217): `kind`, `name` (80), `city` (80), `contact` (120), and `licenceNumber` (60, an agency's) and `message` (1,000), or null. Staff answer; what was written is erased with the answer. 10 an hour per address, with the sign-ups | `200` |
| `GET /api/public/network/me` | all partners | `name`, `city`, `kind`, `code`, `licenceNumber` and `cooperativeId` (or null), `departures`, `people` (joined), `present` (came) | `200` |
| `GET …/departures` | all partners | Who proposes: those to come in their city (everywhere for a showcase) and those of the last 30 days they sent someone to. An animator or a cooperative: theirs until a week after. An agency: those staff gave it until 90 days after | `200`, a list |
| `POST …/departures/{id}/accept` | agency | Agrees to sell it at this price with these shares. Another price or share, and it has to agree again | `200`, the departure |
| `PUT …/departures/{id}/seats/{seatId}/presence` | animator, cooperative, agency | `people`: how many came, 0 to their places, from the day until a week after | `200`, the departure |
| `POST …/departures/{id}/seats/{seatId}/receipt` | agency | `people`: how many paid. From the day of a departure that left | `200`, the departure |
| `POST …/receipts/{id}/cancel` | agency | `text`: why. It stays in the list; another can be given | `200` |
| `PUT …/departures/{id}/shares/{role}` | agency | `paidOn`: the day it paid this one, or null | `200`, the departure |
| `POST …/departures/{id}/reports` | all partners | `text` (1,000 characters): staff look at it. It stops nothing by itself | `200` |

## A departure of the page

| Field | Type | Meaning |
|---|---|---|
| `departure` | object | As in [departures.md](departures.md) |
| `accepted` | boolean | The agency sells it at today's price |
| `people` | integer | Of the travellers listed who are in it |
| `travellers` | array | `seatId`, `name` (null when not agreed, or the account is closed), `people`, `status` (`JOINED`, `WAITING`), `present` (null while nobody said), `receipt` (or null; the agency's page only). Who proposes reads those of their code only |
| `shares` | array | `role` (`GUIDE`, `WORKSHOP`, `ANIMATOR`, `AGENCY`, `PROPOSER`, `PLATFORM`), `amount` (centimes), `per` (`GROUP`, `PERSON`), `shown`, `paidOn` (or null). The agency reads all, the others their own |
| `cancelledReceipts` | array | The agency's |
| `reviews` | array | `rating`, `text` (or null), without a name; who proposes reads those the traveller gave them |

**A receipt**: `id`, `number`, `title`, `agencyName`, `licenceNumber`, `people`, `pricePerPerson`, `total`, `currency`, `lines` (`role`, `name` or null,
`amount`, `per`), `issuedAt`, `cancelledAt` and `cancelReason` (or null). The line of who proposed is always there, even at 0; the others only when they
agreed. Say that it does not replace the agency's invoice.

## Errors

| Code | Status | When |
|---|---|---|
| `NETWORK_KEY_INVALID` | 403 | No key, an old one, or the partner is suspended: ask the team for another link |
| `AUTH_FORBIDDEN` | 403 | Not this partner's work |
| `NETWORK_NOT_ACCEPTED` | 409 | The agency agrees first |
| `NETWORK_RECEIPT_EXISTS` | 409 | Cancel the one there is |
| `DEPARTURE_NOT_YET`, `DEPARTURE_CLOSED` | 409 | Before the day, or not a departure that left |
| `NOT_FOUND` | 404 | Not on this page |
