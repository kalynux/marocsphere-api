# Rehearsing the server on your own machine

**To test the site by hand, follow [TESTING.md](TESTING.md)**: start, browser, accounts, the
checklist for each app, reporting a problem. This page is the technical background.

Until the VPS exists (plan, Step 5.1), this folder runs **the server's setup on your
computer**: the four Dokploy stacks from their own `deploy/docker-compose.prod.yml`, the images
GitHub published (nothing is built from source), Traefik in front on ports 80 and 443, and a
stand-in for the R2 image bucket. Every check of a first deploy can be run against it, with the
real names (`www.marocsphere.com`, `api.…`, `partner.…`, `admin.…`, `images.…`) pointing at
`127.0.0.1` for the tools that ask, and nowhere else.

What it does not play: Let's Encrypt (Traefik's own self-signed certificate is used: expect a
warning), Cloudflare, the server's memory and disk, and the real Stripe, DHL and n8n (the API
runs its stand-ins, as a preview does, D-73).

## Needs

- Docker Desktop running, and nothing else on ports 80 and 443 (another local web server, the
  legacy app).
- The four repositories side by side, as in the workspace: `backend/marocsphere-api` and
  `frontend/{landing,partner-dash,admin-dash}` (or `FRONTEND_DIR=<path>`).
- Git Bash (on Windows) for the script.

## Run it

From the `marocsphere-api` folder, in Git Bash:

```bash
read -rs MAIN_ADMIN_PASSWORD && export MAIN_ADMIN_PASSWORD   # at least 12 characters
deploy/rehearsal/rehearse.sh up       # about 2 minutes the first time (image downloads)
unset MAIN_ADMIN_PASSWORD
deploy/rehearsal/rehearse.sh check    # every line should say ok
```

A line that says `wait` is a header that one of the three apps does not send yet (launch plan P5.1). It counts as a failure only with
`APP_ENV=production`, where the Content-Security-Policy must also be enforced.

`up` lays each stack out the way Dokploy does (`.work/<app>/code/docker-compose.yml`, its
Environment tab as `.work/<app>/code/.env`, the API's File Mount as
`.work/api/files/api/.env`), starts Mongo, runs `migrate up`, starts everything else and creates
the main admin `owner@rehearsal.test` (or `MAIN_ADMIN_EMAIL`). Running `up` again is harmless.

Settings: `TAG=production` runs the `production` images instead of `test` (those of `main`);
`APP_ENV=production` shows that the API refuses to start with the stand-ins, which is right.

## The restore drill

```bash
deploy/rehearsal/rehearse.sh drill    # after `up`, or after `up api`, which leaves out the three apps
```

It makes a backup of the running stack into the R2 stand-in, then follows "Restoring a backup" (../README.md) for a new server: a
second API stack is deployed empty, stopped, and given the backup. It compares: MongoDB's
checksum of every collection, then the answers of the two APIs (with `MAIN_ADMIN_PASSWORD` set, the staff ones too). The second
stack is deleted at the end; the first keeps its data. The more you entered by hand before, the more it proves; an empty stack is refused.

`up` makes a pair of keys for the rehearsal (`.work/api/backup-keys.txt`). On a server the private key is never kept there.

`PULL=never` runs images built on this machine under the published names, to try a change before it is released:

```bash
docker build -t ghcr.io/kalynux/marocsphere-api:local . && docker build -t ghcr.io/kalynux/marocsphere-backup:local deploy/backup
TAG=local PULL=never deploy/rehearsal/rehearse.sh up api
```

## Browse it

Open a separate Chrome, with its own empty profile, that sends the MarocSphere names to your
machine. Your usual Chrome, its profile and your system are not touched. In PowerShell:

```powershell
& "C:\Program Files\Google\Chrome\Application\chrome.exe" `
  --user-data-dir="$env:TEMP\ms-rehearsal-chrome" `
  --host-resolver-rules="MAP marocsphere.com 127.0.0.1, MAP *.marocsphere.com 127.0.0.1" `
  --ignore-certificate-errors `
  https://www.marocsphere.com
```

Chrome shows a bar about the ignored certificate errors: expected here, never on the server.
Then:

- `https://admin.marocsphere.com`: sign in as the main admin; create an artisan, a guide.
- `https://partner.marocsphere.com`: sign in as them; add a product with a photo (it lands in
  the R2 stand-in and comes back from `images.marocsphere.com`), publish it, set hours.
- `https://www.marocsphere.com`: sign up as a client; buy, book; the yellow banner says nothing
  is charged or shipped.

Close that Chrome when done; delete `%TEMP%\ms-rehearsal-chrome` if you like.

## Stop it

```bash
deploy/rehearsal/rehearse.sh down   # stop, keep the data for next time
deploy/rehearsal/rehearse.sh wipe   # stop and delete the data and the generated files
```

The development stack (`docker-compose.dev.yml`) can run at the same time: the rehearsal's
Mongo listens on 27018.
