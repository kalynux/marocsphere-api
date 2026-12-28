# Monitoring: errors, jobs, uptime

Launch plan P1.13, decision D-85. What warns the owner, by mail and in Slack:

| What happened | Who notices | Who sends the alert |
|---|---|---|
| An unexpected error in the API or in one of the apps | the API reports it (`ERROR` log lines, and `POST /api/public/error-reports` for the apps) | **GlitchTip**, on our server |
| A job failed, or did not run in time; the nightly backup too | the API (`JobRuns`, `JobCheck`) | **GlitchTip** |
| The API or a site no longer answers | **Better Stack**, from outside | **Better Stack** |
| GlitchTip or the job check stopped, or GlitchTip refuses our errors | the API stops its signal | **Better Stack** |

What GlitchTip receives: the error and where it is in the code, the `requestId`, the environment, the app. Never a
request's content, a header, a cookie, an account or a visitor's internet address; emails, long numbers and tokens are
hidden in the texts (`PersonalData`).

## 1 · GlitchTip (once)

1. **Slack:** create an app in your workspace (api.slack.com/apps), turn on *Incoming Webhooks*, add one
   to the channel of the alerts. Its address (`https://hooks.slack.com/services/…`) is a secret.
2. **Dokploy:** project **MarocSphere-Backend** → new Compose service `marocsphere-errors`, source **Raw**: paste
   [`docker-compose.prod.yml`](docker-compose.prod.yml). Its **Environment** tab:

   | Variable | Value |
   |---|---|
   | `BIND_ADDR` | the server's Tailscale address, as for the API's stack |
   | `ERRORS_URL` | `http://<Tailscale address>:8000`: where you open it, and what the alerts link to |
   | `ERRORS_DB_PASSWORD` | new, `openssl rand -hex 24` |
   | `ERRORS_SECRET_KEY` | new, `openssl rand -hex 32` |
   | `ERRORS_EMAIL_URL` | `smtp+tls://<user>:<password>@smtp.gmail.com:587`: the API's Google account and its app password; write `@` in the user as `%40` |
   | `ERRORS_EMAIL_FROM` | the same sender as `EMAIL_FROM_ADDRESS` |
   | `ERRORS_HOST_PORT` | only if port `8000` is taken on that address: the one you open (and put in `ERRORS_URL`). The API always uses `8000` |

3. **Deploy.** The first start prepares the database (about a minute), then the container is *healthy*.
4. **At once**, open `ERRORS_URL` from a device on Tailscale and create your account: the first one is open to whoever
   reaches the page, and sign-up closes after it. Turn on two-factor sign-in in your profile.
5. Create the organization `MarocSphere`, a team, and **one** project `marocsphere` (platform *Java*) in that team.
6. In the project's settings, **Alerts** → new alert: `1` event in `1` minute, two recipients: *Email* and
   *Slack* with the address of step 1. Add the tags `app`, `job` and `requestId` to the Slack one.
7. Copy the project's **DSN**. In the API's File Mount, set `ERROR_TRACKING_DSN` to it, with the host replaced by the name
   the API knows: `http://<key>@marocsphere-errors:8000/<project number>`. Press **Deploy** on the API, not Restart: a restart keeps the
   old settings.

## 2 · Better Stack (once)

1. **Monitors** (*alert when*: the address does not answer as expected), checked every 3 minutes on the free plan:

   | Address | Expected |
   |---|---|
   | `https://api.marocsphere.com/api/health/ready` | a 2xx code |
   | `https://www.marocsphere.com/` | a 2xx code |
   | `https://partner.marocsphere.com/healthz` | a 2xx code |
   | `https://admin.marocsphere.com/healthz` | a 2xx code |
   | `https://api.marocsphere.com/api/webhooks/stripe` (once Stripe is on): `POST`, header `Content-Type: application/json`, body `{}` | the code `400`: the route works and refuses a call that Stripe did not sign |

2. **Heartbeats** → new: expect one every **5 minutes**, with a grace period of **10 minutes** (the API sends one every
   2 minutes). Copy its address into `MONITORING_HEARTBEAT_URL` in the API's File Mount and press **Deploy** on the API.
3. **Integrations:** Slack, and your mail address in the on-call settings.

Check the terms of the free plan before the launch: it is presented as made for personal projects.

## 3 · Check that the alerts arrive (after each installation)

| Do | Expect |
|---|---|
| `curl -X POST https://api.marocsphere.com/api/public/error-reports -H 'Content-Type: application/json' -d '{"app":"ADMIN","name":"Test","message":"alert test 1","requestId":"alert-test"}'` | within about 2 minutes, a mail and a Slack message with `alert-test`. Nothing: read the API's log, which says every 2 minutes when GlitchTip is away or refuses the key |
| Stop the `errors` container for 20 minutes | Better Stack says the heartbeat is missing |
| Stop the `api` container for 10 minutes (preview only) | Better Stack says the API is down |

## When an alert arrives

- **GlitchTip warns once per problem.** Once it is fixed, press **Resolve**: if it comes back, it warns again. A
  problem left unresolved stays silent, however often it happens. Jobs are the exception: a failed or late job is a new
  problem each day.
- **One problem** is the same error at the same place, whatever the page, the booking or the order. The apps can open 20 new problems
  a day at most, since anyone can send a report; the next ones are one problem, "more new errors than a day may bring" in the
  event's fingerprint. If that happens, look at the reports of the day: a big failure, or somebody playing.
- **Find the request in the log:** the `requestId` is on every line it wrote. With `LOG_FORMAT=logstash`, one line is one
  JSON object: `docker logs <api container> 2>&1 | grep '<requestId>'`.
- **An error of an app** shows a place in a minified file. The `release` says which version to look in.
- **`a job could not do … of its items`:** the others were done, and the next run tries again. The text says why (Stripe
  or the carrier is away, or one record is wrong). For `payouts-prepare` the next run is two weeks away: prepare the missing ones
  from the admin space.
- **`a job is late`:** no run went to its end for too long. The API may have just been down: the frequent jobs catch up by
  themselves. **The payouts of the 1st and the 15th do not**: prepare them from the admin space (Payouts → prepare
  all), which also ends the alert.
- **`a job outside the API failed`** is the backup. Its log says why (`docker logs <backup container>`): a missing setting, the bucket, the database. It
  tries again every 30 minutes by itself. Repaired: `backup now` ([../README.md](../README.md#backups)). **`a job is late`** with
  the job `database-backup`: its container is stopped, or the database is empty.

## Updating

The version is pinned in the compose file. Read GlitchTip's changelog, change the number, deploy; it updates its
database by itself, so there is no way back to the older version without a copy of the volume. Nothing in it is worth a
backup: errors are kept 90 days, and only the account and the alert would have to be made again.
Update soon when a security fix is announced.

## Limits

| | |
|---|---|
| Memory | 640 MB for GlitchTip, 384 MB for its database. Measured on a laptop with a few events: about 210 and 90 MB |
| Reports of the apps | `RATE_LIMIT_ERROR_REPORTS` per internet address, `RATE_LIMIT_ERROR_REPORTS_TOTAL` for all |
| GlitchTip away | the API and the apps work as usual; the errors of that time are only in the API's log |
| A name in an error text | is not recognised: no message of ours may hold one |
