# Travel groups

> For: the landing site (visitors and clients). Added 2026-12-30 (D-212).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A client opens a group for a trip: a city, dates, a number of places. Others ask to join, the organiser accepts. The members talk in
a **private discussion**, propose stops and guides, vote, and the organiser keeps what the group does. Each member copies the result
into their own [trips](itineraries.md). **Booking together does not exist yet**: each person books and pays for themselves.

Everybody reads the list, without who organises. Between travellers only a first name and an initial are shown ("Amina B."), never
an email, a phone or an account's id. Travel groups are for people of 18 or older, who say so when they open or join one. Opening,
asking, accepting an invitation and writing need a [confirmed address](email-verification.md).

When the community is off (`COMMUNITY` in `disabled`), every route here answers `503 COMMUNITY_DISABLED`.

**Screens that need it:** "Travel together" (the list and its filters), a group's page (about, discussion, itinerary, members), "new
group", "my groups", a block on the home page.

## The flow

1. **Find** → a visitor: `GET /api/public/community/trips`; a signed-in client: `GET /api/client/community/trips`.
2. **Ask** → the note and the box "I am 18 or older" → `POST …/{id}/requests`. `mine` becomes `REQUESTED`.
3. **Answer** → the organiser reads `GET …/{id}/members`, then `accept` or `decline`.
4. **Talk** → `GET …/{id}/messages`, then every few seconds the same with `after` = the last id. Show safety advice above the
   discussion: meet in a public place first, never send money, report what is not right.
5. **Choose** → a member proposes, all vote, the organiser keeps → `POST …/{id}/itinerary` copies it to the member's own trips.
6. **Report** → [reports.md](reports.md) with `itemType` `TRIP` (a group) or `TRIP_MESSAGE` (one message). **Block** →
   `POST …/{id}/members/{memberId}/block`: neither finds the groups of the other any more, and the blocker no longer reads their
   messages. They are not told.

## A group

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `title`, `description` | string | `description` | Plain text, 80 and 1,000 characters at most |
| `city` | string | no | As typed |
| `startDate`, `endDate` | date | no | `2027-03-14`; 30 days at most |
| `places`, `memberCount` | integer | no | Both count the organiser. Full when equal |
| `languages` | string array | no | `fr`, `en`, `ar`… maybe empty |
| `interestGroupId` | string | yes | One of the [interest groups](community.md) |
| `status` | string | no | `OPEN`, or `CLOSED` by its organiser |
| `past` | boolean | no | The last day is over |
| `organiser` | string | yes | "Amina B."; always `null` on the public routes, and for an account without a name |
| `mine` | string | yes | Where the reader stands: `REQUESTED`, `INVITED`, `MEMBER`, `DECLINED`, `LEFT`, `REMOVED`; `null`: never asked |
| `organisedByMe` | boolean | no | Offer "Edit", "Close" and the answers to the requests |
| `changeToAccept` | boolean | no | The city or the dates changed and this member has not said that they still come: ask them, "I still come" or "Leave" |
| `unread` | integer | no | A member's messages not read yet |
| `hiddenReason` | string | yes | For its members, when MarocSphere hid it: it can only be read |
| `createdAt` | string (UTC time) | no | When |

## Routes

Those of `/api/client` need a signed-in client.

