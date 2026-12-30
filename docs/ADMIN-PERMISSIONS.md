# Staff levels and permissions

Step 3.10 (D-64 owner, D-65 technical). Who among the platform's staff may do what, and how a
SUPER_ADMIN changes that for one person. The code is the source of truth:
`core/auth/Permission.java` holds every row of the table below, and
`GET /api/admin/staff/{id}/permissions` shows a person's matrix.

## The levels

| Level | Role | Who | Dashboard |
|---|---|---|---|
| 0 | `DEVELOPER` | the developers maintaining the platform | admin-dash |
| 1 | `SUPER_ADMIN` | the owner (the main admin) and the people they trust as much | admin-dash |
| 2 | `ADMIN` | operations: content, moderation, bookings, the support team | admin-dash |
| – | `ADMIN_DATA` | analysts: dashboards and lists, read only | admin-dash |
| 3 | `SUPPORT` | the support team: answers users, looks after their accounts | admin-dash |
| 4 | `CLIENT`, `ARTISAN`, `GUIDE`, `DMC` | the marketplace's users (not staff) | their own |

`ADMIN_DATA` is outside the ladder. For the rules below it counts as **between levels 2 and 3**:
an ADMIN can be allowed to manage ADMIN_DATA accounts, a SUPPORT never can.

## The rules

1. **Downward only.** A member manages accounts of a **lower** level only, never their own level
   or above. They can **see** members of their own level (an ADMIN sees the other ADMINs).
2. **Higher levels hold the lower levels' powers.** By default an ADMIN can do everything a SUPPORT
   can, a SUPER_ADMIN everything an ADMIN can.
3. **The one exception:** a SUPER_ADMIN may **create** another SUPER_ADMIN, but cannot edit,
   suspend or close them afterwards. Only a DEVELOPER can.
4. **DEVELOPER can do everything**, including managing SUPER_ADMINs and their permissions. Its
   own permissions cannot be changed. Developer accounts are created only on the server
   (`admin create-developer`), never through the API, and in production only on purpose.
5. **Nobody acts on themselves** through the staff endpoints: no suspending, closing or editing your
   own permissions. Your own name, phone and password go through `/api/account` like everyone.
6. **ADMIN_DATA only reads.** No permission that changes something can be given to it.
7. **Every change by staff is recorded** in the audit log: who, what, on which record, when. So is each reading of a
   reported message or its conversation (launch plan P3.4).

## The permission matrix

Each staff member has a matrix: their level's **defaults**, plus permissions **granted** to them,
minus permissions **revoked** from them. Only the differences are stored, so when a level's
defaults change in the code, everyone at that level follows.

A SUPER_ADMIN (or a DEVELOPER) changes the matrix of someone **below** them:

- **Grant** a permission the person's level does not have by default, for example let one ADMIN
  create ADMIN_DATA accounts. A grant is allowed only up to the permission's **ceiling** (the
  "Grantable to" column): never a power over the person's own level or above. You can only give
  what you hold yourself.
- **Revoke** a default, for example an ADMIN who may see the support team but not suspend them.

A change applies on the person's **next request**, without signing in again.

## Every staff action

**Default** is the lowest level holding it out of the box (and those above it, by rule 2);
"+ DATA" means ADMIN_DATA has it too. **Grantable to** is the lowest level it can be granted to.

### Marketplace accounts (clients, artisans, guides, DMCs)

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `ACCOUNTS_VIEW` | List and open clients, artisans, guides, DMCs | SUPPORT + DATA | SUPPORT |
| `ACCOUNTS_EDIT` | Create them, edit their identity and profile, send mails to their address again (P1.1), confirm it by hand (P1.4) | SUPPORT | SUPPORT |
| `ACCOUNTS_SUSPEND` | Suspend and reactivate them | SUPPORT | SUPPORT |
| `ACCOUNTS_CLOSE` | Close and anonymise them (cannot be undone) | **ADMIN** | SUPPORT |
| `GUIDES_CERTIFY` | Change a guide's certification (what lets them be listed) | **ADMIN** | SUPPORT |

SUPPORT looks after users' accounts day to day. Two actions start at ADMIN: closing, because it
destroys personal data for good, and certifying a guide, because it is a trust decision (D-50).
Either can be granted to a senior support agent.

