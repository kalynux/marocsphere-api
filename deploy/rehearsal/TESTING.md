# Testing MarocSphere on your own computer

Follow this guide each time you want to try the site by hand: before the first deploy, and after
any change. It runs the **real thing**: the four apps the server will run, from the images GitHub
built, behind the real addresses (`www.`, `partner.`, `admin.marocsphere.com`). Only your own
computer and a separate Chrome window see them. Your usual browser and the live site are not
touched.

The technical background is in [README.md](README.md); you don't need it to follow this guide.

**Contents**

1. [Which way to test](#1-which-way-to-test)
2. [Once, before the first time](#2-once-before-the-first-time)
3. [Start it](#3-start-it)
4. [The automatic checks](#4-the-automatic-checks)
5. [Open the test browser](#5-open-the-test-browser)
6. [Test accounts](#6-test-accounts)
7. [The human test checklist](#7-the-human-test-checklist)
8. [What can't be tested here](#8-what-cant-be-tested-here)
9. [Reporting a problem](#9-reporting-a-problem)
10. [Stop or reset](#10-stop-or-reset)
11. [When something goes wrong](#11-when-something-goes-wrong)

---

## 1. Which way to test

| You want to test | Use | Images |
|---|---|---|
| A change that is **pushed to `main`** (the usual case) | this guide, `TAG=test` | the ones GitHub built from `main` |
| **What the server will run** (before a deploy) | this guide, `TAG=production` | the ones from the `production` branch |
| A change **not pushed yet** | each repo's README, "Run it locally" (development mode, `localhost:4200`, …) | built on your computer |

This guide only runs what GitHub has built. A change that is not pushed yet is not in it.

**Before testing a new change**, check that GitHub has finished building it. In each repo you
changed, open **Actions** on GitHub: the latest **Release image** run for your commit must show a
green tick. While it is still running, you would test the previous version.

The four repos: `kalynux/marocsphere-api`, `kalynux/marocsphere-landing`,
`kalynux/marocsphere-partner-dash`, `kalynux/marocsphere-admin-dash`.

---

## 2. Once, before the first time

- [ ] **Docker Desktop** is installed.
- [ ] **Google Chrome** is installed.
- [ ] **Git Bash** is installed (it comes with Git for Windows). In VS Code, open a terminal, then
      pick "Git Bash" in the menu next to the `+`.
- [ ] The four repos sit side by side, as in the workspace:
      `backend/marocsphere-api` and `frontend/landing`, `frontend/partner-dash`,
      `frontend/admin-dash`.
- [ ] Each repo is up to date (`git pull` in each). The script uses the deploy files of the
      three frontend repos.

---

## 3. Start it

1. Open **Docker Desktop** and wait for "Engine running".
2. Stop anything else that uses ports 80 and 443: another local web server, or the old
   MarocSphere app.
3. In **Git Bash**, go to the `marocsphere-api` folder:

   ```bash
   cd <your workspace>/backend/marocsphere-api
   ```

4. Pick **one** of these:

   **A. The first time, or a fresh start** (everything from before is deleted):

   ```bash
   deploy/rehearsal/rehearse.sh wipe
   read -rs MAIN_ADMIN_PASSWORD && export MAIN_ADMIN_PASSWORD
   ```

   Type the main admin's password (at least 12 characters), then press Enter. Nothing shows
   while you type; that's normal. Then start everything:

   ```bash
   TAG=test deploy/rehearsal/rehearse.sh up
   unset MAIN_ADMIN_PASSWORD
   ```

   **B. Again, keeping your accounts and data** (to test a new change, for example):

   ```bash
   TAG=test deploy/rehearsal/rehearse.sh up
   ```

   It downloads the newest images and keeps the database.

   Write `TAG=production` instead of `TAG=test` to test what the server will run (see
   [section 1](#1-which-way-to-test)).

5. Wait for **`Up.`** on the last line: about 2 minutes the first time, less after that.

The main admin is **`owner@rehearsal.test`**, with the password you typed in A. Keep that
password somewhere safe on your computer, never in a repo.

---

## 4. The automatic checks

```bash
deploy/rehearsal/rehearse.sh check
```

- [ ] Every line says `ok`, and the last one says **`All checks passed.`**

These cover the addresses, the http→https redirects, the API and its database, which sites may
call the API, the "test site" mode, the "don't list in search engines" header, the 404 page and
the image storage.

If a line says `FAIL`, stop here: copy the output and send it (see
[section 9](#9-reporting-a-problem)).

---

## 5. Open the test browser

Open **PowerShell** (Start menu → "PowerShell"), paste this block, then press Enter:

```powershell
& "C:\Program Files\Google\Chrome\Application\chrome.exe" `
  --user-data-dir="$env:TEMP\ms-rehearsal-chrome" `
  --host-resolver-rules="MAP marocsphere.com 127.0.0.1, MAP *.marocsphere.com 127.0.0.1" `
  --ignore-certificate-errors `
  https://www.marocsphere.com
```

If PowerShell can't find Chrome, change the first line to
`& "$env:LOCALAPPDATA\Google\Chrome\Application\chrome.exe" `.

- A new Chrome window opens with its own empty profile, and a bar about ignored certificate
  errors. Both are expected here, and neither appears on the real server.
- **Test only in this window.** In your usual Chrome, the same addresses still go to the live
  site.
- **To test the phone layout**, press `F12`, then the phone-and-tablet icon (top left of the
  panel).
- **To see technical errors**, press `F12` and open the **Console** tab. Red lines there are
  worth a screenshot.

---

## 6. Test accounts

Use made-up addresses that end in **`@rehearsal.test`**: the domain `.test` can never receive
email. For example:

| Who | Email | Created by |
|---|---|---|
| Main admin | `owner@rehearsal.test` | the start command ([section 3](#3-start-it)) |
| Staff member | `staff1@rehearsal.test` | the main admin: **Team → New** |
| Artisan (created by staff) | `artisan1@rehearsal.test` | the admin: **Accounts → Artisans → New** |
| Artisan (signed up alone) | `artisan2@rehearsal.test` | themselves: **Sign up** on www, "Artisan" |
| Guide | `guide1@rehearsal.test` | the admin: **Accounts → Guides → New** (guides can't sign up alone) |
| Client | `client1@rehearsal.test` | themselves: **Sign up** on www |
| Second client | `client2@rehearsal.test` | themselves |

Note each account's password as you create it.

A fresh start ([section 3](#3-start-it), A) deletes all accounts except the main admin.

---

## 7. The human test checklist

Tick the boxes as you go. **After a small change**, do [7.1](#71-on-every-test) plus the part your
change touches. **Before a deploy**, do everything.

### 7.1 On every test

- [ ] The yellow **test-site banner** is at the top of www, partner and admin.
- [ ] **Languages:** switch www between FR, EN and AR (in Arabic, the page reads right to left),
      and partner and admin between FR and EN. No text shows a raw code such as
      `CHECKOUT.PAY_BEFORE`.
- [ ] **Phone layout** ([section 5](#5-open-the-test-browser)): menus open, nothing is cut off
      or overlaps, buttons can be pressed.
- [ ] **The Console** (`F12`) shows no red errors on the pages you tested.
- [ ] **Refresh** (`F5`) on an inner page: the same page comes back, not a blank one or a 404.

### 7.2 Admin: https://admin.marocsphere.com

- [ ] Sign in as `owner@rehearsal.test`. The overview loads.
- [ ] A wrong password is refused, with a clear message.
- [ ] **Accounts:** create an artisan and a guide, giving each a first password. Open them again,
      change a detail, save. The lists show them.
- [ ] **Accounts → Clients and DMCs:** the lists open, and you can create and open an account.
- [ ] **Team:** create a staff member with limited permissions, then sign in as them in a private
      window (`Ctrl+Shift+N` inside the test browser). The pages they lack are hidden or
      refused.
- [ ] **Landmarks:** create one in Marrakech. It appears on the client's map (7.5).
- [ ] **Cooperatives:** create one. It can be chosen for an artisan.
- [ ] **Pricing:** the page opens and shows the settings.
- [ ] Open **Bookings, Orders, Shipments, Payments, Earnings, Payouts, Reviews, Platform reviews,
      Inbox and Audit**: each loads. They fill up as you run 7.6.
- [ ] **Sign out:** you land on the login page. The browser's back button doesn't show the
      dashboard again.

### 7.3 Artisan: https://partner.marocsphere.com

Sign in as the artisan the admin created.

- [ ] **Profile:** fill it in (photo, description, city). Save, then refresh: it is kept.
- [ ] **Products:** create one with **photos** and a price, stock and weight, then publish it.
      The photo shows in the list and on the public page (7.5).
- [ ] Edit the product (price, stock), save, check the public page again. Unpublish it: it
      leaves the marketplace. Publish it again.
- [ ] **Sustainability:** the page opens and saves.
- [ ] **Workshops** (if this artisan offers them): they are part of a product, in its form. Set
      one up with times. It can then be booked on www.
- [ ] **Orders, Reservations, Reviews, Messages, Notifications, Earnings, Support:** each opens.
      They fill up in 7.6.
- [ ] Sign in as the artisan who **signed up alone** (`artisan2`). Everything above works for
      them too.

### 7.4 Guide: https://partner.marocsphere.com

Sign in as the guide.

- [ ] **Profile:** fill it in and save.
- [ ] **Experiences:** create one (city and meeting point are needed to publish), add photos,
      publish. It appears on www.
- [ ] **Private tour:** set it up and save.
- [ ] **Reservations, Reviews, Messages, Notifications, Earnings, Support:** each opens.

### 7.5 Public site and client: https://www.marocsphere.com

Signed out first:

- [ ] **Home page:** it loads, and the links in the menu and footer work.
- [ ] **Blog:** the list and one post open.
- [ ] **Marketplace:** the artisan's product and the experiences appear. Filters and search
      change the list.
- [ ] **Product page:** photos, price and the artisan are right. The artisan's link opens their
      profile.
- [ ] **Guide and artisan profiles:** they show the right details and offers.
- [ ] An address that doesn't exist (`/no-such-page`) shows the 404 page.
- [ ] Old addresses still work: `https://marocsphere.com/marketplace` lands on
      `https://www.marocsphere.com/marketplace`.

Then **Sign up** as `client1`:

- [ ] Sign-up works, and you land in the client area.
- [ ] **Client home:** the AI guide answers (with a canned text, see 8). The **map** shows
      Marrakech and the landmark created in 7.2.
- [ ] **Favourites:** add a product and a guide. They show on the Favourites page and stay
      there after a refresh.
- [ ] **Profile:** change your details, save, refresh.
- [ ] **Sign out, then sign in again:** your data is still there.

### 7.6 Whole journeys across the three apps

**A product order**

1. [ ] Client: add the product to the **cart**, change the quantity, go to **checkout**, add a
       delivery address.
2. [ ] On the payment step, the box says **"Mode test"**. Choose **"Paiement accepté"** and pay.
       The order shows as paid.
3. [ ] Artisan: the order appears under **Orders**, to ship. **Ship** it: a tracking number and
       a label (PDF) appear.
4. [ ] Admin: the order, its **payment** and its **shipment** appear.
5. [ ] Over the next hours the shipment moves on by itself (one step about every 30 minutes) until
       **delivered**. The client sees the tracking change.
6. [ ] Once delivered, the client can **review the artisan**. The review shows on the artisan's
       profile, and the admin can hide it.
7. [ ] Another order: the client **cancels before it ships**. It is refunded, and the artisan no
       longer has it to ship.
8. [ ] Another order: at payment, choose a **failed** or **cancelled** result. No order reaches
       the artisan.

**A booking (guide or workshop)**

1. [ ] Client: open an experience, choose a date and time, **book** and pay ("Paiement
       accepté"). The booking says it is waiting for the provider.
2. [ ] Guide: the booking appears under **Reservations**. **Accept** it. The client now sees it
       confirmed, with the meeting details.
3. [ ] Book again and have the guide **reject** it. The client is told, and nothing is charged.
4. [ ] The client **cancels** a confirmed booking more than 48 hours before the start: fully
       refunded. Less than 48 hours before: no refund. The page says so before confirming.
5. [ ] Book a session that **starts soon** (the earliest time offered). Once it has ended, the
       guide marks it **completed** (or **no-show**). After completed, the client can **review the
       guide**.
6. [ ] Notifications: each step above reaches the right person (the bell, and **Notifications**).
7. [ ] Admin: the bookings and their payments appear.

**Talking to each other**

- [ ] The client sends a **message** to the artisan or guide. It arrives, and they reply.
- [ ] The client opens **Support** and writes. It arrives in the admin **Inbox**, and the admin's
      reply reaches the client.
- [ ] The client leaves a **review of MarocSphere**. The admin sees it under **Platform reviews**
      and can approve or hide it.

### 7.7 Safety checks

- [ ] Signed out, open `https://admin.marocsphere.com/accounts` directly: the admin login page
      shows, not the data.
- [ ] Signed out, open `https://partner.marocsphere.com/products`: the partner login page shows.
- [ ] Signed in as a **client**, open `https://partner.marocsphere.com`: you are sent back to
      www, never into the partner dashboard.
- [ ] Signed in as a **client** or an **artisan**, open `https://admin.marocsphere.com`: refused.
- [ ] The client can't see another client's orders (sign in as `client2`).
- [ ] **Sign out** in one app signs you out of the others too (a single session for
      `.marocsphere.com`).

---

## 8. What can't be tested here

These are not mistakes. They are how the preview is set up (plan, D-73):

- **Payments are pretend.** No card form, nothing charged: you pick the result yourself. Real
  Stripe comes at the launch.
- **Shipping is pretend.** No real DHL. Parcels move on by themselves and always arrive.
- **The AI guide gives canned answers.** The real assistant (n8n) comes later.
- **Exchange rates are fixed values,** not live ones.
- **The site sends no emails.** Nothing goes to an inbox; notifications stay in the apps.
- **The site starts empty.** It has no demo products, guides or reviews: the test site is
  public, so it holds only what you enter.
- **Things that need time:** a booking completes by itself 48 hours after the session (unless
  the provider marks it sooner), and earnings are held 7 days after delivery or the session
  before a payout. Locally you would have to leave everything running that long. Check the
  start of these flows here, and the rest on the preview server.
- **The certificate warning** and the address mapping exist only on your computer.

---

## 9. Reporting a problem

Send one message per problem, with:

```text
App and page:   (e.g. partner.marocsphere.com/products/new)
Signed in as:   (e.g. artisan1@rehearsal.test, or signed out)
Steps:          1. …  2. …  3. …
Expected:       …
What happened:  …
Screenshot:     (the page, and the Console tab if it shows red lines)
Images:         TAG=test or TAG=production, and the date
```

Never put a real password in the report. Test passwords are fine.

---

## 10. Stop or reset

Close the test Chrome window, then in Git Bash, in `marocsphere-api`:

| Command | Does |
|---|---|
| `deploy/rehearsal/rehearse.sh down` | Stops everything and **keeps** the accounts and data for next time. |
| `deploy/rehearsal/rehearse.sh wipe` | Stops everything and **deletes** all data. The next start is section 3, A. |

To also remove the test browser's profile, delete the folder `%TEMP%\ms-rehearsal-chrome`.

---

## 11. When something goes wrong

| What you see | What to do |
|---|---|
| `Cannot connect to the Docker daemon` / `docker: command not found` | Start Docker Desktop and wait for "Engine running". |
| `port is already allocated` or `address already in use` (80 or 443) | Another program uses that port. Stop the other web server or the old app, then run `up` again. |
| `MAIN_ADMIN_PASSWORD not set: no main admin created` | Normal with B in section 3. For a new main admin, use A. |
| You forgot the main admin's password | Start fresh: section 3, A (this deletes the data). |
| The checks say `FAIL` just after a push | GitHub may still be building. Wait for the green tick ([section 1](#1-which-way-to-test)), run `up`, then `check`. |
| The browser shows the **live** site, or "site can't be reached" | You are in your usual Chrome. Open the test window ([section 5](#5-open-the-test-browser)). |
| A blank page | Press `F12` → Console, take a screenshot, report it ([section 9](#9-reporting-a-problem)). |
| `rehearse.sh: Permission denied` | Run it as `bash deploy/rehearsal/rehearse.sh …`. |
| Anything else | Copy the whole terminal output and send it. |
