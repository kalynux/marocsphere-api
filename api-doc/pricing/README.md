# Price predictions

Step 3.9. Source: `modules/pricing/`. Shared rules (envelope, paging, roles):
[../README.md](../README.md).

The admin and data dashboards chart predicted prices (meals, hotels, taxis…) month by month. The
predictions come from an **n8n workflow** (D-62, contract in
[../assistant/N8N-CONTRACT.md](../assistant/N8N-CONTRACT.md#pricing)). With `AI_PROVIDER=fake` the
API makes up plausible prices from the reference price, the tier and the season. Nothing is stored.

| Endpoint | Permission | What |
|---|---|---|
| `GET /api/admin/pricing/cities` | `PRICING_VIEW` | The cities that can be asked about |
| `GET /api/admin/pricing/categories` | `PRICING_VIEW` | Categories and their items |
| `GET /api/admin/pricing/tiers` | `PRICING_VIEW` | `Standard`, `Luxury` |
| `GET /api/admin/pricing/evolution?…` | `PRICING_VIEW` | One prediction per month |

All are `GET` (the legacy evolution was a `POST`): they only read, so ADMIN_DATA has them too. SUPPORT does not by default.

## The lists

The values are the legacy model's and are sent to the workflow as they are: show them translated,
but send them back unchanged.

- **Cities** (29): Marrakech, Agadir, Fès, Rabat, Casablanca, Essaouira, Tanger, Chefchaouen,
  Ouarzazate, Meknès, Kénitra, Tétouan, Nador, Oujda, Béni Mellal, Safi, El Jadida, Ifrane, Midelt,
  Errachidia, Tinghir, Goulmima, Taroudant, Tiznit, Sidi Ifni, Merzouga, Zagora, Dakhla, Laâyoune.
- **Categories**:

  | `name` | `items` |
  |---|---|
  | `Restauration` | `Meal, Inexpensive Restaurant` · `Meal for 2, Mid-range Restaurant, Three-course` |
  | `Hebergement` | `Hotel (3 stars)` · `Hotel (5 stars)` |
  | `Transport` | `Taxi Start` · `Taxi 1km` |
  | `Tourisme & Loisirs` | `Entrance Fee` |
  | `Shopping` | `Local Crafts` |

- **Tiers**: `Standard`, `Luxury`.

`GET /categories` answers `[{ "name": "Restauration", "items": ["…", "…"] }, …]`.

## Evolution

```http
GET /api/admin/pricing/evolution?city=Marrakech&category=Hebergement&item=Hotel%20(3%20stars)&tier=Standard&from=2027-01&to=2027-12&referencePrice=12000
```

| Parameter | Rule |
|---|---|
| `city`, `category`, `item` | required, from the lists; `item` must belong to `category` |
| `tier` | `Standard` (default) or `Luxury` |
| `from`, `to` | required, `yyyy-MM`; `to` not before `from`; at most 36 months |
| `referencePrice` | national reference price in **centimes**, default 12000 (120 MAD, as the legacy dashboards sent) |

```json
{
  "data": {
    "city": "Marrakech", "category": "Hebergement", "item": "Hotel (3 stars)", "tier": "Standard",
    "referencePrice": 12000, "currency": "MAD",
    "months": [
      { "month": "2027-01", "price": 45000, "confidence": 0.82, "region": "Marrakech-Safi" },
      { "month": "2027-02", "price": null, "confidence": null, "region": null }
    ]
  }
}
```

Every month of the period is listed, in order. `price` is in **centimes** (45000 = 450.00 MAD);
`null` when the workflow gave nothing for that month (leave a gap in the chart).

| Error | When |
|---|---|
| `400 VALIDATION_ERROR` | A parameter is missing or not in the lists (`details.fields` names it) |
| `503 PRICING_UNAVAILABLE` | The workflow failed or timed out |
