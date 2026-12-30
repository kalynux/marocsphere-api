# The assistant on WhatsApp

> Added 2026-12-30 (D-217). **Off**: it waits for a number kept for MarocSphere and for the owner's yes.

Someone writes to MarocSphere's number; the assistant answers there with the same knowledge as on the site. It works through
[WAHA](https://waha.devlike.pro), a server that holds the WhatsApp connection of the number.

## What it does, and never does

- **It only answers.** No code can write to someone first: no campaign, no reminder.
- Its first answer says that it is an automatic assistant (AI), and how to leave it.
- `HUMAIN` / `HUMAN` / `إنسان` calls the team: it is silent for 12 hours. The team answers from the phone that holds the number; as soon as
  someone writes from there, it is silent for 12 hours too.
- `STOP` / `توقف` ends the answers and erases the conversation at once; `START` / `ابدأ` brings it back.
- Groups, statuses, channels and messages older than 10 minutes are left alone. A photo or a voice message gets one request to write.
- A partner's code in a message (`HOTE-MARRAKECH-001`) stays in the links of the departures it gives.
- Limits: `RATE_LIMIT_ASSISTANT_DAY` for one person, `RATE_LIMIT_ASSISTANT_TOTAL` shared with the site.

**What is kept** (`whatsapp_chats`): a fingerprint of the number, never the number, and the last exchanges, erased 24 hours after the last
message. For someone who said stop, only that fact, for a year.

## `POST /api/webhooks/whatsapp`

What WAHA calls. It exists only with `WHATSAPP_ENABLED=true`. `X-Webhook-Hmac` is the HMAC-SHA512 of the body, in hexadecimal, keyed with
`WHATSAPP_WEBHOOK_SECRET`; without the right one the answer is `403 AUTH_FORBIDDEN`. Read: `event` (`message`, `message.any`), `session`, and
in `payload` `id`, `timestamp`, `from`, `to`, `fromMe`, `source`, `body`. The answer is `200` at once; the reply is sent after, with
`POST {WHATSAPP_URL}/api/sendText`.

## Turning it on

1. A WAHA server **for MarocSphere alone**, on the API's private network, without a public address. Never the one of another business.
2. In WAHA: a session named `WHATSAPP_SESSION`, its webhook to this route with the event `message.any` only, its HMAC key
   `WHATSAPP_WEBHOOK_SECRET` (32 characters or more), its API key `WHATSAPP_API_KEY`.
3. The five `WHATSAPP_*` variables of the API, then a restart.
4. The owner scans the QR code with the phone of the number. Try with a second phone before telling the number to anyone.

`WHATSAPP_ENABLED=false` and a restart turn it off at once.

**Know before choosing the number**: WAHA is not made by WhatsApp, which may block a number used that way. Use a number kept for this, never a
personal one. WhatsApp's own Business API carries no such risk, but asks for a verified business.
