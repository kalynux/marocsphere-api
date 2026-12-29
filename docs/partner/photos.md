# Photos and their sizes

> For: the landing site, partner-dash and admin-dash. Added 2026-12-29 (P5.2). Sign-in, the response format, errors and
> paging: [basics.md](basics.md).

## What it does

Each photo of a product or an experience comes in three sizes, so that a page downloads only the pixels it shows. The
API makes them when the artisan or the guide sends the photo: the right way up, as WebP, without the hidden data of the
phone (the place, the device).

**Screens that need it:** every screen that shows a photo of a product or an experience.

## The three sizes

| Size | Width at most | For |
|---|---|---|
| `card` | 480 pixels | A card in a list, a thumbnail |
| `page` | 960 pixels | A photo across a phone, or half a computer screen |
| `full` | 1600 pixels | A photo alone on the screen, sharp screens |

- The proportions of the photo are kept. A photo is **never enlarged**: a small one has smaller sizes than the table says,
  and two or three of them can be the same file, with the same address. Read `width`, never assume 480.
- A very tall photo is at most three times as high as the width of the size (1440, 2880, 4800 pixels), so it is narrower.

## Where they are in the answers

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `images[].sizes` | object | yes | The sizes of one image |
| `coverSizes` | object | yes | The sizes of the cover, beside `coverUrl` |

Both have the same shape:

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `card`, `page`, `full` | object | no | One size |
| `card.url` (and `page.url`, `full.url`) | string | no | Its permanent address: use it as it is, never build one |
| `card.width` | integer | no | Its width in pixels |
| `card.height` | integer | no | Its height in pixels |

- `coverSizes` is `null` when there is no image. Both are `null` for an image stored before 2026-12-29: show `url` or
  `coverUrl` then.
- `url` and `coverUrl` are still there: they are the `full` size.
- The products of a checkout and of an order have no sizes yet: only `imageUrl`, the `full` size.

## Showing a photo

Give the browser the three addresses with their widths, and how wide the photo is on the page: it takes the smallest one
that is sharp enough. `width` and `height` keep its place while it loads.

```html
<img
  [src]="s.card.url"
  [attr.srcset]="s.card.url + ' ' + s.card.width + 'w, ' + s.page.url + ' ' + s.page.width + 'w, ' + s.full.url + ' ' + s.full.width + 'w'"
  sizes="(min-width: 1024px) 33vw, (min-width: 640px) 50vw, 100vw"
  [attr.width]="s.card.width" [attr.height]="s.card.height"
  [alt]="product.name" loading="lazy" decoding="async" />
```

`sizes` is the width of the photo **on your page**, not one of ours: the example is a grid of one, two, then three cards.
When two sizes have the same width, list it once.

| Where | `sizes` |
|---|---|
| A grid of cards, one to three on a line | as in the example |
| A thumbnail of 56 pixels | `56px`, or only `card.url` without `srcset` |
| The photo of a page, half of a computer screen | `(min-width: 1024px) 50vw, 100vw` |
| A photo alone on the screen | `100vw` |

The first photo of a page is the one people wait for: no `loading="lazy"` on it, and `fetchpriority="high"`.

## What the frontend must build

- **Screens:** one shared photo component that takes the sizes, the alternative text and `sizes`, used by every card, page and
  thumbnail.
- **States:** no image or a failed one (today's stand-in picture); `null` sizes (show the address alone).
- **Rules to respect:** never build or change an address; never ask for the photo as it was sent, it is not published.

## What changed for existing screens

Nothing breaks: `url` and `coverUrl` work as before. They now give a WebP of at most 1600 pixels instead of the file that was
sent, so pages are already lighter; the cards need `coverSizes` to download card-sized photos.
