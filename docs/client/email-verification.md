# Confirming the email address

> For: every app: the landing site (clients), partner-dash (artisans, guides) and admin-dash (staff, only to know the rule). Added 2026-12-27 (P1.4), last changed 2026-12-27 (P1.4).
> Sign-in, the response format, errors and paging: [basics.md](basics.md).

## What it does

A new account receives a mail with a link that confirms its address. Until the person uses it they can look
around and prepare everything, but **not** pay, book, write to an artisan or a guide, or publish. The link
works for **48 hours**. Every link sent works until its own 48 hours end, and opening one twice does no harm.

**Screens that need it:** the page the mail opens, `/verify-email`, and a banner on every page of a signed-in person whose address is not confirmed (landing site and partner-dash).

## Who must confirm

| Account | Confirmed |
|---|---|
| `CLIENT`, `ARTISAN`, `GUIDE`, by sign-up or created by staff | with the link of the mail |
| the same, after a [password reset](password-reset.md) | at once: the reset link came to that address |
| every staff role | when the account is created: nothing to do |
| `DMC` | no mail and nothing to do: these accounts cannot sign in |

The support team can also confirm an address by hand, for someone who never receives the mail.

A person who mistyped their address, or whose address receives no mail, gives another one: [change-of-email.md](change-of-email.md).
The new address is confirmed by its own link.

## What waits for the confirmation

These calls answer `403 EMAIL_NOT_VERIFIED` while `emailVerifiedAt` is `null`:

| Who | Call | On screen |
|---|---|---|
| Client | `POST /api/client/checkout` | Paying the cart |
| Client | `POST /api/client/reservations` | Booking |
| Client | `POST /api/client/conversations` | "Write to this artisan / guide", also when the conversation exists |
| Client | `POST /api/client/conversations/{id}/messages` | Sending a message to an artisan or a guide |
| Client | `POST /api/client/community/posts` and `POST /api/client/community/posts/{id}/publish` | Writing a post and publishing it |
| Client | `POST /api/client/community/trips`, and under `/{id}`: `requests`, `invitation/accept`, `messages` | Opening a travel group, joining one, writing in it |
| Client | `POST /api/client/departures/{id}/seat` | Joining a departure (D-213) |
| Guide | `POST /api/guide/departures` | Opening a departure (D-213) |
| Artisan | `POST /api/artisan/products/{id}/publish` | Publishing a product |
| Guide | `POST /api/guide/experiences/{id}/publish` | Publishing an experience |
| Guide | `PUT /api/guide/private-tour` when it switches the tour on (`enabled` from `false` to `true`) | Offering the private tour |

Everything else works: browsing, favorites, the cart and the price of the delivery, the profile and addresses, drafts and
their photos, opening hours, reading conversations, a partner's answers to clients, and the support chat.

## The flow