### Staff accounts

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `SUPPORT_STAFF_VIEW` | List and open support agents | SUPPORT + DATA | SUPPORT |
| `SUPPORT_STAFF_EDIT` | Create support agents, edit them, send mails to their address again (P1.1) | ADMIN | ADMIN |
| `SUPPORT_STAFF_SUSPEND` | Suspend and reactivate support agents | ADMIN | ADMIN |
| `SUPPORT_STAFF_CLOSE` | Close support agents' accounts | ADMIN | ADMIN |
| `DATA_STAFF_VIEW` | List and open ADMIN_DATA accounts | SUPER_ADMIN | ADMIN |
| `DATA_STAFF_EDIT` | Create ADMIN_DATA accounts, edit them, send mails to their address again (P1.1) | SUPER_ADMIN | ADMIN |
| `DATA_STAFF_SUSPEND` | Suspend and reactivate them | SUPER_ADMIN | ADMIN |
| `DATA_STAFF_CLOSE` | Close them | SUPER_ADMIN | ADMIN |
| `ADMIN_STAFF_VIEW` | List and open ADMIN accounts | ADMIN | ADMIN |
| `ADMIN_STAFF_EDIT` | Create ADMINs, edit them, send mails to their address again (P1.1) | SUPER_ADMIN | SUPER_ADMIN |
| `ADMIN_STAFF_SUSPEND` | Suspend and reactivate ADMINs | SUPER_ADMIN | SUPER_ADMIN |
| `ADMIN_STAFF_CLOSE` | Close ADMINs' accounts | SUPER_ADMIN | SUPER_ADMIN |
| `SUPER_ADMIN_STAFF_VIEW` | List and open SUPER_ADMIN accounts | SUPER_ADMIN | SUPER_ADMIN |
| `SUPER_ADMIN_STAFF_CREATE` | Create another SUPER_ADMIN (rule 3) | SUPER_ADMIN | SUPER_ADMIN |
| `SUPER_ADMIN_STAFF_MANAGE` | Edit, suspend, reactivate, close a SUPER_ADMIN, send mails to their address again (P1.1) | DEVELOPER | DEVELOPER |
| `DEVELOPER_STAFF_VIEW` | List and open DEVELOPER accounts | DEVELOPER | DEVELOPER |

Whoever may edit a staff account may also send mails to its address again (launch plan P1.1).

Support agents are created at `/api/admin/support-agents` (they have a support profile);
SUPER_ADMIN, ADMIN and ADMIN_DATA accounts at `/api/admin/staff`.

### Permissions and audit

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `PERMISSIONS_VIEW` | See another member's matrix (your own is always visible) | SUPER_ADMIN | SUPER_ADMIN |
| `PERMISSIONS_MANAGE` | Grant and revoke for members below you | SUPER_ADMIN | SUPER_ADMIN |
| `AUDIT_VIEW` | Read the audit log | SUPER_ADMIN | SUPER_ADMIN |

### Bookings and reviews

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `BOOKINGS_VIEW` | List and open every booking | SUPPORT + DATA | SUPPORT |
| `BOOKINGS_CANCEL` | Cancel a booking for the platform (refunds the client) | **ADMIN** | SUPPORT |
| `REVIEWS_VIEW` | List and open reviews of artisans and guides | SUPPORT + DATA | SUPPORT |
| `REVIEWS_MODERATE` | Hide and unhide a review, with a reason | SUPPORT | SUPPORT |
| `PLATFORM_REVIEWS_MODERATE` | List, approve, reject, delete reviews of MarocSphere itself | **ADMIN** | SUPPORT |

Cancelling moves money, so it starts at ADMIN. Hiding an abusive review is everyday support work.
Reviews of MarocSphere are shown on the public site, so choosing them belongs to ADMIN.

### Products and experiences (launch plan P1.9)

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `COMMUNITY_VIEW` | List and open every published post and the interest groups (`/api/admin/community`), never a draft (P6.1, D-103); the travel groups and who is in them, never what they say (D-212); the departures and who joined them (D-213) | SUPPORT + DATA | SUPPORT |
| `COMMUNITY_MODERATE` | Hide a post or a travel group with a reason its author reads, show it again; invite a traveller to a group, take one out (D-212); approve a guide's first departure, cancel any, take a traveller out (D-213) | SUPPORT | SUPPORT |
| `CATALOG_VIEW` | List and open every product and experience (`/api/admin/products`, `/api/admin/experiences`), drafts included | SUPPORT + DATA | SUPPORT |
| `CATALOG_MODERATE` | Hide one with a reason, show it again | **ADMIN** | SUPPORT |

Hiding a listing stops its owner's sales, so it starts at ADMIN; a senior support agent can receive it.

### Reports (launch plan P3.4)

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `REPORTS_VIEW` | List and open the reported items, with who reported them and why (`/api/admin/report-cases`) | SUPPORT + DATA | SUPPORT |
| `REPORTS_HANDLE` | Decide: dismiss, hide the item, suspend the account. Hiding also needs `CATALOG_MODERATE` (a listing) , `REVIEWS_MODERATE` (a review) or `COMMUNITY_MODERATE` (a post, a travel group, one of its messages), suspending `ACCOUNTS_SUSPEND` | SUPPORT | SUPPORT |
| `REPORTED_CONVERSATIONS_VIEW` | Read a reported message (its copy stays in the case for 12 months after the decision) and, while the case is open, its whole conversation | SUPPORT | SUPPORT |

