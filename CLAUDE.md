# marocsphere-api — working notes

Spring Boot 4.2 · Java 21 · MongoDB (replica set `rs0`) · stateless JWT. It is being rebuilt
from the legacy `MarocSphereIntellegent` repo (Spring + Postgres + Flyway) following
`RESTRUCTURE-PLAN.md`. Every legacy endpoint and its new path is listed in `ENDPOINT-INVENTORY.md`.
Both files currently live in the legacy repo under `docs/restructure/`.

## Layout

```
src/main/java/ma/marocsphere/
├── MarocSphereApplication.java   main(); `migrate …` arguments run the migration CLI instead of the API
├── api/        HTTP plumbing: SecurityConfig, RequestIdFilter, GlobalExceptionHandler,
│               SecurityErrorHandlers, ErrorEnvelopeController, HealthController
├── config/     typed, validated settings from env vars (AppProperties, JwtProperties, CorsProperties)
├── core/
│   ├── responses/  ApiResponse<T>, PageMeta: the success envelope
│   ├── errors/     ErrorCode (registry), AppException, ApiError: the error envelope
│   ├── auth/       Role, JwtService (issue), JwtConfig (verify), token blacklist
│   └── database/   Collections (names), Migration, MigrationRunner, MigrationCli, migrations/
└── modules/<domain>/   controllers/ services/ repositories/ models/ dto/  (added in Step 3)
```

## Rules

**Responses.** Every endpoint returns `ApiResponse<T>`, which gives
`{success:true, data, meta?, message?}`. Lists use `ApiResponse.page(items, PageMeta.from(page))`.
Never return a bare object or a hand-built map.

**Errors.** Services throw `new AppException(ErrorCode.X, "message", details?)`. Never build an
error response by hand, and never catch-and-swallow. The client receives
`{success:false, requestId, error:{code, message, statusCode, details?}}`. A new failure case
gets a new `ErrorCode` constant prefixed by its module (`CATALOG_PRODUCT_NOT_FOUND`). Once a
frontend uses a code, never rename it.

**Routes are grouped by audience** (see `SecurityConfig` and the inventory's conventions):
`/api/auth`, `/api/public`, `/api/account`, `/api/client`, `/api/artisan`, `/api/guide`,
`/api/support`, `/api/admin`. One controller per audience. The role check is written twice:
- the URL-prefix rule in `SecurityConfig`;
- `@PreAuthorize("hasRole('ARTISAN')")` on the controller class.

Anything outside these prefixes is refused.

**"My own data" comes from the token**, never from an id in the URL. Use
`@AuthenticationPrincipal Jwt jwt`, then `jwt.getSubject()` for the user id, in
`GET /api/artisan/products`. Never write `/api/artisans/{id}/products`.

**Validation.** Request bodies are `record` DTOs with `@Valid` plus `@NotBlank`, `@Email`,
`@Size`, etc. A failure becomes `VALIDATION_ERROR` with `details.fields`.

**MongoDB.**
- Collection names come from `core.database.Collections`.
- Ids are `String` (ObjectId); no numeric ids.
- Indexes are created by migrations, never by `@Indexed` auto-creation.

**Migrations.**
- Each one is a `@Component` implementing `Migration` in `core/database/migrations/`, named
  `M000N…`, with id `000N-what-it-does`.
- Forward-only and idempotent: running it twice changes nothing.
- It honours `ctx.dryRun()`.
- Never rename an id.
- Run with `java -jar app.jar migrate up`, never at start-up.

**Configuration.**
- A new variable gets a field in a `config/*Properties` record, with a validation message that
  names the variable.
- It gets a mapping in `application.yml` (`${VAR:}`).
- It gets a documented line in `.env.example`, which is the contract.
- Never commit `.env`. The repository is **public**.

## Commands

```bash
./mvnw verify                                        # build + all tests (Docker must be running)
docker compose -f docker-compose.dev.yml up --build  # local stack: mongo rs0 + api on :8080
docker compose -f docker-compose.dev.yml run --rm api migrate status|up [--dry-run]
```

## Tests

Tests start a real MongoDB with Testcontainers (`TestcontainersConfiguration`), using the
`test` profile (`src/test/resources/application-test.yml`).

`api/TestEndpoints` holds test-only endpoints that exercise the envelope, errors and security.
Each module adds its own tests:
- a controller test with MockMvc, covering each role and the 401/403 cases;
- a service test for the business rules.
