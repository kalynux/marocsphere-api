# The preview on a sub-domain (D-202)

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
  `API_TAG=test`, `BACKUP_TAG=test`, `HSTS_SECONDS=86400`, and for the AI engine `COMPOSE_PROFILES=ai`, `AI_ENGINE_TAG=test`. The tag `test` is what the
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
  Each container replaces the real addresses by the test ones when it starts, in the pages and in the dashboards' security policy
  (`Content-Security-Policy`). The photos' address is `images-preview.marocsphere.com`; another one goes in `PREVIEW_IMAGES_HOST`.
- **Step 5, DNS:** remove nothing. Add two **A** records to the server's IP, both **DNS only** (grey cloud): `preview` and `*.preview`.
- **Step 6 is not done:** the current site stays.
- The simulated data and the AI engine: [`../README.md`](../README.md#a-preview-d-73).

Check, once the certificates are there:

```bash
curl -s https://api.preview.marocsphere.com/api/public/platform        # "environment":"preview"
curl -sI https://preview.marocsphere.com/ | grep -i x-robots-tag       # noindex
curl -sI https://marocsphere.com/ | head -1                         # the current site still answers
```

## One Dokploy service per program

Since 2026-12-29 the test site runs from the Dokploy project `deploy`, in five Compose services of source type **Raw**, one file each in [`dokploy/`](dokploy):

| Service | File | What to change in its Environment tab |
|---|---|---|
| 1. API et base de donnees | `api.yml` | `API_TAG`, and every setting of `api/.env` |
| 2. Fatima (IA) | `fatima.yml` | `AI_ENGINE_TAG`, `LLM_MODEL`, and every setting of `ai/.env` |
| 3. Site public | `site.yml` | `LANDING_TAG` |
| 4. Espace partenaire | `partenaire.yml` | `PARTNER_TAG` |
| 5. Espace admin | `admin.yml` | `WEB_TAG` |

The settings live in the **Environment** tab, not in File Mounts: change a line, Save, then Deploy. The API and Fatima speak on the
Docker network `marocsphere-fatima`, made once by hand (`docker network create marocsphere-fatima`). The database keeps its volume,
`marocsphere_mongo-data`, which Dokploy does not own: never delete it.

[`dokploy/bin/`](dokploy/bin) holds the server's commands (`mettre-a-jour`, `mettre-a-jour-site`, `mettre-a-jour-partenaire`,
`mettre-a-jour-tout`, `changer-modele`, `brancher-ia`, `creer-admin`). They change the same settings through Dokploy's API and deploy;
a failed start puts the previous version back. `marocsphere.sh` goes to `/usr/local/lib/`, the others to `/usr/local/bin/`, with LF line ends.
`brancher-dokploy` keeps the Dokploy key they use, in a file only root can read. Prefer `mettre-a-jour` to a change of `API_TAG` by hand:
it also runs the database migrations.
