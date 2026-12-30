# Travel groups

> For: the admin dashboard. Added 2026-12-30 (D-212).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Travellers open groups to make a trip together ([what they see](../client/travel-groups.md)). Support looks after them: finds the
groups whose organiser does not answer, invites a traveller, takes someone out, hides a group. Every change goes in the
[audit log](audit-log.md). These routes also work when the community is turned off.

**The discussions are private**, and erased 90 days after the last day of the trip, but for a message whose report waits (D-214). Staff never list them. They read one message only when a member reported it, in its
[report case](report-cases.md) (`TRIP_MESSAGE`), with `REPORTED_CONVERSATIONS_VIEW`; hiding it there leaves "hidden by MarocSphere"
in the discussion. **Nobody is put in a group**: a traveller who is invited answers.

Reading needs `COMMUNITY_VIEW`, everything else `COMMUNITY_MODERATE`.

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/admin/community/trips` | Every group, the newest first. Paged. `q` (title, description, city), `hidden`, `status` (`OPEN`, `CLOSED`), `waiting=true` (a request of more than two days) | `200`, [groups](#a-group) |
| `GET /api/admin/community/trips/summary` | `open`, `travellers` (in the open ones), `waiting`, `alone` (nobody but the organiser), `hidden` | `200` |
| `GET /api/admin/community/trips/{id}` | One | `200`, a group |
| `GET …/{id}/members` | Everyone who is, was, asked or is invited | `200`, [members](#a-member) |
| `POST …/{id}/hide` | Off the site, its discussion closed: `reason`, which its members read | `200`, the group |
| `POST …/{id}/unhide` | Shown again | `200`, the group |
| `POST …/{id}/invitations` | Invites the client with this `email` | `200`, members |
| `DELETE …/{id}/members/{memberId}` | Takes someone out; they cannot ask again. Not the organiser | `200`, members |

### A group

`id`, `title`, `description` (may be null), `city`, `startDate`, `endDate`, `places`, `memberCount`, `languages`, `status`, `onSite`,
`organiser` (`userId`, `clientId`, `name`, `email`, `enabled`), `requests` (not answered yet), `hiddenAt`, `hiddenReason`,
`hiddenBy` (null while it is shown), `createdAt`.

### A member

`id`, `person` (like `organiser` above), `organiser`, `status` (`REQUESTED`, `INVITED`, `MEMBER`, `DECLINED`, `LEFT`, `REMOVED`), `since`.

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | No such group or member; no open client account with this email |
| `TRIP_CLOSED`, `TRIP_FULL` | 409 | Nobody can be invited any more |
| `TRIP_REQUEST_REFUSED` | 409 | This person was declined or taken out, or the organiser and they blocked one another |
| `CONFLICT` | 409 | It changed meanwhile: reload |
