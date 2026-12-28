# The preview on a sub-domain (D-90)

The site that answers on `marocsphere.com` stays as it is. So does the older one on `test.marocsphere.com`, a name already taken. The test site lives beside it, on the same Cloudflare account:

| Address | What |
|---|---|
| `preview.marocsphere.com` | the site |
| `partner.preview.marocsphere.com` | the partners' space |
| `admin.preview.marocsphere.com` | the staff's space |
| `api.preview.marocsphere.com` | the API |
| `images-preview.marocsphere.com` | the images (R2; one level, for Cloudflare's own certificate) |

Follow [`../SERVER.md`](../SERVER.md), with these differences.

- **Step 3, R2:** connect the preview's bucket to `images-preview.marocsphere.com`.
- **Step 4, the API's stack.** Environment tab: `GHCR_OWNER=kalynux`, `API_HOST=api.preview.marocsphere.com`, `APP_ENV=preview`,
  `API_TAG=test`, `BACKUP_TAG=test`, and for the AI engine `COMPOSE_PROFILES=ai`, `AI_ENGINE_TAG=test`. The tag `test` is what the
  branch `main` publishes. In `api/.env`:

  ```
  AUTH_COOKIE_DOMAIN=.preview.marocsphere.com
  CORS_ALLOWED_ORIGINS=https://preview.marocsphere.com,https://partner.preview.marocsphere.com,https://admin.preview.marocsphere.com
  SITE_URL=https://preview.marocsphere.com
  PARTNER_URL=https://partner.preview.marocsphere.com
  ADMIN_URL=https://admin.preview.marocsphere.com
  STORAGE_PUBLIC_BASE_URL=https://images-preview.marocsphere.com
  ```

  The cookie's domain matters: with `.marocsphere.com`, the test site's session would also be sent to the real one.
- **Step 4, the web apps:** one Compose service instead of three, from [`docker-compose.web.yml`](docker-compose.web.yml), with
  `GHCR_OWNER=kalynux` and `PREVIEW_HOST=preview.marocsphere.com`. `LANDING_TAG=vX.Y.Z-preview` pins the public site alone, `PARTNER_TAG` the partner dashboard.
- **Step 5, DNS:** remove nothing. Add two **A** records to the server's IP, both **DNS only** (grey cloud): `preview` and `*.preview`.
- **Step 6 is not done:** the current site stays.
- The simulated data and the AI engine: [`../README.md`](../README.md#a-preview-d-73).

Check, once the certificates are there:

```bash
curl -s https://api.preview.marocsphere.com/api/public/platform        # "environment":"preview"
curl -sI https://preview.marocsphere.com/ | grep -i x-robots-tag       # noindex
curl -sI https://marocsphere.com/ | head -1                         # the current site still answers
```