| Route | What it does | Answer |
|---|---|---|
| `GET /api/public/community/trips` | The groups to join, the first to leave first. Paged. Filters: `city` (without case or accents), `from`, `to` (one day at least of the trip is in between), `language`, `interestGroupId` (id or slug) | `200`, groups |
| `GET /api/public/community/trips/{id}` | One that can be joined | `200`, a group |
| `GET /api/client/community/trips` | The same list and filters, with `organiser` and `mine` | `200`, groups |
| `GET /api/client/community/trips/mine` | Organised, joined, asked for or invited to, the ended ones too. Not paged | `200`, groups |
| `POST /api/client/community/trips` | Opens one: `title`, `description`, `city`, `startDate`, `endDate`, `places` (2 to 12), `languages` (5 at most), `interestGroupId`, `adult: true` | `201`, the group |
| `GET /api/client/community/trips/{id}` | One; who is in it also reads a closed or hidden one | `200`, the group |
| `PUT /api/client/community/trips/{id}` | The organiser changes it, same body | `200`, the group |
| `POST /api/client/community/trips/{id}/close` | The organiser ends it, for good | `200`, the group |
| `POST …/{id}/requests` | Asks to join: `note` (500 characters, may be null), `adult: true` | `200`, the group |
| `POST …/{id}/invitation/accept` | Says yes to an invitation of support: `adult: true` | `200`, the group |
| `POST …/{id}/change/accept` | A member still comes, after the city or the dates changed | `200`, the group |
| `POST …/{id}/members/{memberId}/organiser` | The organiser gives the group to a member, and may then leave | `200`, members |
| `DELETE …/{id}/membership` | Leaves, takes the request back, or refuses the invitation | `200` |
| `GET …/{id}/members` | The members, the organiser first; for the organiser, also the requests and the invitations | `200`, [members](#a-member) |
| `POST …/{id}/members/{memberId}/accept`, `…/decline` | The organiser answers a request | `200`, members |
| `DELETE …/{id}/members/{memberId}` | The organiser takes someone out, for good | `200`, members |
| `POST …/{id}/members/{memberId}/block` | Blocks this person | `200` |
| `GET …/{id}/messages` | Oldest first: the last 50, or `before` / `after` a message's id, `limit` 1 to 100. Marks as read, except with `before` | `200`, [messages](#a-message) |
| `POST …/{id}/messages` | Writes: `body`, 2,000 characters at most | `201`, the message |
| `GET …/{id}/proposals` | Those for the whole trip first, then day by day, the most wanted first | `200`, [proposals](#a-proposal) |
| `POST …/{id}/proposals` | Proposes: `day` (from 1, `null` for the whole trip), `kind` (`LANDMARK`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `NOTE`), `refId` (none for a `NOTE`), `title` (a `NOTE` only), `note` | `201`, the proposal |
| `DELETE …/{id}/proposals/{proposalId}` | Its author or the organiser removes it | `200` |
| `PUT`, `DELETE …/{id}/proposals/{proposalId}/vote` | Votes, takes the vote back | `200`, the proposal |
| `PUT …/{id}/proposals/{proposalId}/kept` | The organiser keeps it or not: `kept` | `200`, the proposal |
| `POST …/{id}/itinerary` | Copies what is kept into the reader's own trips | `201`, `itineraryId` |

### A member

`id` (stands for the person in this group), `name` (may be null), `organiser`, `me`, `status`, `note` (a request's), `changeToAccept`, `since`.

### A message

`id`, `memberId` (to block its author), `name` (may be null), `mine`, `body` (**`null` when `hidden`**: say "MarocSphere hid this
message"), `hidden`, `createdAt`. Plain text: never show it as HTML. The
discussion is erased 90 days after the last day of the trip (D-214): say it above the field.

### A proposal

`id`, `day`, `kind`, `refId`, `title`, `note`, `available` (`false`: it left the site), `latitude`, `longitude` (a landmark's),
`proposedBy`, `mine`, `votes`, `voted`, `kept`.

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | No such group, or the reader may not see it or is not in it |
| `EMAIL_NOT_VERIFIED` | 403 | [Confirm the address first](email-verification.md) |
| `TRIP_ORGANISER_ONLY` | 403 | Keeping a proposal, or deleting someone else's |
| `TRIP_CLOSED` | 409 | Closed, over, or hidden: it can only be read |
| `TRIP_FULL` | 409 | No place left |
| `TRIP_REQUEST_REFUSED` | 409 | They were declined or taken out before |
| `TRIP_REQUEST_LIMIT_REACHED` | 409 | 10 requests wait already |
| `TRIP_LIMIT_REACHED` | 409 | 5 groups open already |
| `TRIP_ORGANISER_STAYS` | 409 | The organiser closes the group, or gives it to a member before leaving |
| `TRIP_PROPOSAL_EXISTS` | 409 | Proposed already for this day: vote for it |
| `TRIP_PROPOSAL_LIMIT_REACHED` | 409 | 100 proposals |
| `TRIP_NOTHING_KEPT` | 409 | The organiser kept nothing yet |

**Notifications** ([notifications.md](notifications.md)): the `TRIP_…` kinds open the group, `data.tripId`. A mail also tells a request, an acceptance, an
invitation, a change of city or dates, and the end of the group; its button opens `/community/travel/{id}`: keep this address.
