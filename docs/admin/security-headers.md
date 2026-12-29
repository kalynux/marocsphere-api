# Security headers

> For: every app: the landing site, partner-dash and admin-dash. Added 2026-12-29 (P5.1). There is no endpoint
> here: it is what each app's own server must send with its pages.

## What it does

Each page tells the browser the only places it may load from. If a hostile script ever gets into a page, the browser
refuses to let it load more code or send what it reads to another address. Browsers are also told to use https
only, and never to show our pages inside another site.

| Header | What it tells the browser |
|---|---|
| `Content-Security-Policy` (CSP) | Where the page may load scripts, styles, images and data from. Everything else is blocked |
| `Content-Security-Policy-Report-Only` | The same list, but nothing is blocked: the browser only says what it would block |
| `Permissions-Policy` | Which features of the device the page may ask for: camera, position, payment |
| `Strict-Transport-Security` (HSTS) | Use only https with this name, for the time given |

**Screens that need it:** none. The person sees no difference.

The API already sends its own headers. They change nothing for the apps.

## The order of the work

1. **Prepare the app** ("Before the policy" below). Without it, the policy breaks the pages.
2. **Report only.** Send the policy as `Content-Security-Policy-Report-Only`, on the preview. Open every page as each
   role, with the browser's console open. Correct what it reports.
3. **Enforce.** Send the same value as `Content-Security-Policy`, on the preview, and open every page again. Production only
   gets the enforced one.

The work is finished when no page of the app shows a violation in the console with the enforced policy.

## partner-dash and admin-dash

### Before the policy: no inline script

⚠ **The built `index.html` holds an inline script today**, although the comment in `deploy/nginx.conf` says it holds none. Angular
puts the most urgent styles in the page, and a small script then turns the stylesheet on. The policy blocks that
script, and **the app shows without its styles**.

Turn it off in `angular.json`, in the `production` configuration of `build`:

```json
"optimization": {
  "scripts": true,
  "fonts": true,
  "styles": { "minify": true, "inlineCritical": false }
}
```

Check the result: the only `<script>` of `dist/<app>/browser/index.html` is `<script src="main-….js" type="module">`.

### The policy

On one line:

```
default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://images.marocsphere.com; connect-src 'self' https://api.marocsphere.com; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'
```

`Permissions-Policy`:

```
camera=(), microphone=(), geolocation=(), payment=()
```

### Where: `deploy/nginx.conf`

⚠ **In nginx, an `add_header` in a `location` removes all those of the `server`.** The page is served by
`location = /index.html`, which has its own: put both headers **there**, with `always`. Only the page needs them, not the scripts and images.

```nginx
location = /index.html {
    # … the headers that are already there …
    add_header Content-Security-Policy-Report-Only "default-src 'self'; …" always;
    add_header Permissions-Policy "camera=(), microphone=(), geolocation=(), payment=()" always;
}
```

partner-dash opens the shipping label in a new tab from a `blob:` address. That works with this policy.

## The landing site

### Before the policy: the icons

