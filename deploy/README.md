# Deploying marocsphere-api

The operational doc for this repo's production stack. The VPS itself is chosen and set up at
Step 5 of the restructure plan (D-10). Until then this file is written but has not been tested on
a real host. The places to check on the first deploy are marked **⚠ Step 5**.

| | |
|---|---|
| Serves | `https://api.marocsphere.com` (`API_HOST`) |
| Dokploy project | `MarocSphere-Backend` |
| Dokploy stack | `marocsphere-api` (type: Compose, source: **Raw**) |
| Services | `api` ×1 · `mongo` (single-member `rs0`) · `mongo-init` (one-shot) |
| Image | `ghcr.io/kalynux/marocsphere-api` |
| Release branch | `production` → `:production` + `:latest` + `:sha-xxxxxxx` (`main` → `:test`) |

## Files

| File | What it does |
|---|---|
| `deploy/docker-compose.prod.yml` | The stack. This is the source of truth: re-paste it into Dokploy after every change. |
| `Dockerfile` | `builder` + `runtime`. The runtime image also runs the migrations. |
| `.github/workflows/release.yml` | Builds and pushes the image. Deploys nothing. |
| `.github/workflows/ci.yml` | Tests and image build on every push. Publishes nothing. |
| `.env.example` | Every variable the API reads. The production copy is a Dokploy File Mount. |

## Configuration: two places

**The API's settings and secrets.** These go in a Dokploy **File Mount** at `api/.env` (see the
`env_file` note at the top of the compose file). Start from `.env.example`, then:

- `JWT_SECRET` is a **new** random value, never the one from your laptop.
- `CORS_ALLOWED_ORIGINS` lists the production frontends.
- `PLATFORM_COMMISSION_PERCENT` is `5` for now (D-31).
- `AUTH_COOKIE_DOMAIN=.marocsphere.com` and `AUTH_COOKIE_SECURE=true`: the login cookie shared
  by the site and the dashboards (D-40). The app refuses to start in production without both.
- `CORS_ALLOWED_ORIGINS` must list exact origins (`https://marocsphere.com,https://<dashboard>.marocsphere.com,…`),
  never `*`: the browsers send the login cookie with their calls.
- Product images go to **Cloudflare R2** (Step 3.3). Set `STORAGE_PROVIDER=r2`,
  `STORAGE_PUBLIC_BASE_URL` (the bucket's public `https://` address, such as
  `https://images.marocsphere.com`), `R2_ENDPOINT` (`https://<account id>.r2.cloudflarestorage.com`),
  `R2_BUCKET`, and an R2 API token's `R2_ACCESS_KEY_ID` and `R2_SECRET_ACCESS_KEY`, limited to
  that bucket with *Object Read & Write*. The app refuses to start in production with local
  storage or an `http://` image address: the container's disk is not kept between releases.
- **Payments: production cannot start yet.** Bookings (Step 3.5) take payments through a fake
  provider until Stripe is plugged in (Step 3.12), and the app refuses `PAYMENT_PROVIDER=fake` in
  production (D-49, D-55). Until then, deploy the `:test` image only. The booking rules keep their
  `.env.example` defaults (`BOOKING_PAYMENT_MINUTES=30`, `BOOKING_CONFIRM_HOURS=48`,
  `BOOKING_AUTO_COMPLETE_HOURS=48`, `BOOKING_FREE_CANCEL_HOURS=48`) unless the owner changes them.
- **AI (Step 3.9, D-62):** the assistant and the price predictions are n8n workflows. Set
  `AI_PROVIDER=n8n`, `AI_ASSISTANT_WEBHOOK_URL`, `AI_PRICING_WEBHOOK_URL` (each workflow's
  *Production URL*) and `AI_WEBHOOK_SECRET` (at least 32 characters, the same value the Webhook
  nodes check with Header Auth on `X-Webhook-Secret`). Optional: `AI_HEALTH_URL` (n8n's
  `/healthz`), shown in `/api/health/ready` but never failing it. The app refuses `AI_PROVIDER=fake`
  in production. Contract: `api-doc/assistant/N8N-CONTRACT.md`.
