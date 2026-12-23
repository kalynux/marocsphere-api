# Reviews — of artisans and guides, and of MarocSphere

Step 3.6. Source: `modules/reviews/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

Two kinds of review:

- **Reviews of an artisan or a guide.** Only a client who had a **completed** booking with them
  can write one ([bookings](../bookings/README.md)): a no-show or a cancelled booking does not
  count. Delivered orders will count too, once orders exist. One review per client and provider:
  writing again **replaces** it. They move the provider's `ratingAverage` / `ratingCount`.
  Experiences and products have **no rating** of their own.
- **Reviews of MarocSphere** ("platform reviews"): one per client, artisan or guide, shown on the
  site once an admin approves it.

| Endpoint | Who | What |
|---|---|---|
| `POST /api/client/reviews` | CLIENT | Write or replace my review of an artisan or guide |
| `GET /api/client/reviews?page=&limit=` | CLIENT | My reviews, newest first |
| `GET /api/client/reviews/to-write` | CLIENT | Who I can review and have not yet |
| `DELETE /api/client/reviews/{id}` | CLIENT | Delete my review |
| `GET /api/public/artisans/{id}/reviews?sort=&page=&limit=` | anyone | An artisan's reviews |
| `GET /api/public/guides/{id}/reviews?sort=&page=&limit=` | anyone | A guide's reviews |
| `GET /api/artisan/reviews?sort=&page=&limit=` | ARTISAN | My reviews |
| `GET /api/guide/reviews?sort=&page=&limit=` | GUIDE | My reviews |
| `GET /api/admin/reviews?…` | `REVIEWS_VIEW` | Every review |
| `GET /api/admin/reviews/{id}` | `REVIEWS_VIEW` | One review |
| `POST /api/admin/reviews/{id}/hide` | `REVIEWS_MODERATE` | Hide it, with a reason |
| `POST /api/admin/reviews/{id}/unhide` | `REVIEWS_MODERATE` | Show it again |
| `GET /api/account/platform-review` | signed in | My review of MarocSphere (`data: null` if none) |
| `POST /api/account/platform-review` | CLIENT, ARTISAN, GUIDE | Write or replace it |
| `DELETE /api/account/platform-review` | signed in | Delete it |
| `GET /api/public/platform-reviews?page=&limit=` | anyone | Approved reviews of MarocSphere |
| `GET /api/admin/platform-reviews?status=&page=&limit=` | `PLATFORM_REVIEWS_MODERATE` | Every review of MarocSphere |
| `POST /api/admin/platform-reviews/{id}/approve` | `PLATFORM_REVIEWS_MODERATE` | Show it on the site |
| `POST /api/admin/platform-reviews/{id}/reject` | `PLATFORM_REVIEWS_MODERATE` | Refuse it, optional reason |
| `DELETE /api/admin/platform-reviews/{id}` | `PLATFORM_REVIEWS_MODERATE` | Delete it |

---

## Writing a review (the client)

```http
POST /api/client/reviews
{ "targetType": "GUIDE", "targetId": "5eed00040000000000000001", "rating": 5,
  "comment": "Hassan knows every alley" }
```

| Field | Rules |
|---|---|
| `targetType` | `ARTISAN` or `GUIDE` |
| `targetId` | the artisan's or guide's profile id (as in their public page) |
| `rating` | 1 to 5, required |
| `comment` | optional, at most 2000 characters; trimmed, blank = none |

`201` the first time, `200` when it replaces the client's earlier review of the same provider
(same `id`). Either way `data` is the client's view of it:

```json
{
  "id": "6b2a85bf65b448ced403a330",
  "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
  "rating": 5,
  "comment": "Hassan knows every alley",
  "hidden": false,
  "hiddenReason": null,
  "createdAt": "2026-12-22T14:20:11.120Z",
  "updatedAt": "2026-12-22T14:20:11.120Z"
}
```

`hidden: true` (with `hiddenReason`) means an admin took it down: only its author and the admins
still see it. Editing it does not bring it back.

| Error | When |
|---|---|
| `409 REVIEW_NOT_ALLOWED` | No completed booking with this artisan or guide, and (for an artisan) no delivered order from them |
| `404 NOT_FOUND` | No artisan or guide with this id |
| `400 VALIDATION_ERROR` | A field is wrong (`details.fields`); `targetId` not an id |
| `409 CONFLICT` | The same review was saved at the same moment elsewhere: reload |

**Who to suggest.** `GET /api/client/reviews/to-write` lists the artisans and guides the client
had a completed booking with, or received an order from (3.13), and has not reviewed, the most
recent first. `lastBookingEndAt` is when the last session ended or the last order was delivered:

```json
[ { "target": { "type": "GUIDE", "id": "5eed00040000000000000001", "name": "Hassan Idrissi" },
    "lastBookingEndAt": "2026-12-22T13:14:08.602Z" } ]
