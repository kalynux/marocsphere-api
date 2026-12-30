# Sitemap

> For: the landing site's own server (nothing here is called by a visitor's browser). Added 2026-12-29 (P4.4),
> last changed 2026-12-29 (P4.4). The response format, errors and paging: [basics.md](basics.md).

## What it does

The sitemap is the file that tells search engines which pages of the site exist and when each one changed. The API
gives the list of those pages, one kind at a time; the site's server writes `sitemap.xml` from it.

- A product or an experience is in the list while visitors can see it. It leaves the list at once when its owner unpublishes
  or deletes it, when MarocSphere hides it, when the account is suspended or closed, or, for an experience, when its guide is no
  longer shown to visitors (not available, or not certified any more).
- An artisan is in the list while at least one of their products is on the marketplace. A guide is in it while they are
  shown to visitors and have an experience on the marketplace or a private tour. **The others still have a page that
  works and still appear in the public lists**: their page is nearly empty, so it is not offered to search engines.
- Every landmark is in the list, although the site has no landmark page yet.

**Screens that need it:** none. It is `https://www.marocsphere.com/sitemap.xml`.

## The flow

1. The server needs the sitemap, and the one it has is 50 minutes old or more → it calls
   [`GET /api/public/sitemap/{type}`](#get-apipublicsitemaptype) for `PRODUCT`, `EXPERIENCE`, `ARTISAN` and `GUIDE`, page after
   page until `meta.pages`.
2. It writes one address per item, adds the fixed pages and the blog, and keeps the result for 50 minutes. An id met twice is written
   once ([why](#get-apipublicsitemaptype)).
3. A call fails → it keeps serving the last complete sitemap and tries again a little later. Never publish a sitemap with one
   kind missing: search engines would read it as pages removed. With no earlier one to serve (just after a start), answer `503`
   with `Retry-After`: search engines come back.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/sitemap/{type}`](#get-apipublicsitemaptype) | The pages of one kind: id and date of the last change |

### `GET /api/public/sitemap/{type}`

The pages of one kind that search engines should know.

| | |
|---|---|
| Who may call it | Anyone; made for the site's server |
| Authentication | None |
| Rate limit | Counted with the other public lists: 300 calls a minute per internet address, then `429 RATE_LIMITED`. The site's server, which calls the API over the private network, is not counted |
| Side effects | None |

**Path parameters**

| Name | Type | Meaning |
|---|---|---|
| `type` | string | `PRODUCT`, `EXPERIENCE`, `ARTISAN`, `GUIDE`, `LANDMARK` or `COOPERATIVE`, in capitals |

**Query parameters**

| Name | Type | Required | Default | Allowed values / limits | Meaning |
|---|---|---|---|---|---|
| `page` | integer | no | 1 | 1 to 1000000 | Page number |
| `limit` | integer | no | 1000 | 1 to 1000 (not 100 as in the other lists) | Items per page |

**Example request**

```http
GET /api/public/sitemap/PRODUCT?page=1&limit=2 HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data[].id` | string | no | The item's id, the one in the page's address |
| `data[].updatedAt` | string (UTC time) | no | When the item last changed: for `<lastmod>` |
| `meta` | object | no | Paging, as in every list |

```json
{
  "success": true,
  "data": [
    { "id": "6b329d00c9c10236ce8590a9", "updatedAt": "2026-12-28T17:31:44.595Z" },
    { "id": "6b329d01c9c10236ce8590b6", "updatedAt": "2026-12-28T17:31:45.319Z" }
  ],
  "meta": { "total": 3, "page": 1, "limit": 2, "pages": 2 }
}
```

`updatedAt` moves when the item is edited, published, unpublished, hidden or shown again. A product's also moves when its stock
does. It does not move with what comes from elsewhere: a new rating, the name of the artisan or the guide, an account suspended then
reactivated, or, for an artisan or a guide, a change to one of their products or experiences.

**Errors**

| Status | `error.code` | When | What the server does |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `page` or `limit` is out of its limits or not a number: `details.fields` names it | A bug in the site |
| 400 | `REQUEST_MALFORMED` | `type` is none of the five | A bug in the site |
| 429 | `RATE_LIMITED` | Too many calls from one public address | Keep the last sitemap, try again after `details.retryAfterSeconds` |

The errors every endpoint can answer are in [basics.md](basics.md): for all of them, keep the last sitemap.

**Paging and sorting:** paged; the oldest item first, always. A change to an item does not move it.
While you read, something published late can make you read an item twice: write it once. Something removed can make you miss one: it
is back at the next refresh.

## What the frontend must build

- **`sitemap.xml` written by the site's server**, instead of the file made with `npm run seo`. Remove `public/sitemap.xml`, and
  stop `scripts/generate-seo.mjs` writing it (the script still makes `llms.txt`): the server sends the files of its folder before
  anything else, so the file would hide the new one. `public/sitemap.xsl` holds a fixed number of pages: correct it or remove it.
- **The address of each item:**

  | `type` | Address |
  |---|---|
  | `PRODUCT` | `https://www.marocsphere.com/products/{id}` |
  | `EXPERIENCE` | `https://www.marocsphere.com/experiences/{id}` |
  | `ARTISAN` | `https://www.marocsphere.com/artisans/{id}` |
  | `GUIDE` | `https://www.marocsphere.com/guides/{id}` |
  | `LANDMARK` | none today: add them with the public landmark pages |

- **The other addresses:** the home page, the marketplace and the blog articles, as today. An article's `<lastmod>` is the day it
  changed, not the day of the build: search engines stop trusting dates that always move.
- **Split:** one file holds at most 50 000 addresses and 50 MB. Past that, `sitemap.xml` becomes an index that names the other files.
- **Refresh:** a hidden product must be gone within the hour, browser and proxy caches included. For example: read the API again after 50
  minutes, and send the file with `Cache-Control: public, max-age=300`.
- **Preview** (`SITE_INDEXING=off`): no sitemap, `/sitemap.xml` answers `404`.
- **States and translation keys:** none, no visitor sees it.

## What changed for existing screens

Nothing.
