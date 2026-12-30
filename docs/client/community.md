# Community: posts, likes and interest groups

> For: the landing site (visitors and clients). Added 2026-12-30 (P6.1).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Travellers share moments of their trip: a text, up to 10 photos, and links to what they saw on MarocSphere. **Everybody reads**
them, without an account. A signed-in client likes, shares, joins interest groups and posts. Writing needs a confirmed address
([email-verification.md](email-verification.md)); liking and joining do not. Artisans, guides and staff read like visitors.

A post is on the site at once, nobody checks it before. It is **never changed once published**, only deleted, so what
people liked is what is shown. Three reports hide a post until staff look at it. There are no comments, no followers and no private messages between clients.

The community can be turned off: then `disabled` holds `COMMUNITY` in `GET /api/public/platform` ([basics.md](basics.md)). Hide
the menu entry, the pages and the blocks on other pages; every route of this document but the reports answers `503 COMMUNITY_DISABLED`.

**Screens that need it:** the feed, a post's page (what a shared link opens), the list of groups, a group's page, "new post", "my
posts", the people I blocked.

## The flow

**Reading**

1. The feed opens → a visitor: [`GET /api/public/community/posts`](#get-apipubliccommunityposts); a signed-in client: [`GET /api/client/community/posts`](#get-apiclientcommunityposts), the same list with `liked` and `mine`, without the people they blocked.
2. "My groups" → the same call with `scope=MY_GROUPS`.
3. Heart → [`PUT` or `DELETE …/posts/{id}/like`](#put-and-delete-apiclientcommunitypostsidlike) → show the `likeCount` of the answer. A visitor goes to the sign-in, then back.
4. Share → the browser's own share sheet, or a copied link, to the post's page on the site. No call.

**Writing**

1. "New post" → the text, a group among those joined, up to 5 tags, the photos.
2. "Publish" → [`POST …/posts`](#post-apiclientcommunityposts) makes a **draft** → [`POST …/posts/{id}/images`](#the-photos-of-a-draft) once per photo, **one after the other** → [`POST …/posts/{id}/publish`](#post-apiclientcommunitypostsidpublish) → the post's page.
3. A photo refused → say which one and keep the draft: the person replaces it or publishes without it.
4. A draft left unfinished waits in "my posts" for 7 days without a change, then it is deleted.

**Groups**

1. The groups → [`GET …/groups`](#groups) → a card each. "Join" → [`PUT …/groups/{id}/membership`](#put-and-delete-apiclientcommunitygroupsidmembership).
2. A group's page → the group, then the feed with its `groupId`.

**Safety**

1. "Report" on a post → [reports.md](reports.md) with `itemType` `POST`.
2. "Block this person" on a post → [`POST …/blocks`](#blocks) with the post's `id` → remove their posts from the page. They are not told.

## A post

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id: the post's page is `/community/posts/{id}` |
| `text` | string | yes | Up to 2,000 characters, as typed, line breaks included. Plain text: never show it as HTML. `null` for photos alone |
| `images` | array | no | Up to 10, in the order to show them, maybe empty: `id`, `url`, `sizes` ([photos.md](photos.md)). Ignore `cover` |
| `author.name` | string | yes | "Amina B."; `null` without a name: say "A traveller" |
| `group` | object | yes | The interest group it was posted in: `id`, `slug`, `name` in `fr`, `en`, `ar`. `null` for none, or once staff archived it |
| `tags` | array | no | What it points at, maybe empty ([below](#a-tag)) |
| `likeCount` | integer | no | How many people like it |
| `liked` | boolean | no | The signed-in client likes it. Always `false` on the public routes |
| `mine` | boolean | no | They wrote it: offer "Delete", not "Report" nor "Block". Always `false` on the public routes |
| `publishedAt` | string (UTC time) | no | When |

```json
{
  "id": "5eed001c0000000000000001",
  "text": "Une matinée au tour de potier à Fès.",
  "images": [],
  "author": { "name": "Sophie M." },
  "group": {
    "id": "636f6d6d756e697479000003",
    "slug": "crafts",
    "name": { "fr": "Artisanat", "en": "Crafts", "ar": "الصناعة التقليدية" }
  },
  "tags": [
    { "type": "ARTISAN", "id": "5eed00030000000000000001", "title": "Fatima Zahra", "shareToken": null }
  ],
  "likeCount": 1,
  "liked": false,
  "mine": false,
  "publishedAt": "2026-12-30T04:00:00Z"
}
```

### A tag

| `type` | It is | Opens |
|---|---|---|
| `LANDMARK` | a place | the landmark `id` ([landmarks.md](landmarks.md)) |
| `GUIDE` | a guide | the guide `id` ([artisans-and-guides.md](artisans-and-guides.md)) |
| `ARTISAN` | an artisan | the artisan `id` |
| `EXPERIENCE` | an experience | the experience `id` ([experiences.md](experiences.md)) |
| `ITINERARY` | a trip its author shares | the shared trip `shareToken` ([itineraries.md](itineraries.md)), not `id` |

`title` is the item's name now, as its owner wrote it. A tag whose item left the site, or whose trip is no longer shared, is not in the list.

## My own post

What the routes under `…/posts/mine` and those that write answer.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id`, `text`, `images`, `group`, `tags`, `likeCount` | | | As in [a post](#a-post) |
| `status` | string | no | `DRAFT` or `PUBLISHED` |
| `hidden` | object | yes | `null` while nobody hid it. Hidden, only its author sees it |
| `hidden.at` | string (UTC time) | no | Since when |
| `hidden.automatic` | boolean | no | `true`: several people reported it, staff are to look at it. `false`: staff decided |
| `hidden.reason` | string | yes | What staff wrote, to show as it is; `null` when `automatic` |
| `createdAt` | string (UTC time) | no | When the draft was made |
| `publishedAt` | string (UTC time) | yes | `null` for a draft |

## A group

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | Its id |
| `slug` | string | no | Its address on the site, such as `/community/groups/hiking`. It never changes |
| `name`, `description` | object | no | `fr`, `en` and `ar`: show the site's language |
| `cover` | object | yes | `card`, `page` and `full` ([photos.md](photos.md)); `null` when it has none |
| `memberCount` | integer | no | How many people are in it |
| `postCount` | integer | no | How many posts it shows |
| `joined` | boolean | no | The signed-in client is in it. Always `false` on the public routes |

Eight groups exist from the start: `hiking`, `food`, `crafts`, `photography`, `solo-travel`, `family`, `history-culture`,
`desert-coast`. Staff add, change and archive them: never write the list in the app. Wherever a group's `{id}` is in an address or in `groupId`, its `slug` works too.

## Endpoints

| Endpoint | Who | What it does |
|---|---|---|
| [`GET /api/public/community/posts`](#get-apipubliccommunityposts) | anyone | The feed, newest first |
| [`GET /api/public/community/posts/{id}`](#one-post) | anyone | One post |
| [`GET /api/public/community/groups`](#groups) | anyone | Every group, in order |
| [`GET /api/public/community/groups/{id}`](#groups) | anyone | One group |
| [`GET /api/client/community/posts`](#get-apiclientcommunityposts) | client | The feed as they see it |
| [`GET /api/client/community/posts/{id}`](#one-post) | client | One post as they see it |
| [`PUT`, `DELETE /api/client/community/posts/{id}/like`](#put-and-delete-apiclientcommunitypostsidlike) | client | Like, unlike |
| [`GET /api/client/community/posts/mine`](#my-posts) | client | My posts, drafts and hidden ones included |
| [`GET /api/client/community/posts/mine/{id}`](#my-posts) | client | One of them |
| [`POST /api/client/community/posts`](#post-apiclientcommunityposts) | client, confirmed address | Makes a draft |
| [`PUT /api/client/community/posts/{id}`](#post-apiclientcommunityposts) | client | Changes a draft |
| [`POST /api/client/community/posts/{id}/images`](#the-photos-of-a-draft) | client | Adds a photo to a draft |
| [`PUT /api/client/community/posts/{id}/images/order`](#the-photos-of-a-draft) | client | Their order |
| [`DELETE /api/client/community/posts/{id}/images/{imageId}`](#the-photos-of-a-draft) | client | Removes one |
| [`POST /api/client/community/posts/{id}/publish`](#post-apiclientcommunitypostsidpublish) | client, confirmed address | Puts it on the site |
| [`DELETE /api/client/community/posts/{id}`](#delete-apiclientcommunitypostsid) | client | Deletes it |
| [`GET /api/client/community/groups`](#groups) | client | The groups, with `joined` |
| [`GET /api/client/community/groups/{id}`](#groups) | client | One group, with `joined` |
| [`PUT`, `DELETE /api/client/community/groups/{id}/membership`](#put-and-delete-apiclientcommunitygroupsidmembership) | client | Join, leave |
| [`GET`, `POST /api/client/community/blocks`, `DELETE …/blocks/{id}`](#blocks) | client | The people I blocked |

**Every route under `/api/client/community`** needs the session cookie of a `CLIENT` and can answer the `401` codes of
[basics.md](basics.md), `403 AUTH_FORBIDDEN` for another role, and `503 COMMUNITY_DISABLED`. The tables below give the other errors.

### `GET /api/public/community/posts`

The feed of everybody, newest first.

| | |
|---|---|
| Who may call it | Anyone. A session sent with it is ignored |
| Rate limit | Counted with the public lists: 300 a minute per internet address |
| Side effects | None |

| Query parameter | Type | Default | Meaning |
|---|---|---|---|
| `groupId` | string | none | Only this group: its id or its slug |
| `tagType`, `tagId` | string | none | Only the posts that point at this item, such as `tagType=GUIDE&tagId=…` for a guide's page. Always together; `LANDMARK`, `GUIDE`, `ARTISAN` or `EXPERIENCE` |
| `page`, `limit` | integer | 1, 20 | [basics.md](basics.md) |

**Success: `200 OK`**: `data[]` is [a post](#a-post), `meta` the paging. New posts push the older ones to the next page: when the
app adds pages under each other, leave out an `id` it already shows.

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `tagType` without `tagId` or the reverse, `tagType=ITINERARY`, a wrong `tagId`, `page` or `limit` | A bug in the app |
| 404 | `NOT_FOUND` | No such group, or it was archived | The not-found state of the group's page |
| 429 | `RATE_LIMITED` | Too many calls | Say how long to wait |
| 503 | `COMMUNITY_DISABLED` | The community is turned off | The not-found state |

### `GET /api/client/community/posts`

The same list for a signed-in client: `liked` and `mine` are theirs, and the people they blocked are left out. Same parameters and
errors, and one more parameter:

| Query parameter | Type | Default | Meaning |
|---|---|---|---|
| `scope` | string | `ALL` | `MY_GROUPS`: only the posts of the groups they are in, an empty list when they are in none. Ignored with `groupId` |

### One post

`GET /api/public/community/posts/{id}` for a visitor and for the site's server, `GET /api/client/community/posts/{id}` for a signed-in client.
`200 OK` with [a post](#a-post); `404 NOT_FOUND` when it does not exist, is a draft or hidden, its author's account is suspended or
closed, or (client only) they blocked its author.

### `PUT` and `DELETE /api/client/community/posts/{id}/like`

Likes the post, or no longer. No body. Twice is harmless. Limited to 60 a minute per account, together with joining, leaving and blocking.

**Success: `200 OK`** `{ "success": true, "data": { "liked": true, "likeCount": 12 } }`

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 404 | `NOT_FOUND` | The post is gone or hidden | Remove it from the page |
| 429 | `RATE_LIMITED` | Too many calls | Put the heart back as it was; say how long to wait |

### `POST /api/client/community/posts`

Makes a draft. `PUT /api/client/community/posts/{id}` replaces a draft's text, group and tags with the same body.

| | |
|---|---|
| Rate limit | `POST`: 10 an hour per account, drafts never published included. `PUT`: none |
| Side effects | None: nobody else sees a draft |

| Field | Type | Required | Limits | Meaning |
|---|---|---|---|---|
| `text` | string | no | ≤ 2,000 characters | Spaces around it are removed |
| `groupId` | string | no | a group they are in: id or slug | None: only in the general feed |
| `tags` | array | no | ≤ 5 | What the post points at; the same one twice counts once |
| `tags[].type` | string | yes | `LANDMARK`, `GUIDE`, `ARTISAN`, `EXPERIENCE`, `ITINERARY` | |
| `tags[].id` | string | yes | an item that is on the site | For a trip, the itinerary's own `id`. It must be theirs and **shared already**: [`POST /api/client/itineraries/{id}/share`](itineraries.md) first, and say that anybody will be able to open it |

```json
{
  "text": "Une matinée au tour de potier à Fès.",
  "groupId": "crafts",
  "tags": [{ "type": "ARTISAN", "id": "5eed00030000000000000001" }]
}
```

**Success: `201 Created`** (`200 OK` for `PUT`): [my own post](#my-own-post).

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | A text too long, more than 5 tags, an item that is not on the site, a trip that is not theirs or not shared: `details.fields.text`, `.tags` or a path such as `tags[0].id` | Show it under the field |
| 403 | `EMAIL_NOT_VERIFIED` | `POST`: the address is not confirmed | Offer to send the link again ([email-verification.md](email-verification.md)) |
| 404 | `NOT_FOUND` | No such group, or (`PUT`) no such post of theirs | Reload the groups |
| 409 | `GROUP_NOT_JOINED` | They are not in this group | Offer "Join" |
| 409 | `POST_ALREADY_PUBLISHED` | `PUT`: it is on the site | "A published post cannot be changed" |
| 409 | `CONFLICT` | `PUT`: the draft changed meanwhile | Reload it |
| 429 | `RATE_LIMITED` | More than 10 an hour | Say how long to wait; keep what was typed |

### The photos of a draft

- `POST /api/client/community/posts/{id}/images`, `multipart/form-data` with one part named `file`: a JPEG, PNG or WebP of at most
  10 MB → `201 Created` with the image (`id`, `url`, `cover`, `sizes`: [photos.md](photos.md)). It takes a few seconds. Limited to 60 in 10 minutes per account.
  What the photo hides (place, camera, date) is never given to anybody.
- `PUT …/images/order` with `{ "imageIds": ["…", "…"] }`, every id once → `200 OK` with the images in the new order.
- `DELETE …/images/{imageId}` → `200 OK`.

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | No file, or `imageIds` does not name every image once | A bug in the app |
| 400, 413, 503 | `UPLOAD_NOT_AN_IMAGE`, `UPLOAD_IMAGE_UNREADABLE`, `UPLOAD_IMAGE_TOO_MANY_PIXELS`, `UPLOAD_TOO_LARGE`, `UPLOAD_BUSY`, `STORAGE_UNAVAILABLE` | The photo cannot be used, or the server is busy with others | One text per code; for `UPLOAD_BUSY` and `STORAGE_UNAVAILABLE` offer to try again |
| 404 | `NOT_FOUND` | No such post of theirs, or no such image | Reload |
| 409 | `POST_IMAGE_LIMIT_REACHED` | It has 10 photos | Hide "Add" at 10 |
| 409 | `POST_ALREADY_PUBLISHED` | It is on the site | "A published post cannot be changed" |
| 409 | `CONFLICT` | Two photos sent at the same time | Send them one after the other |
| 429 | `RATE_LIMITED` | Too many uploads | Say how long to wait |

### `POST /api/client/community/posts/{id}/publish`

Puts the draft on the site at once. No body. **Success: `200 OK`** with [my own post](#my-own-post).

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 403 | `EMAIL_NOT_VERIFIED` | The address is not confirmed | Offer to send the link again |
| 404 | `NOT_FOUND` | No such post of theirs, or its group was archived | Let them choose another group |
| 409 | `POST_EMPTY` | Neither text nor photo | "Write something or add a photo" |
| 409 | `GROUP_NOT_JOINED` | They left its group since | Offer "Join", or another group |
| 409 | `POST_ALREADY_PUBLISHED` | It is on the site already | Open the post |
| 409 | `CONFLICT` | It changed meanwhile, a photo still arriving for example | Reload, then try again |

### My posts

`GET /api/client/community/posts/mine`: [my own posts](#my-own-post), the last written first, with `page`, `limit` and `status`
(`DRAFT` or `PUBLISHED`, both when absent). `GET …/mine/{id}`: one of them, or `404 NOT_FOUND`.

### `DELETE /api/client/community/posts/{id}`

Deletes a draft or a published post for good, with its photos and likes. `200 OK`; `404 NOT_FOUND` when it is not theirs. Ask first: it cannot be undone.

### Groups

`GET /api/public/community/groups` and `GET /api/client/community/groups` give every group in the order to show them, without paging
([a group](#a-group)). The client's takes `joined=true`: only those they are in. With `/{id}`, one group, by its id or its slug; `404 NOT_FOUND`
when there is none or it was archived. The public list counts with the public lists (300 a minute).

### `PUT` and `DELETE /api/client/community/groups/{id}/membership`

Joins, or leaves. No body. Twice is harmless. **Success: `200 OK`** with [the group](#a-group), its `memberCount` up to date. After leaving, their
posts stay in the group. Errors: `404 NOT_FOUND`, `429 RATE_LIMITED` (60 a minute, together with the likes).

### Blocks

- `POST /api/client/community/blocks` with `{ "postId": "…" }`: the author of this post is blocked → `200 OK` with the block. Blocking again is harmless.
- `GET /api/client/community/blocks`: the people blocked, the last first, without paging (at most 500).
- `DELETE /api/client/community/blocks/{id}`: unblocks, with the **block's** `id` → `200 OK`.

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id` | string | no | The block's id |
| `name` | string | yes | "Amina B." |
| `createdAt` | string (UTC time) | no | When |

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `postId` is missing | A bug in the app |
| 404 | `NOT_FOUND` | No such post, or no such block of theirs | Reload |
| 409 | `BLOCK_NOT_ALLOWED` | It is their own post | Do not offer it there |
| 409 | `BLOCK_LIMIT_REACHED` | 500 people are blocked | Say so |
| 429 | `RATE_LIMITED` | Too many calls | Say how long to wait |

## What the frontend must build

- **A post's page is made on the server** (SSR) from the public route, because WhatsApp, Facebook and the others read its HTML when a link is
  shared: `og:title` (the author's name and MarocSphere), `og:description` (the start of the text), `og:image` (the `full` size of the first
  photo, with its width and height; the site's own picture when there is none), `og:url` and `canonical`. A real `404` for a post that is gone.
- **Search engines do not list single posts:** `<meta name="robots" content="noindex">` on a post's page. They hold people's first names and photos.
  The feed and the groups may be listed. Posts are not in the sitemap.
- **Text is text:** keep its line breaks, never turn it into HTML, and do not make links of what looks like an address.
- **States:** loading, empty (nobody posted yet; no group joined yet), error with a retry, not signed in, address not confirmed, hidden (my posts), turned off.
- **Say before the first post** that it is public, that everybody can see its photos, and that people in the picture must agree.
- **Translation keys** (fr, en, ar): one text per error code of this page, the two notifications below, `REPORT` on a post.
- **Notifications:** `CLIENT_POST_HIDDEN` and `CLIENT_POST_SHOWN` ([notifications.md](notifications.md)) open "my posts".

## What changed for existing screens

Nothing breaks: this is new. The dialog of [reports.md](reports.md) takes one more `itemType`, `POST`. A closed account's posts, likes, groups and blocks
are deleted; a suspended one's posts are not shown.
