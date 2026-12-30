# Endpoints no person calls

The other folders describe what the three apps call (`docs/client`, `docs/partner`, `docs/admin`).
These endpoints serve another machine, or a developer's own computer. No app uses them.

| Endpoint | Who calls it | Document |
|---|---|---|
| `POST /api/webhooks/stripe` | Stripe | [stripe/README.md](stripe/README.md) |
| `POST /api/webhooks/whatsapp` | WAHA, once WhatsApp is turned on | [whatsapp/README.md](whatsapp/README.md) |
| `GET /api/health/live` | Docker | [below](#health-checks) |
| `GET /api/health/ready` | Better Stack, every 3 minutes ([monitoring](../../deploy/monitoring/README.md)) | [below](#health-checks) |
| `GET /api/public/files/{*key}` | a browser, in development only | [below](#development-files) |

The three n8n calls go the other way (the API calls n8n): [../n8n/N8N-CONTRACT.md](../n8n/N8N-CONTRACT.md).

## Health checks

Both are open to anyone and take no parameter.

| Endpoint | Question | Success | Failure |
|---|---|---|---|
| `GET /api/health/live` | Is the process alive? It touches nothing else | `200`, `{"success":true,"data":{"status":"UP"}}` | no answer |
| `GET /api/health/ready` | Can it serve? It asks MongoDB | `200`, below | `503 SYSTEM_NOT_READY` with `details.mongo` = `DOWN` |

```json
{ "success": true, "data": { "status": "UP", "checks": { "mongo": "UP", "ai": "FAKE" } } }
```

`checks.ai` is for information: `UP`, `DOWN`, `FAKE` (the stand-in is used), `NOT_CHECKED` (no `AI_HEALTH_URL`) or `OFF` (`AI_PROVIDER=none`). It never makes the check fail.

## Development files

`GET /api/public/files/{*key}` serves the uploaded images when `STORAGE_PROVIDER=local`, which is only
for development. It answers the file with its type and a one-year cache, or `404 NOT_FOUND` when there
is no such file. With R2 the images come from `images.marocsphere.com` and this address always answers
`404`. The apps never build it: they use the `url` the API gives.
