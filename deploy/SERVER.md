# The server: from a new VPS to the preview on marocsphere.com

Step 5 of the restructure plan, in order. This file is the owner's checklist: what needs an
account, a browser or a shell on the server. Each stack's own `deploy/README.md` says what goes
in its Dokploy service; this file says in which order and what surrounds them. Everything here
was rehearsed on a laptop first ([`rehearsal/`](rehearsal/README.md)); what a laptop cannot
play (Let's Encrypt, Cloudflare, the server itself) is marked **⚠ first time**.

The first deploy is a **preview** (D-73): the real addresses, the real setup, the stand-ins for
Stripe, DHL and the assistant, a "test site" banner everywhere, and data that is deleted before
the launch.

**On a sub-domain (D-202):** the preview is on `preview.marocsphere.com`, beside the current site. [`preview/README.md`](preview/README.md)
gives what changes in the steps below; steps 5 and 6 as written here are for the launch.

## 1 · Choose the server (5.1)

The owner's choice (Q-5, D-10). What the stacks are allowed to use, by their compose files:

| Container | Memory ceiling |
|---|---:|
| mongo | 2,048 MB |
| api | 768 MB |
| backup (asleep but a minute a day) | 384 MB |
| landing (server rendering) | 384 MB |
| partner-dash, admin-dash (nginx) | 64 MB each |
| errors (GlitchTip) and its database | 640 MB + 384 MB |
| **total** | **4,736 MB** |
| *n8n, if it runs on this host later* | *about 1,024 MB* |

Plus the system, Docker, Dokploy and its Traefik: about 1 GB. **8 GB** (wi-mall's class: 2 vCPU,
8 GB, 100 GB disk) leaves room for n8n and growth; **4 GB** is too small for these ceilings. A European
data centre is closest to both Morocco and the European visitors.

## 2 · Prepare it

As on wi-mall's host (its `DEPLOY-VPS.md`, section 6). Over SSH as root, once:

```bash
apt update && apt upgrade -y
# 4 GB swap: a cushion for spikes, not capacity.
fallocate -l 4G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab
sysctl -w vm.swappiness=10 && echo 'vm.swappiness=10' >> /etc/sysctl.d/99-marocsphere.conf
# Old images pile up with every deploy: prune weekly.
echo '0 4 * * 0 docker image prune -af --filter "until=168h"' | crontab -
```

Then:

1. **Tailscale** (`tailscale up`), and SSH over the tailnet only, like wi-mall's host. Its
   `100.x.y.z` address is also the `BIND_ADDR` that lets you reach Mongo from your laptop.
2. **Firewall** at the provider: 80 and 443 open to everyone; SSH and Dokploy's panel (port
   3000) not open to the internet (reach them over Tailscale).
3. **Dokploy**, with its installer (`curl -sSL https://dokploy.com/install.sh | sh`, see
   dokploy.com for the current one). It installs Docker, Traefik and the `dokploy-network`.
4. **⚠ first time:** in Dokploy's Traefik settings, check the certificate resolver is named
   `letsencrypt` and how it proves the domain (HTTP or DNS challenge): every compose file names
   that resolver. With the HTTP challenge, the DNS records of step 4 must be **DNS only** (grey
   cloud), which is the plan anyway.

## 3 · Cloudflare R2: the preview's image bucket

1. **R2 → Create bucket** `marocsphere-preview`.
2. Its **Settings → Custom Domains → Connect** `images.marocsphere.com` (Cloudflare adds the
   record itself, proxied: right for R2). Leave the `r2.dev` address disabled.
3. **R2 → Manage API tokens → Create**: *Object Read & Write*, this bucket only. Keep the
   access key, the secret and the account's S3 endpoint
   (`https://<account id>.r2.cloudflarestorage.com`) for the API's File Mount.
4. **The domain → Security → Security rules → Create rule → Custom rule**, action *Block*, for the photos kept as they were
   sent, which can hold the place where they were taken (D-102):
   `(http.host eq "images.marocsphere.com" and starts_with(http.request.uri.path, "/originals"))`
   (no slash after `originals`: written `%2F`, it would pass).
   Check it: `curl -sI https://images.marocsphere.com/originals/x` answers `403`, and `/x` answers `404`.
   The rule belongs to the domain: it stays when the production bucket replaces this one.

At the launch this bucket is deleted and the production one (`marocsphere-images`) takes the
custom domain (deploy/README.md, "From preview to production").