Handling reports is everyday support work; hiding a listing stays with ADMIN, as everywhere. Private messages have a
permission of their own, which the data team does not have by default, and each reading is in the audit log.

### Orders and shipping (3.13)

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `ORDERS_VIEW` | List and open every order and parcel (`/api/admin/orders`, `/api/admin/shipments`), with the delivery address | SUPPORT + DATA | SUPPORT |
| `ORDERS_CANCEL` | Cancel an order before it ships (refunds the client) | **ADMIN** | SUPPORT |
| `SHIPMENTS_MANAGE` | Ask the carrier for a parcel's tracking now | SUPPORT | SUPPORT |

Following an order and its parcel is what support answers clients with every day. Cancelling
moves money, like a booking's, so it starts at ADMIN. Refreshing a parcel's tracking changes
nothing but how fresh it is.

### Money (3.12)

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `PAYMENTS_VIEW` | List and open every payment (`/api/admin/payments`) | ADMIN + DATA | SUPPORT |
| `BOOKINGS_REFUND` | Give money back on a closed booking | **ADMIN** | SUPPORT |
| `ORDERS_REFUND` | Give money back on a damaged or lost parcel (3.13) | **ADMIN** | SUPPORT |
| `EARNINGS_VIEW` | The earnings ledger and who is owed what | ADMIN + DATA | SUPPORT |
| `PAYOUTS_VIEW` | List and open payouts, bank details masked | ADMIN + DATA | SUPPORT |
| `PAYOUTS_MANAGE` | Make payouts, mark them paid or failed; see bank details whole | **SUPER_ADMIN** | ADMIN |

Reading money is ADMIN's and the data team's, not front-line support's. A refund moves money
like a cancellation, so it starts at ADMIN. Payouts send money out of the company to a bank
account: the main admin makes them by default, and may hand the task to an ADMIN they trust.

### Content

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `LANDMARKS_VIEW` | The admin list of landmarks | SUPPORT + DATA | SUPPORT |
| `LANDMARKS_EDIT` | Create, edit, delete landmarks | ADMIN | SUPPORT |
| `LANDMARKS_IMPORT` | Import landmarks from a CSV file | ADMIN | SUPPORT |
| `COOPERATIVES_VIEW` | The admin list of cooperatives; the passports of the objects (D-215); the partners around a departure, their reports and results (D-216) | SUPPORT + DATA | SUPPORT |
| `COOPERATIVES_EDIT` | Create, rename, delete and merge cooperatives; write, verify and publish their pages; open, change and confirm their departures (D-213); write, publish and withdraw the passports of the objects (D-215); write the partners, their private links, and who sells a departure (D-216) | ADMIN | SUPPORT |
| `COMMUNITY_GROUPS_EDIT` | Create, change, archive and restore the interest groups, their covers | ADMIN | SUPPORT |

### Analytics

| Permission | What it allows | Default | Grantable to |
|---|---|---|---|
| `STATS_VIEW` | The platform statistics (`/api/admin/stats`) and its money: charges, commission, fees, best sellers (`/api/admin/stats/money`, P3.3). What waits (`/api/admin/stats/todo`, D-217) needs no permission of its own: each line has one | ADMIN + DATA | SUPPORT |
| `PRICING_VIEW` | The price predictions | ADMIN + DATA | SUPPORT |

### Not in the matrix

- **The support inbox** (`/api/support/conversations`) is the SUPPORT role's own work: it needs a
  support agent profile and stays with SUPPORT.
- **Your own account** (`/api/account/…`): profile, password, notifications, and
  `GET /api/account/permissions` (your level and your effective permissions, which the dashboard
  uses to show or hide its buttons).

## Defaults per level, in short

| | DEVELOPER | SUPER_ADMIN | ADMIN | ADMIN_DATA | SUPPORT |
|---|---|---|---|---|---|
| Marketplace accounts | all | all | all | view | view, edit, suspend |
| Guide certification | ✓ | ✓ | ✓ | | |
| Support agents | all | all | all | view | view |
| ADMIN_DATA accounts | all | all | | | |
| ADMIN accounts | all | all | view | | |
| SUPER_ADMIN accounts | all | view, create | | | |
| DEVELOPER accounts | view | | | | |
| Permissions, audit | all | all | | | |
| Bookings | all | all | all | view | view |
| Orders, parcels | all | all | all | view | view, refresh tracking |
| Payments, earnings, payouts | all | all | view, refund | view | |
| Making payouts | ✓ | ✓ | | | |
| Reviews | all | all | all | view | view, hide |
| Products, experiences | all | all | all | view | view |
| Reports | all | all | all | view, without messages | view, decide, read the conversation; not hide a listing |
| Landmarks, cooperatives | all | all | all | view | view |
| Stats, pricing | ✓ | ✓ | ✓ | ✓ | |
