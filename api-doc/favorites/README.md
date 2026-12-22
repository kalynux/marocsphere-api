# Favorites

Step 3.6. Source: `modules/favorites/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

A client keeps products, experiences, artisans and guides. Only what is on the marketplace can be
added; a favorite **stays** when its item leaves the marketplace and is then shown as
unavailable. At most **500** per client.

| Endpoint | Who | What |
|---|---|---|
| `GET /api/client/favorites?itemType=&page=&limit=` | CLIENT | My favorites, newest first, with their cards |
| `GET /api/client/favorites/ids?itemType=` | CLIENT | Every favorite id of one kind |
| `POST /api/client/favorites` | CLIENT | Add one |
| `DELETE /api/client/favorites/{itemType}/{itemId}` | CLIENT | Remove one |

`itemType` is `PRODUCT`, `EXPERIENCE`, `ARTISAN` or `GUIDE`.

---

## Adding and removing

```http
POST /api/client/favorites
{ "itemType": "PRODUCT", "itemId": "5eed00090000000000000001" }
```

`201` when added, `200` when it already was a favorite (nothing changes): a heart can be clicked
twice safely. `data` is the favorite, as in the list below.

| Error | When |
|---|---|
| `404 NOT_FOUND` | Nothing on the marketplace has this id (unknown, draft, suspended artisan, unlisted guide…) |
| `409 FAVORITE_LIMIT_REACHED` | Already 500 favorites |
| `400` | `itemType` missing or not one of the four |

`DELETE /api/client/favorites/PRODUCT/5eed00090000000000000001` answers `200` whether or not it was
a favorite.

---

## The list

```json
{
  "id": "5eed000d0000000000000001",
  "itemType": "PRODUCT",
  "itemId": "5eed00090000000000000001",
  "available": true,
  "item": { "id": "5eed00090000000000000001", "name": "Tajine émaillé de Safi", "…": "…" },
  "createdAt": "2026-12-22T14:12:18.565Z"
}
```

`item` is the card the marketplace shows for that kind:

| `itemType` | `item` is | Described in |
|---|---|---|
| `PRODUCT` | a product card | [catalog](../catalog/README.md) |
| `EXPERIENCE` | an experience card | [experiences](../experiences/README.md) |
| `ARTISAN` | the artisan's public profile | [artisans](../artisans/README.md) |
| `GUIDE` | the guide's public profile | [guides](../guides/README.md) |

`available: false` and `item: null` once the item left the marketplace; the client can still
remove it.

**Hearts.** `GET /api/client/favorites/ids?itemType=PRODUCT` answers
`{ "itemType": "PRODUCT", "itemIds": ["…", "…"] }`: every product id the client keeps, to fill the
hearts on a list without loading cards.

Closing the client's account deletes their favorites.
