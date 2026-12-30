# The passports of the objects

> For: the admin dashboard. Added 2026-12-30 (D-215).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

Staff write the passport of an object with its artisan, print its QR code and stick it on the object. The code opens
`/passport/{number}` on the landing site. Reading needs `COOPERATIVES_VIEW`, writing `COOPERATIVES_EDIT`.

- **The number is printed**: it never changes and is never given again. A passport is not deleted, only taken off the site.
- **Declared** is what the artisan says. **Verified** is what someone of the team saw, on that day. When the words of a fact change,
  it is no longer verified, unless another day is given.
- It goes on the site only with `MAKER` and `nameAgreedOn`, the day the artisan agreed that their name is published.
- Closing the artisan's account takes their passports off the site, and removes the name and the words.

## Routes

| Route | What it does | Answer |
|---|---|---|
| `GET /api/admin/passports` | Every one, the last number first. Paged. `q` (a number, or a part of the name), `published` | `200`, a list |
| `GET …/{id}` | One | `200` |
| `POST /api/admin/passports` | `productId` and `passport`: `name` (80), `uniquePiece`, `facts` (`kind`, `value`, `declaredOn`, `verifiedOn` or null), `words` (500, or null), `nameAgreedOn` (or null). Not on the site yet | `201` |
| `PUT …/{id}` | The `passport` fields alone | `200` |
| `POST …/{id}/publish`, `POST …/{id}/withdraw` | Puts it on the site, takes it off | `200` |

Each answers a passport: the fields above, `id`, `number`, `artisan`, `cooperative` and `product` (`id`, `name`, `onSite`; the first two may be null),
`complete` (it can be published), `publishedAt` (null when it is not on the site), `createdAt`, `updatedAt`. A fact also has `verifiedBy`, a staff
account, or null.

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

## Errors

| Code | Status | When |
|---|---|---|
| `NOT_FOUND` | 404 | No such passport or product |
| `PASSPORT_INCOMPLETE` | 409 | Publishing without `MAKER` or `nameAgreedOn`, or removing one while it is on the site |
| `VALIDATION_ERROR` | 400 | A day to come, or a kind twice (`facts`, `nameAgreedOn`) |
| `CONFLICT` | 409 | Changed meanwhile: read it again |
