# Community: posts and interest groups

> For: admin-dash (staff with `COMMUNITY_VIEW`). Added 2026-12-30 (P6.1).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Clients post text and photos on the landing site, in the general feed or in an interest group. Nobody checks a post before it is on the
site. Staff look at what is there, **hide a post with a reason its author reads**, and show it again. They also keep the interest groups.

A post reported by three people with a confirmed address is hidden **by itself** until staff look at it. It waits in the reported items
([report-cases.md](report-cases.md)) like any other: dismissing the case shows the post again, hiding it there keeps it hidden with
staff's own reason. Once staff showed a post again or dismissed its case, reports no longer hide it by themselves.

Staff never see drafts and cannot change or delete a post. These routes also work when the community is turned off (`COMMUNITY` in `disabled`, [basics.md](basics.md)).

**Screens that need it:** the list of posts, a post's page, the list of groups, the form of a group.

## The flow

**Posts**

1. The page opens → [`GET /api/admin/community/posts`](#get-apiadmincommunityposts), with "hidden", the group and a search as filters.
2. Staff open one → [`GET /api/admin/community/posts/{id}`](#one-post).
3. "Hide" → a dialog that asks the reason → [`POST …/{id}/hide`](#post-apiadmincommunitypostsidhide). "Show again" → [`POST …/{id}/unhide`](#post-apiadmincommunitypostsidunhide). The author gets a notification each time.

**Groups**

1. The page opens → [`GET /api/admin/community/groups`](#interest-groups): in the order of the site, the archived ones last.
2. "New group" or "Change" → the form, in three languages → `POST` or `PUT`. The cover is sent on its own, once the group exists.
3. "Archive" takes it off the site; "Restore" puts it back as it was, members and posts included. A group is never deleted.

## Who may do what

| To | Permission | By default |
|---|---|---|
| See posts and groups | `COMMUNITY_VIEW` | `SUPPORT`, `ADMIN`, `ADMIN_DATA` and above |
| Hide a post, show it again | `COMMUNITY_MODERATE` | `SUPPORT`, `ADMIN` and above |
| Create, change, archive, restore a group, its cover | `COMMUNITY_GROUPS_EDIT` | `ADMIN` and above; grantable to `SUPPORT` |

Every route can answer the `401` codes of [basics.md](basics.md) and `403 AUTH_FORBIDDEN` with the missing permission in `details.permission`.

## A post

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id: on the site, `/community/posts/{id}` |
| `text` | string | yes | As typed; `null` for photos alone. Plain text: never show it as HTML |
| `images` | array | no | Up to 10: `id`, `url`, `sizes` ([photos.md](photos.md)). Ignore `cover` |
| `author.userId` | string | no | The account |
| `author.clientId` | string | yes | What the client's page is opened with ([client-accounts.md](client-accounts.md)) |
| `author.name`, `author.email` | string | yes | Their full name and address |
| `author.enabled` | boolean | no | `false`: the account is suspended, so its posts are not on the site |
| `group` | object | yes | `id`, `slug`, `name` (`fr`, `en`, `ar`); `null` for none or an archived one |
| `tags` | array | no | What it points at: `type` (`LANDMARK`, `GUIDE`, `ARTISAN`, `EXPERIENCE`, `ITINERARY`), `id`, `title`, `shareToken` (a trip only) |
| `likeCount` | integer | no | How many people like it |
| `onSite` | boolean | no | Visitors see it now |
| `hiddenAt` | string (UTC time) | yes | Since when it is hidden; `null` when it is not |
| `hiddenAutomatically` | boolean | no | `true`: its reports hid it, nobody looked at it yet |
| `hiddenReason` | string | yes | What staff wrote; `null` when its reports hid it |
| `hiddenBy` | string | yes | The staff account that hid it; `null` when its reports did |
| `checkedAt` | string (UTC time) | yes | When staff looked at it and left it on the site: reports no longer hide it by themselves |
| `publishedAt` | string (UTC time) | no | When it was posted |

## Endpoints

### `GET /api/admin/community/posts`

Every published post, newest first, those nobody sees included.

| Query parameter | Type | Default | Meaning |
|---|---|---|---|
| `hidden` | boolean | both | `true`: only the hidden ones, `false`: only the others |
| `q` | string | none | Looked for in the text, capitals or not |
| `groupId` | string | none | Only this group: its **id**, here |
| `authorUserId` | string | none | Only this account's |
| `page`, `limit` | integer | 1, 20 | [basics.md](basics.md) |

**Success: `200 OK`**: `data[]` is [a post](#a-post), with `meta`. `400 VALIDATION_ERROR` when an id is wrong.

### One post

`GET /api/admin/community/posts/{id}` → `200 OK` with [a post](#a-post); `404 NOT_FOUND` when its author deleted it, or it is a draft.

### `POST /api/admin/community/posts/{id}/hide`

Takes the post off the site at once. Again with another reason replaces the reason; with the same one, nothing happens. In the audit log.

| Field | Type | Required | Limits | Meaning |
|---|---|---|---|---|
| `reason` | string | yes | 1 to 500 characters, not blank | **The author reads it as written** |

**Success: `200 OK`** with [the post](#a-post). The author gets `CLIENT_POST_HIDDEN` ([notifications.md](notifications.md)).

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | No reason, or too long: `details.fields.reason` | Under the field |
| 404 | `NOT_FOUND` | Its author deleted it meanwhile | Back to the list |

### `POST /api/admin/community/posts/{id}/unhide`

Puts the post back on the site, whoever hid it. No body. Harmless when it is not hidden. **Success: `200 OK`** with [the post](#a-post); the author gets
`CLIENT_POST_SHOWN`. `404 NOT_FOUND` as above. An open report case about it stays open.

### Interest groups

| Endpoint | What it does | Answers |
|---|---|---|
| `GET /api/admin/community/groups` | Every group, without paging | `200`, an array of groups |
| `GET /api/admin/community/groups/{id}` | One, archived or not | `200` |
| `POST /api/admin/community/groups` | Creates one | `201` |
| `PUT /api/admin/community/groups/{id}` | Changes its words and its place | `200` |
| `POST /api/admin/community/groups/{id}/archive` | Off the site | `200` |
| `POST /api/admin/community/groups/{id}/restore` | Back on the site | `200` |
| `PUT /api/admin/community/groups/{id}/cover` | Its picture, `multipart/form-data` with one part named `file`; replaces the one before | `200` |
| `DELETE /api/admin/community/groups/{id}/cover` | Removes it | `200` |

Each one answers with the group:

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `slug` | string | no | Its address on the site, `/community/groups/{slug}` |
| `name`, `description` | object | no | `fr`, `en`, `ar` |
| `cover` | object | yes | `card`, `page`, `full` ([photos.md](photos.md)) |
| `position` | integer | no | Its place in the list, smallest first. The first eight have 10, 20 … 80 |
| `memberCount`, `postCount` | integer | no | The people in it, the posts it shows |
| `archivedAt` | string (UTC time) | yes | `null` while it is on the site |
| `createdAt`, `updatedAt` | string (UTC time) | no | |

**Body of `POST` and `PUT`**

| Field | Type | Required | Limits | Meaning |
|---|---|---|---|---|
| `slug` | string | `POST` only | 1 to 60 small letters, digits and single hyphens | Chosen once: links already shared would break |
| `name.fr`, `name.en`, `name.ar` | string | yes | 1 to 60 characters each | |
| `description.fr`, `description.en`, `description.ar` | string | yes | 1 to 400 characters each | |
| `position` | integer | yes | | |

```json
{
  "slug": "surf",
  "name": { "fr": "Surf", "en": "Surf", "ar": "ركوب الأمواج" },
  "description": { "fr": "Les vagues de Taghazout à Dakhla.", "en": "Waves from Taghazout to Dakhla.", "ar": "أمواج من تاغازوت إلى الداخلة." },
  "position": 90
}
```

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `details.fields` names the field, such as `slug` or `name.ar` | Under the field |
| 404 | `NOT_FOUND` | No such group | Back to the list |
| 409 | `GROUP_EXISTS` | Another group has this slug, maybe an archived one | Under `slug`: restore that one or choose another |
| 400, 413, 503 | `UPLOAD_NOT_AN_IMAGE`, `UPLOAD_IMAGE_UNREADABLE`, `UPLOAD_IMAGE_TOO_MANY_PIXELS`, `UPLOAD_TOO_LARGE`, `UPLOAD_BUSY`, `STORAGE_UNAVAILABLE` | The cover cannot be used, or the server is busy | One text per code |

## What the frontend must build

- **Screens:** the list and the page of the posts, with the dialog of the reason; the list and the form of the groups.
- **Permissions:** the menu entry needs `COMMUNITY_VIEW`; "hide" and "show again" `COMMUNITY_MODERATE`; every button of the groups `COMMUNITY_GROUPS_EDIT`.
  The matrix needs the names of the three ([staff-and-permissions.md](staff-and-permissions.md)).
- **Reported items:** the type `POST` opens this post's page ([report-cases.md](report-cases.md)). Its copy has a text only: look at the photos on the post's page.
- **Show clearly** a post its reports hid and nobody looked at yet (`hiddenAutomatically`), apart from one staff hid.
- **Translation keys:** the texts of the errors above, the three permissions, the type `POST`.

## What changed for existing screens

Nothing breaks: this is new. The reported items have one more type, `POST`.