```

A completed booking also sends the client a `CLIENT_BOOKING_COMPLETED`
[notification](../notifications/README.md) inviting them to review; a delivered order sends
`CLIENT_ORDER_DELIVERED`.

Deleting a review (`DELETE /api/client/reviews/{id}`) puts the provider back in `to-write`.

---

## Reading reviews

The public lists (`/api/public/{artisans,guides}/{id}/reviews`) and the provider's own
(`/api/{artisan,guide}/reviews`) show **visible** reviews only:

```json
{ "id": "…", "rating": 5, "comment": "Hassan knows every alley", "authorName": "Sophie M.",
  "createdAt": "…", "updatedAt": "…" }
```

- `authorName` is the first name and the initial of the last; `null` once the author closed
  their account (the review stays).
- `sort`: `newest` (default), `rating_desc`, `rating_asc`. Anything else is a `400`.
- The public lists answer `404` while the artisan is suspended or the guide is not listed, like
  their profile. The provider's own list works either way.

**The rating.** `ratingAverage` (rounded to one decimal, `0` when there is none) and
`ratingCount` on the artisan's or guide's profile ([artisans](../artisans/README.md),
[guides](../guides/README.md)) are recomputed from the visible reviews after every review is
written, replaced, deleted, hidden or shown again. The marketplace's "best rated" order uses it.

---

## Moderation (admin)

`GET /api/admin/reviews` filters: `targetType`, `targetId`, `clientId`, `hidden` (`true` /
`false`; both when absent), `rating` (1–5), `sort` as above. Each review comes with its `target`,
its `author` (`clientId`, `userId`, `name`, `email`) and, when hidden, `hiddenAt`, `hiddenReason`,
`hiddenBy` (the admin's user id).

- `POST /api/admin/reviews/{id}/hide` `{ "reason": "Off topic" }`: the reason is required (the
  author reads it), at most 500 characters. Hiding again updates the reason.
- `POST /api/admin/reviews/{id}/unhide`: shows it again; nothing happens if it was visible.

There is no delete for admins: hiding keeps what was written.

---

## Reviews of MarocSphere

**The author.** `POST /api/account/platform-review` `{ "rating": 4, "comment": "…" }`: `rating`
1–5 and `comment` (required, at most 2000 characters). Clients, artisans and guides only (others
get `403 AUTH_FORBIDDEN`). `201` the first time, `200` when it replaces the earlier one. Every
write sends it back to moderation (`PENDING`).

```json
{ "id": "…", "rating": 4, "comment": "…", "status": "REJECTED",
  "rejectionReason": "Pas assez détaillé", "createdAt": "…", "updatedAt": "…" }
```

`status`: `PENDING`, `APPROVED` (shown on the site) or `REJECTED` (`rejectionReason` may say
why). Closing the account deletes it.

**The site.** `GET /api/public/platform-reviews`: approved ones, newest first:

```json
{ "id": "…", "rating": 5, "comment": "…", "authorName": "Sophie M.", "role": "CLIENT",
  "createdAt": "…" }
```

**Admin.** `GET /api/admin/platform-reviews?status=PENDING` (all when absent), newest first, with
the author's `userId`, full name and `email`, and `moderatedAt` / `moderatedBy`.
`approve`, `reject` (`{ "reason": "…" }` optional, at most 500 characters), `DELETE` and the
list all need `PLATFORM_REVIEWS_MODERATE` (ADMIN and above by default; `ADMIN_DATA` cannot see it).