1. The person signs up → they are signed in, `emailVerifiedAt` is `null`, and the mail leaves → the app shows the banner: "Confirm your address: we sent a link to amina.tazi@example.com", with "Send again".
2. The mail arrives, usually within a minute, in the language of the account. Its button opens `/verify-email#token=…` in the app of the account's role: the landing site for a client, partner-dash for an artisan or a guide.
3. The page reads the token **after the `#`** (`location.hash`, not the query) and shows a **button**, "Confirm my address". Do not call the API without the click: some mail programs open links by themselves.
4. The click → [`POST /api/auth/email-verification/confirm`](#post-apiauthemail-verificationconfirm) →
   - `200`: "Your address is confirmed", then a button to continue. The person may not be signed in on this device: they then go to the sign-in.
   - `400 AUTH_EMAIL_LINK_INVALID`: "This link is no longer valid". Signed in: a button "Send again". Signed out: go to the sign-in, the banner has the button.
5. The banner disappears when the app reads the account again ([`GET /api/account/me`](sign-in-and-account.md#get-apiaccountme)) and `emailVerifiedAt` has a time. Read it again when the window gets the focus back: the link is often opened in another tab or on a phone.
6. "Send again" → [`POST /api/account/email-verification`](#post-apiaccountemail-verification) → "A new link is on its way. Look in your spam folder too."
7. A call of the table above answers `403 EMAIL_NOT_VERIFIED` → show the same message with "Send again", and keep what the person typed or chose.

## Endpoints

| Endpoint | What it does |
|---|---|
| [`POST /api/auth/email-verification/confirm`](#post-apiauthemail-verificationconfirm) | Confirms the address with the link's token. |
| [`POST /api/account/email-verification`](#post-apiaccountemail-verification) | Sends the signed-in person a new link. |

Whether the address is confirmed is `emailVerifiedAt`, in every answer that holds the signed-in account:
sign-up, sign-in, `GET` and `PUT /api/account/me` ([sign-in-and-account.md](sign-in-and-account.md)).

### `POST /api/auth/email-verification/confirm`

Confirms the address with the link's token.

| | |
|---|---|
| Who may call it | Anyone who has the link, signed in or not |
| Authentication | None: the token is the proof |
| Rate limit | 30 tries in 10 minutes per internet address, together with the link of a [change of address](change-of-email.md) ([basics.md](basics.md#limits)) |
| Side effects | The address is confirmed: what waited for it works at once. No session is opened and no cookie is set |

**Body** (`application/json`)

| Field | Type | Required | Limits / allowed values | Default | Meaning |
|---|---|---|---|---|---|
| `token` | string | yes | not blank, ≤ 200 characters | — | What follows `#token=` in the link, unchanged |

**Example request**

```http
POST /api/auth/email-verification/confirm HTTP/1.1
Host: api.marocsphere.com
Content-Type: application/json

{ "token": "the-token-of-the-link" }
```

**Success: `200 OK`**, also when the address was confirmed already

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data` | null | yes | Always `null` |
| `message` | string | no | A note for developers, not for the screen |

```json
{ "success": true, "data": null, "message": "Email confirmed" }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 400 | `AUTH_EMAIL_LINK_INVALID` | The link is older than 48 hours or never existed; or the account was closed, or has another address now. One code for all of them | "This link is no longer valid", with a way to get a new one (step 4 of the flow) |
| 400 | `VALIDATION_ERROR` | `details.fields.token`: missing or too long | The same screen as `AUTH_EMAIL_LINK_INVALID` |
| 400 | `REQUEST_MALFORMED` | The body is not valid JSON, or a value has the wrong type | A generic error: it is a bug in the app |
| 429 | `RATE_LIMITED` | Too many tries from this internet address: the link still works | "Try again in 4 minutes", from `details.retryAfterSeconds` |

Example, `400 AUTH_EMAIL_LINK_INVALID`:

```json
{
  "success": false,
  "requestId": "0f0c7a52-6f0e-4f0c-9b55-0a6b1f3a7d21",
  "error": {
    "code": "AUTH_EMAIL_LINK_INVALID",
    "message": "This link is no longer valid: ask for a new one",
    "statusCode": 400
  }
}
```

**Paging and sorting:** not a list.

### `POST /api/account/email-verification`

Sends the signed-in person a new link. The links sent before keep working until their own end.

| | |
|---|---|
| Who may call it | Any signed-in person |
| Authentication | The session cookie: send the request with credentials ([basics.md](basics.md)) |
| Rate limit | 3 an hour per account ([basics.md](basics.md#limits)); the mail of the sign-up does not count |
| Side effects | A mail with a link valid 48 hours, unless the address is confirmed already |

**Body:** none.

**Example request**

```http
POST /api/account/email-verification HTTP/1.1
Host: api.marocsphere.com
```

**Success: `200 OK`**

| Field | Type | Can be null | Meaning |
|---|---|---|---|
| `data.emailVerifiedAt` | string (UTC time) | yes | `null`: a new link is on its way. A time: the address is confirmed since then, no mail was sent: remove the banner |

```json
{ "success": true, "data": { "emailVerifiedAt": null } }
```

**Errors**

| Status | `error.code` | When | What the screen does |
|---|---|---|---|
| 401 | `AUTH_MISSING_TOKEN`, `AUTH_TOKEN_INVALID`, `AUTH_TOKEN_EXPIRED`, `AUTH_TOKEN_REVOKED` | Not signed in, or the session ended | Go to the sign-in |
| 409 | `EMAIL_UNDELIVERABLE` | The mail server said that this address does not exist: no mail can be sent to it | "This address does not receive mail". It is mistyped: a link to the [change of address](change-of-email.md). It is right: a link to the support chat, which stays open |
| 429 | `RATE_LIMITED` | More than 3 in an hour: no mail was sent | "Try again in 42 minutes", from `details.retryAfterSeconds`, and "look in your spam folder" |

**Paging and sorting:** not a list.

## The refusal: `403 EMAIL_NOT_VERIFIED`

```json
{
  "success": false,
  "requestId": "5b1f7c0e-3f51-4a53-8f0b-6d1f6b0c9e11",
  "error": {
    "code": "EMAIL_NOT_VERIFIED",
    "message": "Confirm your email address first: open the link we sent you",
    "statusCode": 403
  }
}
```

Nothing was saved, charged or sent. It comes before the checks of the fields, so a form with a wrong field
answers it too; only for the private tour are the fields checked first.

## What the frontend must build

- **Landing site and partner-dash:**
  - the page `/verify-email`, open to signed-out **and** signed-in people. The address is written in the mails: do
    not rename it. **It must be online before this version of the API**: without it a new person cannot confirm;
  - the banner while `emailVerifiedAt` is `null`, with "Send again";
  - the refusal on each screen of the table "What waits for the confirmation".
- **Admin-dash:** nothing here. Seeing and confirming someone's address is on the account pages.
- **States:** ready to confirm, confirming, confirmed, link no longer valid, too many tries; for the banner: sending, sent, too many, address that receives no mail.
- **Translation keys** (landing and partner-dash: fr, en, ar): one text per error code of this feature
  (`EMAIL_NOT_VERIFIED`, `AUTH_EMAIL_LINK_INVALID`, `EMAIL_UNDELIVERABLE`, `RATE_LIMITED`), and the texts of the
  screens. Suggested names: `EMAIL_VERIFICATION.ERROR.<CODE>` and `EMAIL_VERIFICATION.<KEY>`.
- **Rules to respect:**
  - call the confirmation on a click only, never when the page opens;
  - remove the token from the address bar once it is read (`history.replaceState`), and never store or log it;
  - this browser may be signed in to **another** account: the link confirms the account it was sent to. After the `200`, read `GET /api/account/me` again instead of assuming that this account is confirmed;
  - do not hide the blocked buttons: show why they wait, and how to continue.

## What changed for existing screens

- The signed-in account has one more field, `emailVerifiedAt`.
- The seven calls of the table can answer a new error, `403 EMAIL_NOT_VERIFIED`. Read `error.code`, not the status alone: a `403` can also mean that the person is in the wrong app.