**The backups' bucket** is another one, `marocsphere-preview-backups`, with its own rules, token and pair of keys:
[README.md](README.md#backups), "Setting it up".

## 4 · Dokploy: the four stacks and the error service (5.2, 5.3)

The images are public: no registry login. The tag is `production`, published from each repo's
`production` branch (already there; a release is `git checkout production && git merge main &&
git push`, then the CI and Release runs both green).

1. Project **MarocSphere-Backend** → Compose service `marocsphere-api`, source **Raw**: paste
   `deploy/docker-compose.prod.yml`.
   - **Environment:** `GHCR_OWNER=kalynux`, `API_HOST=api.marocsphere.com`,
     `BIND_ADDR=<Tailscale IP>`, `APP_ENV=preview`, `HSTS_SECONDS=86400`.
   - **File Mount** `api/.env`: copy the whole `.env.example` and replace every value that contains
     `change-me`; the rest is already the preview's (deploy/README.md, "Configuration" and
     "A preview"). In short: a **new** `JWT_SECRET`, a **new**
     `DATA_ENCRYPTION_KEY` (with a copy in your password manager),
     `CORS_ALLOWED_ORIGINS=https://www.marocsphere.com,https://partner.marocsphere.com,https://admin.marocsphere.com`,
     `AUTH_COOKIE_DOMAIN=.marocsphere.com`, `AUTH_COOKIE_SECURE=true`,
     `PLATFORM_COMMISSION_PERCENT=5`, R2 from step 3 with
     `STORAGE_PUBLIC_BASE_URL=https://images.marocsphere.com`, `PAYMENT_PROVIDER=fake`,
     `SHIPPING_CARRIER=fake`, `AI_PROVIDER=fake`, `FX_PROVIDER=url` with
     `FX_RATES_URL=https://open.er-api.com/v6/latest/MAD`, the emails (`EMAIL_*`, `SMTP_*`, with your own
     address in `EMAIL_ALLOW_LIST`), `SITE_URL`, `PARTNER_URL` and `ADMIN_URL`. No `SEED_PASSWORD`.
   - **File Mount** `backup/.env`: [`backup/.env.example`](backup/.env.example), filled in at step 3. The image
     `marocsphere-backup` must have been made public on GitHub, or the whole stack stops on `denied`.
   - **Deploy** (without `--build`), then over SSH `migrate up` and `admin create-main` with
     **your** email (deploy/README.md, "First deploy", steps 3 and 4).
2. Project **MarocSphere-Frontend** → three Compose services, source **Raw**, each pasting its
   repo's `deploy/docker-compose.prod.yml`:
   - `marocsphere-landing`: `GHCR_OWNER=kalynux`, `SITE_INDEXING=off`;
   - `marocsphere-partner-dash`: `GHCR_OWNER=kalynux`;
   - `marocsphere-admin-dash`: `GHCR_OWNER=kalynux`.
   Each also takes `HSTS_SECONDS=86400`, once its compose file has it (launch plan P5.1).
   Deploy each. The landing server reads the API by its alias on `dokploy-network`, so the API
   stack goes first.

3. The error service, `marocsphere-errors`, in **MarocSphere-Backend**: [monitoring/README.md](monitoring/README.md), part 1.
   The API starts without it in a preview, so it can come last.

Before the DNS moves, every check can already run against the server's IP:

```bash
TARGET=<server IP> deploy/rehearsal/rehearse.sh check
```

Certificates are only issued once the names point at the server, so expect certificate
failures in that run and nothing else.

## 5 · The DNS switch (5.4)

The legacy app answers on these names today (Cloudflare Pages for the site, a Worker for the
API). Nobody uses it (D-8), so the switch needs no maintenance window.

1. **Workers & Pages → the legacy Worker → Settings → Domains & Routes:** remove
   `api.marocsphere.com`. **The legacy Pages project → Custom domains:** remove
   `marocsphere.com` and `www.marocsphere.com`. (Their records go with them.)
2. **DNS → Records**, all **A** records to the server's public IP, all **DNS only** (grey cloud):
   `@`, `www`, `api`, `partner`, `admin`.
3. **SSL/TLS → Overview:** Full (strict). It only matters for proxied names (`images`), and it
   prevents a redirect loop if a name is ever switched to proxied.
4. **⚠ first time:** wait for the certificates (Dokploy → Traefik logs), then:

```bash
TARGET=dns deploy/rehearsal/rehearse.sh check   # every line ok or wait (5.5)
```

A `wait` line is a header that an app does not send yet (launch plan P5.1). It is allowed on a preview only: with
`APP_ENV=production` in front of the command, as before the launch, it is a failure.

Check once that the API sees each visitor's address: the 31-calls command in
[README.md](README.md#configuration-two-places), "Limits against abuse". Do it last: your connection
cannot sign in for 10 minutes afterwards.

Now that the addresses answer, set up Better Stack and check that the alerts arrive:
[monitoring/README.md](monitoring/README.md), parts 2 and 3.

**The first backup, and one restore for real**, while the data is only the preview's: [README.md](README.md#backups), "Prove it", then
"Restoring a backup" from its first step to its last.

Then sign in to `https://admin.marocsphere.com` with your email, and walk through the preview:
an artisan and a guide created from admin, a product with a photo from the partner space, a
client signing up, buying and booking on the site (nothing is charged), the banner on every
page.

## 6 · Decommission the legacy system (5.6)

Only once 5.5 passes. **Not reversible, and no snapshot is kept (D-15).**

1. Cloudflare: delete the legacy Worker and its Container, and the Pages project.
2. Aiven: delete the database service.
3. R2: the legacy `marocsphere-images` bucket holds the legacy uploads (old data, D-15). Empty it
   before the launch; it becomes the production bucket then.

## Later: the launch

When Stripe and DHL (and its client in the API) exist, with the n8n workflows or without them (`AI_PROVIDER=none`):
deploy/README.md, "From preview to production".
