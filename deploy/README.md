# Deploying marocsphere-api

The operational doc for this repo's production stack. The VPS itself is chosen and set up at
Step 5 of the restructure plan (D-10). No real host has run this file yet, but the whole setup
runs on a laptop with [`rehearsal/`](rehearsal/README.md): the four stacks, the published
images, Traefik and a stand-in for R2, with the checks below. The places to check on the first
real deploy are marked **⚠ Step 5**.

**The first deploy is a preview** (D-73): hosted exactly like production, but with the
stand-ins for Stripe, DHL and the n8n assistant, and a "test site" banner in every app. See
[A preview](#a-preview-d-73) and [From preview to production](#from-preview-to-production).

| | |
|---|---|
| Serves | `https://api.marocsphere.com` (`API_HOST`) |
| Dokploy project | `MarocSphere-Backend` |
| Dokploy stack | `marocsphere-api` (type: Compose, source: **Raw**) |
| Services | `api` ×1 · `mongo` (single-member `rs0`) · `mongo-init` (one-shot) · `backup` (awake once a day) |
| Images | `ghcr.io/kalynux/marocsphere-api` · `ghcr.io/kalynux/marocsphere-backup` |
| Release branch | `production` → `:production` + `:latest` + `:sha-xxxxxxx` (`main` → `:test`) |

## Files

| File | What it does |
|---|---|
| `deploy/docker-compose.prod.yml` | The stack. This is the source of truth: re-paste it into Dokploy after every change. |
| `Dockerfile` | `builder` + `runtime`. The runtime image also runs the migrations. |
| `deploy/backup/` | The image that makes and restores the backups, and its settings (`.env.example`). See [Backups](#backups). |
| `.github/workflows/release.yml` | Builds and pushes the two images. Deploys nothing. |
| `.github/workflows/ci.yml` | Tests and image build on every push. Publishes nothing. |
| `.env.example` | Every variable the API reads, with the preview's values. The server's copy is a Dokploy File Mount. |
| `deploy/rehearsal/` | The server's setup on a laptop: the four stacks, Traefik, an R2 stand-in, the checks ([README](rehearsal/README.md)). |
| `deploy/monitoring/` | The error service (GlitchTip), a stack of its own, the uptime checks, and what to do when an alert arrives ([README](monitoring/README.md)). |

## Configuration: two places

**The API's settings and secrets.** These go in a Dokploy **File Mount** at `api/.env` (see the
`env_file` note at the top of the compose file). Copy the whole `.env.example` there and replace
every value that contains `change-me`: it is already set for [a preview](#a-preview-d-73). What the
settings mean, and what production needs:

- `JWT_SECRET` is a **new** random value, never the one from your laptop.
- `DATA_ENCRYPTION_KEY` is a **new** random value (`openssl rand -base64 32`). It encrypts the bank
  accounts (RIB) of the artisans and guides (launch plan P1.11, D-81), and the app refuses to start without
  it. **Keep a copy in a password manager**, away from the server and from the database backups: with a
  backup but no key, no RIB can be read, and every partner types theirs again. See
  [Changing the encryption key](#changing-the-encryption-key).
- `CORS_ALLOWED_ORIGINS` lists the production frontends.
- `PLATFORM_COMMISSION_PERCENT` is `5` for now (D-31).
- `AUTH_COOKIE_DOMAIN=.marocsphere.com` and `AUTH_COOKIE_SECURE=true`: the login cookie shared
  by the site and the dashboards (D-40). The app refuses to start in production without both.
- `CORS_ALLOWED_ORIGINS` must list exact origins (`https://www.marocsphere.com,https://partner.marocsphere.com,https://admin.marocsphere.com`;
  the bare domain only redirects to www, D-69),
  never `*`: the browsers send the login cookie with their calls.
- Product images go to **Cloudflare R2** (Step 3.3). Set `STORAGE_PROVIDER=r2`,
  `STORAGE_PUBLIC_BASE_URL` (the bucket's public `https://` address, such as
  `https://images.marocsphere.com`), `R2_ENDPOINT` (`https://<account id>.r2.cloudflarestorage.com`),
  `R2_BUCKET`, and an R2 API token's `R2_ACCESS_KEY_ID` and `R2_SECRET_ACCESS_KEY`, limited to
  that bucket with *Object Read & Write*. The app refuses to start in production with local
  storage or an `http://` image address: the container's disk is not kept between releases.
- **Payments (Step 3.12, D-67): Stripe, with a live key.** Production refuses the fake provider
  and Stripe test keys, so it cannot start until the Hong Kong Stripe account (D-26) exists. Until
  then, run [a preview](#a-preview-d-73). Then set:
  - `PAYMENT_PROVIDER=stripe` and `STRIPE_SECRET_KEY`: the account's **live** secret key
    (`sk_live_…`), or better a restricted key with write access to PaymentIntents and Refunds.
  - In Stripe's dashboard, **Developers → Webhooks → Add endpoint**:
    `https://api.marocsphere.com/api/webhooks/stripe`, events
    `payment_intent.amount_capturable_updated`, `payment_intent.succeeded` (orders, 3.13),
    `payment_intent.payment_failed`, `payment_intent.canceled`, `charge.refunded`,
    `charge.dispute.created`. Put its signing
    secret (`whsec_…`) in `STRIPE_WEBHOOK_SECRET`.
  - Keep `STRIPE_API_VERSION=2024-06-20` (the version the code is written for) and leave
    `STRIPE_API_BASE` out. The frontends need the matching **publishable** key (`pk_live_…`)
    in their own config.
  - `EARNINGS_HOLD_DAYS=7` (ADR-002 D-8) unless the owner changes it.
  - The booking rules keep their `.env.example` defaults (`BOOKING_PAYMENT_MINUTES=30`,
    `BOOKING_CONFIRM_HOURS=48`, `BOOKING_AUTO_COMPLETE_HOURS=48`, `BOOKING_FREE_CANCEL_HOURS=48`)
    unless the owner changes them.

  A preview can use Stripe's test mode (`sk_test_…` with `APP_ENV=preview`); `stripe listen --forward-to <host>/api/webhooks/stripe` gives a laptop a signing
  secret.
- **Shipping (Step 3.13, D-68): DHL, not built yet.** Production refuses `SHIPPING_CARRIER=fake`,
  and the fake is the only carrier: **production cannot start until the DHL Express account
  exists** and its client is written (D-27, D-49). Until then, run [a preview](#a-preview-d-73).
  The order rules keep their `.env.example` defaults (`CHECKOUT_QUOTE_MINUTES=15`,
  `CHECKOUT_EXPIRY_MINUTES=30`, `ORDER_SHIP_DAYS=5`) unless the owner changes them.
- **EUR / USD display prices (Step 3.13, D-68):** `FX_PROVIDER=url` with
  `FX_RATES_URL=https://open.er-api.com/v6/latest/MAD` (ExchangeRate-API's open feed: no key,
  updated daily, asked at most once a day). Its terms require the credit **"Rates By Exchange Rate
  API"**, linked to `https://www.exchangerate-api.com`, wherever the converted prices show; the
  endpoint returns it as `attribution` for the frontends. `FX_PROVIDER=none` shows MAD only. The
  app refuses `FX_PROVIDER=fake` in production.
- **AI (Step 3.9, D-62):** the assistant and the price predictions are n8n workflows. Set
  `AI_PROVIDER=n8n`, `AI_ASSISTANT_WEBHOOK_URL`, `AI_PRICING_WEBHOOK_URL` (each workflow's
  *Production URL*) and `AI_WEBHOOK_SECRET` (at least 32 characters, the same value the Webhook
  nodes check with Header Auth on `X-Webhook-Secret`). Optional: `AI_HEALTH_URL` (n8n's
  `/healthz`), shown in `/api/health/ready` but never failing it. The app refuses `AI_PROVIDER=fake`
  in production. Contract: `docs/n8n/N8N-CONTRACT.md`.
  **Without the workflows (launch plan P1.14, D-77):** `AI_PROVIDER=none`; the webhook addresses, the secret and the
  health address are then not read. The
  apps hide the assistant and the price predictions, `/api/public/platform` lists both in `disabled`, and
  `/api/health/ready` shows `ai: OFF`. To turn them on later: the `n8n` settings above, then deploy again.
- **Community (launch plan P6.1, D-103):** the travellers' posts and interest groups are on without any setting. Someone reads the
  reports every day (admin-dash, "Reports"). Optional: `COMMUNITY_AUTO_HIDE_REPORTS` (3): how many people must report a post before it is
  hidden until staff look; `COMMUNITY_ENABLED=false` turns it all off: the landing site hides its pages, nothing is deleted, staff keep
  theirs. `migrate up` creates the eight first groups; staff change them in admin-dash.
- **Partners around a departure (D-216):** nothing to set. `NETWORK_COMMISSIONS_ALLOWED=true` lets staff write a part of the price for who proposes a
  departure and for MarocSphere: only after the written answer of the ministry (law 11-16).
- **Emails (launch plan P1.1, D-79): Gmail, for now.** Production refuses `EMAIL_PROVIDER=fake`, and
  any hosted API refuses a mail server without encryption and sign-in. Set:
  - `EMAIL_PROVIDER=smtp`, `SMTP_HOST=smtp.gmail.com`, `SMTP_PORT=587`, `SMTP_SECURITY=starttls`.
  - `SMTP_USERNAME`: the Google account that signs in. `SMTP_PASSWORD`: an **app password** of that
    account (Google Account → Security: turn on 2-Step Verification, then App passwords), without its
    spaces. It opens the whole mailbox: use an account kept for the platform, and delete the app password
    if it leaks. The API never reads the mailbox.
  - `EMAIL_FROM_ADDRESS` and `EMAIL_FROM_NAME`: the sender people see. When it is not the Google
    account itself, add it first in Gmail (Settings → Accounts → **Send mail as**); otherwise Gmail
    puts the account's own address in its place. `EMAIL_REPLY_TO` is optional.
  - `EMAIL_COMPANY_NAME` and `EMAIL_COMPANY_ADDRESS`: the legal footer, required in production.
  - `SITE_URL=https://www.marocsphere.com`, `PARTNER_URL=https://partner.marocsphere.com`,
    `ADMIN_URL=https://admin.marocsphere.com`: the links in the mails, required when hosted.
  - Check it: `docker compose -p <project> run --rm api mail test --to <your address>` sends the
    test mail in French, English and Arabic and prints `SENT` for each. Open one, *Show original*: SPF and
    DKIM say `PASS`.

  What a personal Gmail account cannot do: sign with our domain (DKIM is `gmail.com`'s, so mails go
  to spam more easily, and a strict DMARC policy on `marocsphere.com` would block them), and send more than
  its daily limit (past it the mails wait and leave once Google lifts it; one older than two days is given up). Another mail server only changes these
  settings.
- **The stop link of the mails (launch plan P1.2, D-78).** Mails about reviews and messages end with a link to
  `SITE_URL/stop-emails`: **deploy the landing site that has this page before this version of the API**, or the
  link opens a "page not found". The link is signed with a key made from `JWT_SECRET`: after a new secret, the
  links of older mails stop working (people still have the switches in their profile).
- **Confirmation of addresses (launch plan P1.4, D-84).** A new person cannot pay, book, write to a partner or publish before
  they open the link of a mail, which leads to `/verify-email` on `SITE_URL` or `PARTNER_URL`: **deploy the landing site
  and partner-dash that have this page before this version of the API**. Where `EMAIL_ALLOW_LIST` applies (a preview), only
  its addresses receive the link: staff confirm the other testers by hand, on the account's page in admin-dash.
- **Change of the email address (launch plan P1.5, D-86).** The mail leads to `/change-email` on `SITE_URL`, `PARTNER_URL` or
  `ADMIN_URL`: **deploy the three apps that have this page before this version of the API**. Where `EMAIL_ALLOW_LIST` applies (a
  preview), the new address must be on the list too, or its link never arrives.
- **Limits against abuse (launch plan P1.10, D-82).** The `RATE_LIMIT_*` and `LOGIN_*` lines keep their
  `.env.example` defaults; a limit is written `calls/time` (`30/10m`). Login, sign-up, password resets, address confirmations, the public lists
  and the stop link are counted per internet address, which the API reads from what Traefik adds to `X-Forwarded-For`:
  - The names stay **DNS only** at Cloudflare. If one is ever proxied, every visitor arrives with one of
    Cloudflare's addresses and they share one limit: change how the API reads the address first.
  - A request with no public address is not counted: the landing site's own server over
    `dokploy-network`, a laptop, the rehearsal.
  - **⚠ Step 5**, check it from your own computer. The first 30 answers are `400`, the 31st is `429` (your
    connection cannot sign in for the next 10 minutes). Only `400` means that Traefik does not pass on the
    visitor's address, so these limits do nothing; the API's log then says so once (`The proxy does not
    pass on…`). If the names ever get `AAAA` records, check with `curl -4` and with `curl -6`:

    ```bash
    for i in $(seq 31); do curl -s -o /dev/null -w '%{http_code}\n' -X POST \
      -H 'Content-Type: application/json' -d '{}' https://api.marocsphere.com/api/auth/login; done
    ```
- **Monitoring (launch plan P1.13, D-85).** Set up once with [monitoring/README.md](monitoring/README.md), which gives both
  addresses. They are secrets.
  - `ERROR_TRACKING_DSN`: where unexpected errors and failed or late jobs go. **Production refuses to start without it.** A
    preview starts, and its errors are then only in the log.
  - `MONITORING_HEARTBEAT_URL`: Better Stack's heartbeat. The API starts without it and does not say so: nobody would hear
    that the jobs or the error service stopped.
  - `LOG_FORMAT=logstash`: one JSON object per log line, with its `requestId`. Find a request with
    `docker logs <api container> 2>&1 | grep '<requestId>'`.
  - `RATE_LIMIT_ERROR_REPORTS` and `RATE_LIMIT_ERROR_REPORTS_TOTAL` keep their `.env.example` defaults.
- `JOBS_ENABLED=true` (the default): the mails are sent, the booking and earnings jobs run (payouts are prepared on the
  1st and the 15th at 07:00 Morocco time), and two API copies never run the same job at once (a
  lock in the `shedlock` collection).
- Leave out `SEED_PASSWORD` (the seed refuses to run in production) and `MAIN_ADMIN_PASSWORD`
  (passed to one command only, see "First deploy").
- `APP_ENV`, `PORT` and `MONGO_URI` are set by the compose file. You don't need to add them.

**The backup's settings** go in a second File Mount, `backup/.env`: [Backups](#backups).

**The stack's wiring.** These go in the Dokploy **Environment** tab. The app never reads them.

| Variable | Value |
|---|---|
| `GHCR_OWNER` | `kalynux` |
| `API_TAG` | `production`, or `sha-xxxxxxx` to pin a build |
| `BACKUP_TAG` | left out, or `sha-xxxxxxx` to pin the backup's image |
| `API_HOST` | `api.marocsphere.com` |
| `BIND_ADDR` | `127.0.0.1`, or the host's Tailscale IP to reach Mongo from your laptop |
| `HSTS_SECONDS` | left out in production (one year); `86400` on a preview. See [HTTPS only](#https-only-hsts) |

## First deploy

1. Paste the compose file into the stack. Add the two File Mounts (`api/.env`, and `backup/.env`: [Backups](#backups)) and the
   Environment values.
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
   the flag the command refuses when `APP_ENV` is `production` or `preview`.
5. Verify (below), then make a first backup: `docker compose -p <project> run --rm backup now`.

## HTTPS only (HSTS)

Launch plan P5.1, D-95. Traefik adds `Strict-Transport-Security` to every https answer: for that time, a browser opens the
name with https by itself and lets nobody pass a certificate warning. Each name of the four stacks sends its own
(`HSTS_SECONDS` in the four Environment tabs; an app's works once its compose file has the label); nothing covers all the
subdomains at once. `images.marocsphere.com` is Cloudflare's and sends none.

- **A browser keeps it.** Removing the setting changes nothing for those who already came. If a name must go back to plain
  http, set `HSTS_SECONDS=0` and press **Deploy** while https still works: each browser forgets it on its next visit. The
  ones that do not come back keep it for up to a year.
- So **an expired certificate closes the site** for those browsers, with no way around it.

## A preview (D-73)

Until Stripe and DHL exist, the stack runs as a **preview** on the real
addresses: the same compose file, the same images, the same checks, with three differences.

1. **Environment tab:** `APP_ENV=preview`, and `HSTS_SECONDS=86400` ([one day](#https-only-hsts), here and in the three apps' stacks). The API then keeps every production rule about
   hosting (the Secure cookie on `.marocsphere.com`, images on R2 over https, no
   developer account without `--allow-production`) and allows the stand-ins.
2. **File Mount:** `PAYMENT_PROVIDER=fake`, `SHIPPING_CARRIER=fake`, `AI_PROVIDER=fake`, and
   `FX_PROVIDER=url` (real rates; `fake` is allowed too). Nothing is charged, nothing is
   shipped, the assistant gives canned answers.
   **Emails:** `EMAIL_PROVIDER=smtp` with the settings above, and `EMAIL_ALLOW_LIST`: the addresses
   (`a@example.com`) or domains (`@example.com`) that may get mail. A preview is public, so every
   other mail is kept in the outbox and never sent; with an empty list, all of them.
   `EMAIL_PROVIDER=fake` is allowed too. The three `*_URL` settings are required.
3. **R2:** a bucket of its own, `marocsphere-preview`, with its own public address and an API
   token limited to it: everything uploaded during the preview goes when it ends. The preview's backups have theirs too,
   `marocsphere-preview-backups`.

Every app reads `GET /api/public/platform` and shows a yellow banner on every page: *test site,
nothing is charged, shipped or paid out*. The landing stack adds `SITE_INDEXING=off` so search
engines list nothing (its deploy/README.md).

**Everything entered in the preview is deleted before the launch** (owner, D-73): accounts,
products, orders, photos. Tell anyone who tries it.

**Simulated data (D-201).** After `migrate up`, `seed --preview` fills the preview with invented places, experiences,
products, bookings, orders, earnings, reviews and accounts (clients, artisans, guides, a DMC; never staff). They all sign in with `SEED_PASSWORD`, typed for that
one command, 12 characters or more, new and used nowhere else: `docker compose -p <project> run --rm -e SEED_PASSWORD api seed --preview`.

**The AI engine (D-201).** Instead of the canned answers: `COMPOSE_PROFILES=ai` in the Environment tab, the File Mount
`ai/.env` from `ai-engine/.env.example`, and in `api/.env` `AI_PROVIDER=n8n`,
`AI_ASSISTANT_WEBHOOK_URL=http://ai-engine:8090/webhook/assistant`, `AI_PRICING_WEBHOOK_URL=http://ai-engine:8090/webhook/pricing`
(answers "unavailable" for now) and the same `AI_WEBHOOK_SECRET` in both files.

Check it after each deploy:

```bash
curl -s https://api.marocsphere.com/api/public/platform
# {"success":true,"data":{"environment":"preview","simulated":["PAYMENTS","SHIPPING","ASSISTANT",...]}}
```

## From preview to production

When the Stripe account, the DHL account (and its client in this repo) and the n8n workflows
exist (without the workflows: `AI_PROVIDER=none`). Nobody depends on the preview's data, so the switch starts from an empty database.

1. **Release** the version with the DHL client (`production` branch, below), CI green.
2. **File Mount:** the real settings from "Configuration" above: `PAYMENT_PROVIDER=stripe` with
   the live keys, `SHIPPING_CARRIER=dhl` with its keys, `AI_PROVIDER=n8n` with the webhook
   URLs and secret (or `none`), `EMAIL_PROVIDER=smtp` with the company's name and address (`EMAIL_ALLOW_LIST` is
   ignored in production), `FX_PROVIDER=url` or `none`, `ERROR_TRACKING_DSN` if the preview ran without it; the R2 settings of the production bucket
   (`marocsphere-images`, its own token). Keep `JWT_SECRET` or make a new one: every preview
   session ends either way, since the accounts go. Make a new `DATA_ENCRYPTION_KEY`: nothing is left to read
   with the old one.
3. **Empty the data:** `docker compose -p <project> down -v` removes the containers **and the
   Mongo volume** (the preview's data, on purpose). In Cloudflare, move the custom domain
   `images.marocsphere.com` from the `marocsphere-preview` bucket to `marocsphere-images` (emptied
   of the legacy uploads), then delete the preview bucket and its token.
4. **Environment tab:** remove `APP_ENV` (production is the default) and, in the four stacks, `HSTS_SECONDS`. **Deploy.** The API
   refuses to start and lists what is missing if any stand-in is left: fix and deploy again.
5. `migrate up`, then create the main admin again ("First deploy", steps 3 and 4).
6. **Landing:** `SITE_INDEXING=on` (or remove it) and deploy; landing's `stripePublishableKey`
   in `environment.prod.ts` needs the live publishable key and a new image.
7. **Verify:** `/api/public/platform` shows `"environment":"production","simulated":[]` (and, with
   `AI_PROVIDER=none`, both names in `disabled`), the
   banner is gone from the three apps, a real card payment and a real DHL label go through.
8. **Backups:** a new pair of keys, the bucket `marocsphere-backups` with its rules and its token, in the File Mount
   `backup/.env` ([Backups](#backups)). **Deploy**, `backup now`, then `backup check latest` with the new private key. Then delete
   the preview's bucket (its lock rules first) and its token.
9. **Better Stack:** add the check of the Stripe webhook ([monitoring/README.md](monitoring/README.md), 2).

## Releasing a change

```bash
git checkout production && git merge main && git push
```

1. Wait for a green **CI** run and a green **Release image** run on that commit. Release does
   not wait for CI, so a failing test still produces an image.
2. If the release has new migrations, run `migrate up --dry-run`, then `migrate up`.
3. Press **Deploy**.

**The release of P1.11, on a server that already runs an earlier version**, is an exception to "the
previous image keeps working after a migration": its migration `0017-encrypt-ribs` removes the readable RIBs,
and the earlier version would prepare payouts without any, and lose the encrypted one of each payout it marks
paid or failed. Put `DATA_ENCRYPTION_KEY` in the File Mount, stop the
API (`docker compose -p <project> stop api`), then do steps 2 and 3. A first deploy has nothing special to do.

**The release of P2.8, on a server that already runs an earlier version**, is the other one: the earlier version does not
know the search keys that `0022-marketplace-filters` fills, and removes them from every artisan or guide profile it saves. That
partner is then found by no city or craft filter until they save their profile again. Stop the API the same way, then do steps 2
and 3. A rollback to an earlier version has the same effect on the profiles saved meanwhile.

**The release of P3.3, on a server that already runs an earlier version**, is the same kind: the earlier version does not write
the day a payment is charged, which `0024-money-figures` fills only once. A payment charged between the migration and the
deployment would be missing from the money figures for good. Stop the API the same way, then do steps 2 and 3. The payments
charged after a rollback are missing too.

**The release of P4.3, on a server that already runs an earlier version**, is the same kind: `0025-craft-codes` turns the crafts of
the artisans into codes, and the new version cannot read a craft that is a typed word. The earlier version would still write such
words. Put the three apps that send the codes online with it, stop the API the same way, then do steps 2 and 3. After a rollback,
the earlier version shows the codes as they are, finds an artisan by craft only once they have saved their profile again, and
writes words again. So make the migration run a second time before deploying the new one again: stop the API,
then

```bash
docker compose -p <project> exec mongo mongosh marocsphere --quiet --eval \
  'db.schema_migrations.deleteMany({ name: "0025-craft-codes" })'
```

and steps 2 and 3. It changes only the crafts that are not codes.

## Changing the encryption key

When `DATA_ENCRYPTION_KEY` may have leaked, or when someone who had it leaves:

1. **File Mount:** put the current key in `DATA_ENCRYPTION_OLD_KEYS` and a new one
   (`openssl rand -base64 32`) in `DATA_ENCRYPTION_KEY`. Save the new one in the password manager too.
2. Press **Deploy**. The API reads both keys and writes with the new one.
3. Encrypt every RIB again:

   ```bash
   docker compose -p <project> run --rm api payouts encrypt-ribs --dry-run   # how many
   docker compose -p <project> run --rm api payouts encrypt-ribs
   ```

   It can run while the API runs. Run it until it says `encrypted 0 RIB(s)`: a payout prepared at the same
   moment may have been missed. When it says that some RIBs cannot be read, one of their
   keys is missing from `DATA_ENCRYPTION_OLD_KEYS`: add it and run it again.
4. Remove `DATA_ENCRYPTION_OLD_KEYS` and **Deploy**. Keep the old key in the password manager as long as a
   database backup made with it exists.

**The key is lost:** the payouts still work, but staff see every RIB masked, and the log says
`the RIB of … cannot be read`. Set a new key, then ask each partner to save their bank account
again. A payout keeps the copy it was made with: once its partner has saved, mark a pending one failed and make
it again. The RIBs of past payouts cannot be recovered (their last 4 digits stay).

## Backups

Launch plan P1.12, D-87. Every night at `BACKUP_AT` (UTC) the `backup` container copies the whole database, as it was at
one moment, encrypts the copy and sends it to a bucket of its own. **30 daily and 12 monthly** ones are kept. A crash of the
server costs at most the last day.

- **Two keys.** The server has the public one, which only locks. The private one opens the backups, and only the owner
  has it: somebody who breaks into the server cannot read the old backups. **Lost, every backup is useless.**
- **In it:** every collection, the shipping labels included. **Not in it:** the photos (they are in their own bucket, with no
  copy), the File Mounts (keep their secrets in the password manager), GlitchTip.
- **A RIB in a backup is encrypted twice:** a restored stack also needs the `DATA_ENCRYPTION_KEY` of that day.
- **A closed account** stays in the backups made before, for up to a year.
- **A failed backup** is tried again every 30 minutes. GlitchTip tells the first failure at once, then once a day; a
  missing one after 26 hours ([monitoring/README.md](monitoring/README.md)).

### Setting it up (once for the preview, once for production)

1. **The image**, the first time only: GitHub keeps a new image private, and the server then answers `denied` for the
   whole stack. GitHub → your packages → `marocsphere-backup` → Package settings → Change visibility → Public.
2. **The keys**, on your own computer:

   ```bash
   docker run --rm ghcr.io/kalynux/marocsphere-backup:production new-key
   ```

   Save the line `AGE-SECRET-KEY-…` in the password manager **and** in one other safe place. Never on the server.
3. **Cloudflare → R2 → Create bucket** `marocsphere-preview-backups` (production: `marocsphere-backups`). No public address. In its
   **Settings**:

   | Rule | Prefix | Days |
   |---|---|---|
   | Object lifecycle rule: delete objects | `daily/` | 30 |
   | Object lifecycle rule: delete objects | `monthly/` | 365 |
   | Bucket lock rule: retention | `daily/` | 30 |
   | Bucket lock rule: retention | `monthly/` | 365 |

   The lifecycle rules delete the old ones: nothing on the server does. The locks refuse to delete or replace one before its time, even with
   the server's own keys. To delete the bucket, remove its lock rules first.
4. **R2 → Manage API tokens → Create:** *Object Read & Write*, this bucket only.
5. **File Mount** `backup/.env`: copy [`backup/.env.example`](backup/.env.example) and fill it in: `BACKUP_PUBLIC_KEY` (the line `age1…`),
   `BACKUP_R2_ENDPOINT`, `BACKUP_R2_BUCKET`, `BACKUP_R2_ACCESS_KEY_ID`, `BACKUP_R2_SECRET_ACCESS_KEY`, `BACKUP_AT`. **Deploy**.
6. **Prove it:**

   ```bash
   docker compose -p <project> run --rm backup now
   docker compose -p <project> run --rm backup list
   docker compose -p <project> run --rm backup check latest   # asks for the private key, changes nothing
   ```

   Do the last one again every few months: it is what tells you that the saved key is the right one. On the preview, also do
   the whole [restore](#restoring-a-backup) once.

`backup now` is also for the minutes before a risky release. A backup made by hand is kept like the others.

### Restoring a backup

The database goes back to the moment of the backup: **everything written since is gone**. While it lasts, nothing warns of a late
job, and Better Stack says that the sign of life is missing: expected, and a reason to be quick.

1. **On a new server only:** set the stack up again, its File Mounts from the password manager with the same
   `DATA_ENCRYPTION_KEY`, and **Deploy**. No `migrate up`, no `admin create-main`: both come back with the data.
2. **File Mount `api/.env`:** `JOBS_ENABLED=false`. A backup holds the mails that were waiting, the bookings and the orders as they were:
   with the jobs on, the API would act on them before you looked.
3. **Stop what writes:** `docker compose -p <project> stop api backup`.
4. **Choose the backup, by its name.** Then, on a server that still has data, keep that data first, even damaged:

   ```bash
   docker compose -p <project> run --rm backup list    # the times are UTC: take the last one from BEFORE the problem
   docker compose -p <project> run --rm backup now     # only to keep the current data; not the one to restore
   ```
5. **Restore.** It asks for the private key, and opens the whole backup before it changes anything:

   ```bash
   docker compose -p <project> run --rm backup restore daily/<name>             # refused if people's data is there
   docker compose -p <project> run --rm backup restore --replace daily/<name>   # deletes that data first
   ```

   If it says that it stopped half-way, run it again with `--replace`.
6. **Before the API starts:**
   - **Its version:** `docker compose -p <project> run --rm api migrate status`. Something pending means that the backup is older than the last
     release: `migrate up`.
   - **The encryption key:** `docker compose -p <project> run --rm api payouts encrypt-ribs --dry-run` must not say that a RIB *cannot be
     read*. If it does, the key of that day is missing ([Changing the encryption key](#changing-the-encryption-key)).
   - **The mails that were waiting.** Most have left since, and would leave a second time:

     ```bash
     docker compose -p <project> exec mongo mongosh marocsphere --quiet --eval \
       'db.mail_outbox.find({ status: "PENDING" }, { template: 1, createdAt: 1, nextAttemptAt: 1 }).toArray()'
     ```

     When the backup is older than a few minutes, delete them: `db.mail_outbox.deleteMany({ status: "PENDING" })`.
7. **Deploy** (it starts `api` and `backup`; a new backup is made at once if tonight's is missing) and look, signed in as staff, at what
   changed outside since the backup:
   - **Payouts:** one that you paid since is *pending* again. Compare with the bank's statement **before** paying any, and mark it paid.
   - **Stripe:** its payments and refunds since the backup are not in the database. Compare them with the bookings and orders; Stripe can
     send again the events of the last days (Developers → Webhooks).
   - **Reminders:** those sent since the backup are forgotten. One whose moment has not passed leaves a second time: harmless.
   - **Accounts:** one created since must sign up again; one closed since is open again: close it again. A password changed since is the old one again.
   - **After a break-in:** new `JWT_SECRET` (it ends every session), then every other secret of the File Mounts.
8. **`JOBS_ENABLED=true`, Deploy.** The jobs catch up. Payouts of a 1st or 15th that passed meanwhile are prepared from the admin space.

It was rehearsed: `deploy/rehearsal/rehearse.sh drill` makes a backup, follows these steps on a second, new stack and compares both
([rehearsal/README.md](rehearsal/README.md)).

## Rolling back

`production` is a moving tag. Every release prints an immutable tag in its Actions summary
(`API_TAG=sha-1a2b3c4`). Put the previous one in the Environment tab and press **Deploy**.
Migrations are forward-only, so a rollback never undoes one. Each migration must keep working
with the previous image. One exception: **never roll back to an image from before P1.11** once `0017-encrypt-ribs`
has run. It does not know the encrypted RIBs, and erases the one of every payout or bank account it saves. An image from before
P4.3 works after `0025-craft-codes`, but shows the crafts as codes, and going forward again takes one more step: see its release
above.

## Verifying

```bash
curl -s https://api.marocsphere.com/api/health/live     # {"success":true,...}
curl -s https://api.marocsphere.com/api/health/ready    # "mongo":"UP"
curl -s -o /dev/null -w '%{http_code} -> %{redirect_url}\n' http://api.marocsphere.com/api/health/live   # 301 → https
curl -s -o /dev/null -D - https://api.marocsphere.com/api/health/live | grep -i -e strict-transport -e content-security
```

## Gotchas inherited from wi-mall

- **Press Deploy, not Restart**, after changing the Environment. A restart reuses the old
  container and its old values.
- **`-p <project>` is not optional** in shell commands. Without it, compose invents a project
  name and operates on a second, empty stack.
- **`manifest unknown` on pull**: the `production` branch was never pushed, or the `sha-` tag is
  mistyped. The images are public: no registry login is involved (checked 2026-12-24).
- **⚠ Step 5**: check which ACME challenge the new host's Traefik uses before relying on
  the HTTP → HTTPS redirect (see the compose file's labels). `api` stays **DNS only** (grey cloud)
  at Cloudflare (plan, 5.4).