⚠ **The site asks an outside service, `api.iconify.design`, for its icons, on every page.** The policy allows no such service, so the icons would
disappear. Put the icons in the app itself: `iconify-icon` takes them from a collection given to it
([addCollection](https://iconify.design/docs/iconify-icon/add-collection.html)), or draw them inline as the two dashboards do.
Include only the icons the site uses: the whole set is too heavy for the first load.

Check the result: the browser's network tab shows no call to `api.iconify.design` nor `api2.iconify.design`.

### Before the policy: a value for the inline scripts

The pages rendered on the server or at build time hold small inline scripts from Angular. The policy allows them only when they carry a
**nonce**: a random value, new at each answer, that is also in the policy.

1. `src/index.html`: a placeholder on the root element. Angular copies it to each of its scripts.

   ```html
   <app-root ngCspNonce="__CSP_NONCE__"></app-root>
   ```

2. `src/server.ts`: in every answer that is HTML, replace each `__CSP_NONCE__` with a new value, and put the same value in the policy.
   The pages made at build time (the home page, the articles) go through the server too, and need it as much.
   ⚠ Asked by their file name (`/index.html`, `/blogs/<name>/index.html`), they are sent by `express.static` instead, which keeps
   them out of your code and lets browsers cache them for a day. Leave every address in `.html` to Angular, which answers them all:

   ```ts
   const nonce = randomBytes(16).toString('base64'); // from node:crypto, for each answer
   ```

   ```ts
   const files = express.static(browserDistFolder, { /* … the options that are already there … */ });
   app.use((req, res, next) => (req.path.endsWith('.html') ? next() : files(req, res, next)));
   ```

   Check the result: `/`, `/index.html` and an article all carry the policy, and `__CSP_NONCE__` is in none of them.

- **Never the same value twice**, and never a page kept with its value by a cache between the server and the visitor.
- Remove `Content-Length` and `ETag` when the text changes, or compute them again.
- Do not use Angular's `autoCsp` (it does not work with server rendering) nor its `CSP_NONCE` token (it misses some of the scripts).
  See [Angular's security guide](https://angular.dev/best-practices/security#content-security-policy).
- The `application/ld+json` blocks are data: they need nothing.

### The policy

On one line, `<nonce>` being the value of this answer:

```
default-src 'self'; script-src 'self' 'nonce-<nonce>' https://js.stripe.com https://*.js.stripe.com; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://images.marocsphere.com https://*.tile.openstreetmap.org; connect-src 'self' https://api.marocsphere.com https://api.stripe.com; frame-src https://js.stripe.com https://*.js.stripe.com https://hooks.stripe.com; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'
```

| Address | Why |
|---|---|
| `js.stripe.com`, `*.js.stripe.com`, `api.stripe.com` | Stripe's card form |
| `hooks.stripe.com` | The bank's check of a card (3-D Secure) |
| `*.tile.openstreetmap.org` | The pictures of the map |
| `images.marocsphere.com` | The photos of products and experiences |

`Permissions-Policy` (the client's home asks for the position, Stripe's form for payment):

```
camera=(), microphone=(), geolocation=(self), payment=(self "https://js.stripe.com")
```

### The other headers

The site's server sends none of the usual ones today. On every answer:

```
X-Content-Type-Options: nosniff
Referrer-Policy: strict-origin-when-cross-origin
X-Frame-Options: DENY
```

⚠ Not `Referrer-Policy: no-referrer`: OpenStreetMap refuses the map to a site that does not say who it is.

## https only: each app's `deploy/docker-compose.prod.yml`

Traefik sends `Strict-Transport-Security`, not the app. Each name sends its own. Add the labels, with the names of your app:

| App | `<router>` |
|---|---|
| landing | `ms-landing` |
| partner-dash | `ms-partner` |
| admin-dash | `ms-admin` |

```yaml
      traefik.http.routers.<router>.middlewares: <router>-hsts
      traefik.http.middlewares.<router>-hsts.headers.customresponseheaders.Strict-Transport-Security: "max-age=${HSTS_SECONDS:-31536000}"
```

- **landing only:** the bare domain sends it too, before its redirect. Change the line that exists:
  `traefik.http.routers.ms-landing-apex.middlewares: ms-landing-hsts,ms-landing-www`.
- **Not on the plain http routers:** browsers ignore it there.
- **Never `includeSubDomains` nor `preload`.** They would bind names that belong to other services, and a browser keeps the rule for a year.
- `HSTS_SECONDS` goes in the stack's Environment tab: `86400` (one day) on the preview, left out in production (one year). `0` makes browsers forget
  the rule. Add it to the app's `deploy/README.md`.

## Telling the team what is blocked

After the launch, a blocked address must not go unnoticed: a payment form could stop working. Each app listens to the
browser's own event and sends it as an [error report](error-reports.md):

```ts
document.addEventListener('securitypolicyviolation', (e) => {
  const extension = /^(chrome|moz|safari-web)-extension/;
  if (extension.test(e.sourceFile) || extension.test(e.blockedURI)) return;
  // The address without its path: it may hold something personal.
  const blocked = URL.canParse(e.blockedURI) ? new URL(e.blockedURI).origin : e.blockedURI;
  report({
    name: 'ContentSecurityPolicyViolation',
    message: `${e.effectiveDirective} blocked ${blocked}`,
    page: location.pathname,
  });
});
```

- **Build the error handler of [error-reports.md](error-reports.md) first**: no app has it yet. `report` stands for its function that sends a
  report: it adds `app` and `release`, and follows the rules of that page: once per page view, nothing from a developer's computer, never a second try.
- Add the listener before the app starts (`main.ts`), in the browser only.
- **Visitors' extensions** break the policy without any fault of ours. The filter removes most of them, not all: an alert about an address nobody
  knows is probably one.
- **What it cannot tell:** what is blocked while the page is still loading, before `main.ts` runs, such as an inline script without its nonce or the
  dashboards' styles. That breaks every page for everyone, so the console shows it on the preview: open the app there at each release that touches
  `angular.json`, `index.html` or the policy.
- It also works while the policy is report-only.

## When the app needs a new address

A new image host, another payment method, a video: **the policy changes in the same release**, or the browser blocks it. Allow the exact
address and only in the directive that needs it. Never `*`, never `'unsafe-inline'` or `'unsafe-eval'` in `script-src`.

- **Development:** `ng serve` sends no policy. Check a change on the production build.
- **`style-src 'unsafe-inline'`** stays: Angular and Stripe write styles in the page. A style cannot run code.

## What was checked, and what was not

These policies were tried on 2026-12-29 in Chrome, on the production builds of the three apps with the preparations above: 91 pages, signed
in as a client, an artisan, a guide and an admin, with photos, the map, Stripe's card form and a label.

- The landing's icons were the only thing blocked. They were then allowed for the test: moving them into the app is still to do.
- **Not tried:** a real card with 3-D Secure (there is no Stripe account yet), Firefox and Safari. Check them on the preview.

## What the frontend must build

- **landing:** the icons in the app; the nonce, with the `.html` addresses left to Angular; the policy, `Permissions-Policy` and the other headers in `src/server.ts`; the Traefik labels; the error handler, then the report.
- **partner-dash and admin-dash:** `inlineCritical: false`; the policy and `Permissions-Policy` in `deploy/nginx.conf`, with its comment
  corrected; the Traefik labels; the error handler, then the report.
- **States and translation keys:** none.

## What changed for existing screens

Nothing until the app sends the policy.
