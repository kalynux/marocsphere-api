# The passport of an object

> For: the landing site. Added 2026-12-30 (D-215).
> The response format and errors: [basics.md](basics.md).

## What it does

A QR code stuck on an object opens `/passport/{number}`: who made it, where, with what, how, in how many hours. No sign-in.
A passport is of one object, not of a product: the object may be sold and its product gone.

**Screens that need it:** the page the code opens, made for a phone; a link on the product's page.

| Route | What it does | Answer |
|---|---|---|
| `GET /api/public/passports/{number}` | One | `200`, a passport; `404 NOT_FOUND` when it is not on the site, or no longer |
| `GET /api/public/passports?productId=` | Those of a product, the last first, 12 at most | `200`, a list of `{number, name}` |

## A passport

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `number` | integer | no | Printed under the code. It never changes |
| `name` | string | no | The object, 80 characters at most |
| `uniquePiece` | boolean | no | There is only one |
| `coverUrl`, `coverSizes` | string, object | yes | The product's photo, as in [products.md](products.md) |
| `facts` | array | no | See below |
| `words` | string | yes | The artisan's own words, 500 characters at most |
| `artisan`, `product` | object | `artisan` yes | `id`, `name` (always `null` for the artisan: their name is in the facts, with their agreement), `onSite` (the page can be opened) |
| `cooperative` | object | yes | `id`, `name`, `onSite`. Its next departures: [departures.md](departures.md) with `cooperativeId` |
| `updatedAt` | string (UTC time) | no | The last change |

## The facts

| `kind` | Meaning |
|---|---|
| `MAKER` | Who made it |
| `PLACE` | Where: the workshop or the cooperative, and the city |
| `MATERIAL` | What it is made of |
| `TECHNIQUE` | How |
| `WORK_TIME` | How long it took |

Each has `value` (200 characters at most), `declaredOn` (the day the artisan told it) and `verifiedOn` (the day someone of the
team saw it, or `null`). Always in this order; one the artisan does not know is absent. **Never show a declared fact as a verified
one**, and never a medal, a score or "certified" beside them: a passport is neither a label nor a certificate.
