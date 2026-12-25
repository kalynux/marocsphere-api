# Approximate prices in EUR and USD

> For: the landing site (visitors and clients). Added 2026-12-25 (P1.0), last changed 2026-12-25 (P1.0).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Every price and every charge is in dirhams (MAD). For foreign visitors a page may also show an
approximate price in euros or dollars, worked out with these rates.

**Screens that need it:** every page that shows a price.

## The flow

1. The site starts → [`GET /api/public/fx-rates`](#get-apipublicfx-rates) once → it keeps the rates for the visit.
2. `data` is `null` → show MAD only.
3. A price of 35000 centimes is 350 MAD; × `rates.EUR` gives the euros: "350 MAD (≈ 32 €)".

## Endpoints

| Endpoint | What it does |
|---|---|
| [`GET /api/public/fx-rates`](#get-apipublicfx-rates) | How much of each currency one MAD buys; `data` is `null` when there are no rates less than 72 hours old. |

### `GET /api/public/fx-rates`

How much of each currency one MAD buys; `data` is `null` when there are no rates less than 72 hours old.

| | |
|---|---|
| Who may call it | Anyone, signed in or not |
| Authentication | None |
| Rate limit | None |
| Side effects | None |

**Example request**

```http
GET /api/public/fx-rates HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | object | yes | The rates; `null` when there are none, or none less than 72 hours old |
| `data.base` | string | no | Always `MAD` |
| `data.rates` | object | no | How much of each currency one MAD buys: keys `EUR` and `USD` |
| `data.updatedAt` | string (UTC time) | yes | When the source last changed them |
| `data.fetchedAt` | string (UTC time) | no | When the server read them |
| `data.attribution` | object | yes | When set, show it linked next to the converted prices: the source requires it |
| `data.attribution.text` | string | no | Text of the link |
| `data.attribution.url` | string | no | Its address |

```json
{
  "success": true,
  "data": {
    "base": "MAD",
    "rates": { "USD": 0.0968, "EUR": 0.0905 },
    "updatedAt": "2026-12-25T10:54:25.914Z",
    "fetchedAt": "2026-12-25T10:54:25.914Z",
    "attribution": null
  }
}
```

**Errors:** only the ones every endpoint can answer ([basics.md](basics.md)).

**Paging and sorting:** not a list.

## What the frontend must build

- **Screens:** the currency choice, the approximate price beside each price.
- **States:** loading, empty, error (with a retry), success; no rates (MAD only).
- **Translation keys** (every language of the app: landing and partner-dash fr, en, ar;
  admin-dash fr, en): the shared error texts of [basics.md](basics.md), and the texts of the
  screens. Suggested names: `FX.ERROR.<CODE>` and `FX.<KEY>`.
- **Rules to respect:** round, and mark the price as approximate; the client always pays the MAD price; show `attribution` with its link when it is there; `simulated` holds `EXCHANGE_RATES` when the rates are made up.

## What changed for existing screens

Nothing: this document describes the API as it already is.