- `JOBS_ENABLED=true` (the default): the booking jobs run, and two API copies never run the same
  job at once (a lock in the `shedlock` collection).
- Leave out `SEED_PASSWORD` (the seed refuses to run in production) and `MAIN_ADMIN_PASSWORD`
  (passed to one command only, see "First deploy").
- `APP_ENV`, `PORT` and `MONGO_URI` are set by the compose file. You don't need to add them.

**The stack's wiring.** These go in the Dokploy **Environment** tab. The app never reads them.

| Variable | Value |
|---|---|
| `GHCR_OWNER` | `kalynux` |
| `API_TAG` | `production`, or `sha-xxxxxxx` to pin a build |
| `API_HOST` | `api.marocsphere.com` |
| `BIND_ADDR` | `127.0.0.1`, or the host's Tailscale IP to reach Mongo from your laptop |

## First deploy

1. Paste the compose file into the stack. Add the File Mount and the Environment values.
2. **Deploy**, without `--build`.
3. Migrations: `docker compose -p <project> run --rm api migrate up`, then run `migrate status`
   and check that it shows nothing pending.
4. Main admin account: production starts empty except for this one account (D-33), a
   **SUPER_ADMIN** (level 1, D-64). On the
   server, type the password at the prompt (it stays out of the shell history and the `.env`),
   then create the account:

   ```bash
   read -rs MAIN_ADMIN_PASSWORD && export MAIN_ADMIN_PASSWORD   # at least 12 characters
   docker compose -p <project> run --rm -e MAIN_ADMIN_PASSWORD api admin create-main --email <owner email>
   unset MAIN_ADMIN_PASSWORD
   ```

   It prints `main super admin created`. Re-running it is harmless: once a SUPER_ADMIN exists it
   does nothing. Sign in to admin-dash with that email to check. The other staff are created
   from admin-dash (`/api/admin/staff`, `/api/admin/support-agents`).

   A **DEVELOPER** account (level 0: everything, SUPER_ADMINs included) is never created
   through the API. If one is really needed in production, the same way with
   `DEVELOPER_PASSWORD` and `admin create-developer --email <email> --allow-production`; without
   the flag the command refuses when `APP_ENV=production`.
5. Verify (below).

## Releasing a change

```bash
git checkout production && git merge main && git push
```

1. Wait for a green **CI** run and a green **Release image** run on that commit. Release does
   not wait for CI, so a failing test still produces an image.
2. If the release has new migrations, run `migrate up --dry-run`, then `migrate up`.
3. Press **Deploy**.

## Rolling back

`production` is a moving tag. Every release prints an immutable tag in its Actions summary
(`API_TAG=sha-1a2b3c4`). Put the previous one in the Environment tab and press **Deploy**.
Migrations are forward-only, so a rollback never undoes one. Each migration must keep working
with the previous image.

## Verifying

```bash
curl -s https://api.marocsphere.com/api/health/live     # {"success":true,...}
curl -s https://api.marocsphere.com/api/health/ready    # "mongo":"UP"
curl -s -o /dev/null -w '%{http_code} -> %{redirect_url}\n' http://api.marocsphere.com/api/health/live   # 301 → https
```

## Gotchas inherited from wi-mall

- **Press Deploy, not Restart**, after changing the Environment. A restart reuses the old
  container and its old values.
- **`-p <project>` is not optional** in shell commands. Without it, compose invents a project
  name and operates on a second, empty stack.
- **`manifest unknown` on pull**: the `production` branch was never pushed, the `sha-` tag is
  mistyped, or Dokploy's GHCR credential expired (Settings → Registry).
- **⚠ Step 5**: check which ACME challenge the new host's Traefik uses before relying on
  the HTTP → HTTPS redirect (see the compose file's labels). `api` stays **DNS only** (grey cloud)
  at Cloudflare (plan, 5.4).
