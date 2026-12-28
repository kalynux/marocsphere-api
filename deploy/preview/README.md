# The preview on a sub-domain (D-90)

The site that answers on `marocsphere.com` stays as it is. The test site lives beside it, on the same Cloudflare account:

| Address | What |
|---|---|
| `test.marocsphere.com` | the site |
| `partner.test.marocsphere.com` | the partners' space |
| `admin.test.marocsphere.com` | the staff's space |
| `api.test.marocsphere.com` | the API |
| `images-test.marocsphere.com` | the images (R2; one level, for Cloudflare's own certificate) |

Follow [`../SERVER.md`](../SERVER.md), with these differences.

- **Step 3, R2:** connect the preview's bucket to `images-test.marocsphere.com`.
- **Step 4, the API's stack.** Environment tab: `GHCR_OWNER=kalynux`, `API_HOST=api.test.marocsphere.com`, `APP_ENV=preview`,
  `API_TAG=test`, `BACKUP_TAG=test`, and for the AI engine `COMPOSE_PROFILES=ai`, `AI_ENGINE_TAG=test`. The tag `test` is what the
  branch `main` publishes. In `api/.env`:

  ```
  AUTH_COOKIE_DOMAIN=.test.marocsphere.com
  CORS_ALLOWED_ORIGINS=https://test.marocsphere.com,https://partner.test.marocsphere.com,https://admin.test.marocsphere.com
  SITE_URL=https://test.marocsphere.com
  PARTNER_URL=https://partner.test.marocsphere.com
  ADMIN_URL=https://admin.test.marocsphere.com
  STORAGE_PUBLIC_BASE_URL=https://images-test.marocsphere.com
  ```

  The cookie's domain matters: with `.marocsphere.com`, the test site's session would also be sent to the real one.
- **Step 4, the web apps:** one Compose service instead of three, from [`docker-compose.web.yml`](docker-compose.web.yml), with
  `GHCR_OWNER=kalynux` and `PREVIEW_HOST=test.marocsphere.com`.
- **Step 5, DNS:** remove nothing. Add two **A** records to the server's IP, both **DNS only** (grey cloud): `test` and `*.test`.
- **Step 6 is not done:** the current site stays.
- The simulated data and the AI engine: [`../README.md`](../README.md#a-preview-d-73).

Check, once the certificates are there:

```bash
curl -s https://api.test.marocsphere.com/api/public/platform        # "environment":"preview"
curl -sI https://test.marocsphere.com/ | grep -i x-robots-tag       # noindex
curl -sI https://marocsphere.com/ | head -1                         # the current site still answers
```
