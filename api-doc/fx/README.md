# Display currencies (EUR, USD)

Step 3.13 (ADR-002 D-9, D-39). Source: `modules/fx/`. Shared rules: [../README.md](../README.md).

Every price is in MAD and every charge is in MAD. For foreign visitors a page may also show an
**approximate** price in euros or dollars, from these rates.

```
GET /api/public/fx-rates
```

```json
{
  "base": "MAD",
  "rates": { "EUR": 0.090513, "USD": 0.096804 },
  "updatedAt": "2026-12-23T00:00:01Z",
  "fetchedAt": "2026-12-23T03:01:12Z",
  "attribution": { "text": "Rates By Exchange Rate API", "url": "https://www.exchangerate-api.com" }
}
```

- `rates`: how much of each currency one MAD buys. `35000` centimes (350 MAD) × `0.090513` ≈
  31.68 €. Round, and mark it approximate ("≈ 32 €"); the client pays 350 MAD.
- **`data` is `null`** when there are no recent rates (none fetched yet, or older than 72 h, or
  `FX_PROVIDER=none`): show MAD only.
- **`attribution` set**: show it, linked, next to the converted prices. The open feed's terms
  require it.
- The server fetches the rates at most once a day (`FX_PROVIDER`, `FX_RATES_URL`). In development
  `FX_PROVIDER=fake` gives fixed rates; production refuses the fake.
