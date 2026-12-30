# Cooperatives

> For: the landing site (visitors and clients). Added 2026-12-30 (D-211).
> The response format, errors and paging: [basics.md](basics.md).

## What it does

A cooperative brings artisans together. Its page tells its story, shows its artisans, what they sell, the workshops they lead,
and its papers. Staff write and publish it: a cooperative without a page is a name only (`hasPage: false`).

**A licence is `DECLARED`, `VERIFIED` or `EXPIRED`.** Only `VERIFIED` was read by MarocSphere, on `verifiedOn`. Never show a
declared one as proof, and show the three words differently.

**Screens that need it:** the list with its map, the page of one cooperative.

## Endpoints

All are public, and the lists count with the other public lists (300 calls a minute per address).

| Endpoint | What it does |
|---|---|
| `GET /api/public/cooperatives` | Those with a page, by name. `q` (part of the name), `craft` (a code), `page`, `limit` |
| `GET /api/public/cooperatives/{id}` | One page; `404 NOT_FOUND` when it is not on the site |
| `GET /api/public/cooperatives/{id}/products` | Its artisans' products, newest first; `offering=SALE` or `WORKSHOP`. The cards of [products.md](products.md): the `artisan` of a workshop is who leads it |
| `GET /api/public/artisans?cooperativeId={id}` | Its artisans ([artisans-and-guides.md](artisans-and-guides.md)) |
| `GET /api/public/cooperatives/search` | The sign-up's search ([sign-up.md](sign-up.md)): all of them, with or without a page |

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `id`, `name`, `city` | string | no | |
| `story` | object | no | `fr`, `en`, `ar` |
| `crafts[]` | string | no | Codes of the crafts ([artisans-and-guides.md](artisans-and-guides.md)) |
| `cover` | object | yes | The photo in three sizes ([photos.md](photos.md)) |
| `location` | object | yes | `latitude`, `longitude` |
| `artisanCount` | integer | no | Its artisans on the site |
| `verified` | boolean | no | `true`: MarocSphere read at least one paper that is still valid |
| `foundedYear` | integer | yes | One page only, like all below |
| `memberCount` | integer | yes | What the cooperative declares, members without an account included |
| `contact` | object | no | `phone`, `email`, `website`, each can be null |
| `licences[]` | object | no | `kind` (`REGISTRATION`, `LICENCE`, `LABEL`), `name`, `number`, `issuer`, `expiresOn`, `state`, `verifiedOn` |
