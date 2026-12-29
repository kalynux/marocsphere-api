# marocsphere-api

The MarocSphere backend: a Spring Boot 4 (Java 21) API on MongoDB, laid out like wi-mall's
`jovi-mall` (a modular monolith, with routes grouped by audience).

## Run it locally

You need Docker Desktop and Java 21. Maven is not needed: use the bundled `./mvnw`.

```bash
cp .env.dev.example .env      # then replace the three `change-me` (JWT_SECRET, DATA_ENCRYPTION_KEY, SEED_PASSWORD)

# A. Everything in Docker
docker compose -f docker-compose.dev.yml up --build
docker compose -f docker-compose.dev.yml run --rm api migrate up

# B. Mongo in Docker, the API on your machine (faster edit → run loop)
docker compose -f docker-compose.dev.yml up -d mongo mongo-init
./mvnw spring-boot:run
java -jar target/app.jar migrate up       # after ./mvnw package
```

Check it: `curl http://localhost:8080/api/health/ready` should return
`{"success":true,"data":{"status":"UP","checks":{"mongo":"UP","ai":"FAKE"}}}` (`ai` is for
information only: `FAKE`, `OFF`, or with n8n `UP` / `DOWN` / `NOT_CHECKED`).

The mails the API sends are caught by Mailpit, nothing leaves your machine: read them on
`http://localhost:8025`. `docker compose -f docker-compose.dev.yml run --rm api mail test --to a@example.com`
sends the test mail in French, English and Arabic.

## Tests

```bash
./mvnw verify
```

The tests start a real MongoDB in Docker (Testcontainers), so Docker must be running.

## Migrations

Database changes (indexes, data fixes) are Java classes in `core/database/migrations/`,
recorded in the `schema_migrations` collection. They replace the legacy Flyway SQL files.

```bash
java -jar app.jar migrate status            # what has run, what is pending
java -jar app.jar migrate up --dry-run      # what would change
java -jar app.jar migrate up                # apply
```

They never run automatically at start-up: running them is a deliberate step of a deploy.

## Development data (seed)

```bash
java -jar app.jar migrate up
java -jar app.jar seed --dry-run            # what would be inserted
java -jar app.jar seed                      # insert it (in Docker: ... run --rm api seed)
```

It creates one account per role (`admin@marocsphere.test`, `client1@…`, `artisan1@…`, `guide1@…`,
see `core/seed/sets/AccountsSeed.java`), cooperatives and landmarks. Every account logs in with
`SEED_PASSWORD` from your `.env`. Running it twice changes nothing, and it never overwrites what
you edited. **It refuses to run when `APP_ENV` is `production`**: that database starts empty except the main
admin (D-33). In a `preview` it needs `--preview`, and creates no staff account (D-201).

To try the login from the command line (the session travels in the `ms_session` cookie):

```bash
curl -c jar.txt -H 'Content-Type: application/json' \
  -d '{"email":"client1@marocsphere.test","password":"<SEED_PASSWORD>"}' http://localhost:8080/api/auth/login
curl -b jar.txt http://localhost:8080/api/account/me
```

## Main admin (production)

Production starts with one account, created once by a command (D-33). The password comes from
the environment, never the command line:

```bash
MAIN_ADMIN_PASSWORD=… java -jar app.jar admin create-main --email owner@example.com
```

It does nothing if an admin already exists. The production steps are in [`deploy/`](deploy/README.md).

## Configuration

Every environment variable is listed and explained in [`.env.example`](.env.example), which is
ready to deploy: copy it, replace the `change-me` values. On a laptop, use
[`.env.dev.example`](.env.dev.example). If a required variable is missing, the app refuses to
start and names it.

## Releases

| Push to | Image |
|---|---|
| `main` | `ghcr.io/kalynux/marocsphere-api:test` + `:sha-xxxxxxx` |
| `production` | `ghcr.io/kalynux/marocsphere-api:production` + `:latest` + `:sha-xxxxxxx` |

CI (`ci.yml`) runs the tests and builds the image on every push; `release.yml` publishes it.
The server (Dokploy) pulls images and never builds. The production stack and how to deploy,
release and roll back are in [`deploy/`](deploy/README.md).

## Docs

- **For the frontends**, one folder per developer: [`docs/client/`](docs/client/README.md) (landing),
  [`docs/partner/`](docs/partner/README.md) (partner-dash), [`docs/admin/`](docs/admin/README.md)
  (admin-dash) — the response envelope, error codes, the login cookie, and one page per feature.
- [`docs/no-role/`](docs/no-role/README.md): the endpoints no app calls (Stripe webhook, health checks).
- [`docs/n8n/`](docs/n8n/N8N-CONTRACT.md): the contract of the n8n workflows (assistant, pricing).
- [`docs/restructure/RESTRUCTURE-PLAN.md`](docs/restructure/RESTRUCTURE-PLAN.md): the rebuild plan (decisions, tasks, progress).
- [`docs/restructure/ENDPOINT-INVENTORY.md`](docs/restructure/ENDPOINT-INVENTORY.md): every legacy endpoint and its new path.

See [`CLAUDE.md`](CLAUDE.md) for the code conventions.
