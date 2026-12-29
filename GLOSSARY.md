# MarocSphere

The marketplace for artisans, guides and cooperatives, and the clients who buy from them. Terms are added
as they are settled; used by the API and the three apps.

## Emails

**Mail**:
A message MarocSphere sends to a person's email address. One event gives at most one mail per recipient.
_Avoid_: notification, message

**Notification**:
What a person reads in the bell of an app. An event can give a notification, a **Mail**, or both.
_Avoid_: mail, alert

**Undeliverable address**:
An account's email address that a mail server said does not exist. It gets no **Mail** until staff clear it or
the address changes; its account keeps working and receives every **Notification**.
_Avoid_: bounced account, blocked account, invalid user

**Confirmed address**:
An account's email address that its owner has proved is theirs, by a **Confirmation link**, a **Reset link**, the link of
a **Change of address**, or the word of staff. Without one a person cannot pay, book, write to a partner or publish. In the code: `emailVerifiedAt`.
_Avoid_: verified account, verified partner (staff check those), certified (a guide), activated

**Confirmation link**:
The link a new account receives by **Mail** to make its address a **Confirmed address**. It works for 48 hours,
and each one sent works until its own end.
_Avoid_: activation link, magic link (it signs nobody in)

**Held mail**:
A **Mail** that a test environment keeps instead of sending, because its recipient is not on the list of
people who may receive one.
_Avoid_: blocked mail, failed mail

**Mail topic**:
A kind of **Mail** a person can switch off: reviews, or messages. Every other mail is always sent.
_Avoid_: newsletter, subscription, category

**Stop link**:
The link at the bottom of a **Mail** with a **Mail topic**. It switches that topic off for the person the mail was
sent to, without signing in.
_Avoid_: unsubscribe token, opt-out link

**Reminder**:
A **Mail** and a **Notification** sent once, shortly before a moment that matters: a booking expires, an order is
cancelled, a session starts. None is sent when there is nothing left to do.
_Avoid_: follow-up, alert (to the owner)

**Invitation to review**:
The one **Mail** that asks a client, a day after a session or a delivery, to review that artisan or guide.
_Avoid_: review reminder, survey

## Marketplace

**Craft**:
What an artisan does, one of fourteen (pottery, weaving…), "other" included. A product has a category instead: what is sold.
In the code: `craftCategory`.
_Avoid_: trade, craft category, speciality

**Listing**:
A product or an experience, drafts included.
_Avoid_: item, offer, ad

**On the marketplace**:
Said of a **Listing** that visitors can see now: published, not deleted, not hidden, and its artisan's account
enabled or its guide shown to visitors.
_Avoid_: active, live, online

**Hidden listing**:
A **Listing** that staff took off the marketplace, with a reason its owner reads. Only staff can show it again.
_Avoid_: unpublished (its owner's own choice), suspended (an account), deleted, banned

## Parcels sent abroad

**Customs data**:
What customs ask of a product that leaves Morocco: its **HS code**, what it is and its main material in English, and its country
of origin. Asked from an artisan who ships abroad.
_Avoid_: customs declaration (a paper), export data, product details

**HS code**:
The international number that classifies goods for customs, 6 to 10 digits. The artisan gives it and answers for it.
_Avoid_: tariff code, category (MarocSphere's own list)

**Commercial invoice**:
The paper that travels with a parcel abroad and tells customs what is inside and what it is worth. Not a bill to pay.
_Avoid_: invoice alone, receipt (what the client keeps)

## Money figures

**Charge**:
The moment a client's money is taken: when a booking is accepted, or when a checkout is paid. A card that is only
held is not charged.
_Avoid_: payment (it may never be charged), sale, revenue

**Commission**:
MarocSphere's share of a sale that is closed: a session done, a client who did not come or cancelled too late, an order
delivered. Taken on what the client paid and did not get back, never on shipping.
_Avoid_: fee, margin, revenue

**Payment fee**:
What the payment service keeps on a **Charge**. MarocSphere pays it, and does not get it back after a refund.
_Avoid_: commission, bank costs

**Net**:
In the figures for staff, the **Commission** less the **Payment fee**s of a period. It may be negative. For an artisan or
guide, the net of an earning is another thing: what they receive.
_Avoid_: profit, turnover

## Reports

**Report**:
What a client, an artisan or a guide tells MarocSphere about something wrong they saw: a **Listing**, an artisan, a guide,
a review, a message or a **Post**. Not an **Error report** (an app's own error).
_Avoid_: complaint, flag, dispute (about a booking or an order)

**Report case**:
Every **Report** on one item until staff decide. An item has at most one open; reported again later, it gets a new one.
_Avoid_: ticket, support conversation

**Decision**:
What staff do about a **Report case**, once and for every **Report** in it: dismiss it, hide the item, or suspend the
account of its owner.
_Avoid_: verdict, sanction

**Outcome**:
What the people who reported are told of the **Decision**: action was taken, or no problem was found. Never which action.
_Avoid_: result, decision

## Community

**Post**:
What a traveller shares on the site: a text, photos, and links to a landmark, a guide, an artisan, an experience or a trip. A draft
until it is published, then never changed. The site may call it a "moment".
_Avoid_: publication, story, article (the blog)

**Interest group**:
Travellers who share an interest, such as hiking. Staff create it, people join and leave it, members post in it.
_Avoid_: community (all of it), club, conversation

**Block**:
One traveller no longer sees another one's **Post**s. The other is not told. Not a suspension, which is staff's.
_Avoid_: ban, mute

**Hidden post**:
A **Post** only its author still sees: staff hid it, or enough **Report**s did, until staff look at it.
_Avoid_: deleted, unpublished

## Payouts

**RIB**:
The 24 digits that identify a Moroccan bank account. An artisan or guide gives theirs to be paid.
_Avoid_: account number, IBAN

**Check key**:
The last two digits of a **RIB**, worked out from the others. A wrong one means the RIB was mistyped; a right one
does not prove that the account exists.
_Avoid_: checksum, control code

**Masked RIB**:
A **RIB** shown with its last 4 digits only: what everyone sees, except staff who make payouts.
_Avoid_: hidden RIB, partial RIB

**Encryption key**:
The secret that makes the stored **RIB**s readable, kept outside the database. Not the **Check key**.
_Avoid_: password, token

## Protection against abuse

**Rate limit**:
How many times one account, one email address or one internet address may do something in a given time. Past it, everything of
that kind is refused until the time is over.
_Avoid_: quota, throttling, ban

**Reset link**:
The link a person receives by **Mail** to choose a new password after forgetting theirs. It works once, for one
hour, and only the newest one of an account works.
_Avoid_: recovery code, magic link (it signs nobody in), activation link

**Change of address**:
The replacement of an account's email address by another one, asked with the password. It waits until its link, sent to the
new address, is used; one waits at a time, for one hour. The new address is then a **Confirmed address**.
_Avoid_: email update, address verification (see **Confirmation link**), delivery address (where a parcel goes)

**Login delay**:
The time during which nobody can sign in to an account, its owner included, after several wrong passwords in
a row. It grows with each wrong password and ends by itself.
_Avoid_: lockout, blocked account, suspended (a staff decision)

## Monitoring

**Alert**:
A message to the owner, by mail and in Slack, that something needs a person. Not a **Notification** (to a user, in an app).
_Avoid_: warning, alarm

**Problem**:
Errors with the same cause, counted together. It alerts once, and again only if it returns after being marked
resolved.
_Avoid_: issue (a GitHub issue), incident (the site is down), bug

**Error report**:
What an app tells the platform about an unexpected error of its own. It says nothing about the visitor.
_Avoid_: crash report, bug report, feedback

**Late job**:
A background job that has not run to its end for longer than it may. Not a **failed job**, which ran and could not do all of
its work.
_Avoid_: stuck job, dead job

**Backup**:
A copy of the whole database as it was at one moment, kept outside the server, that only the owner can open.
_Avoid_: dump, snapshot, archive

**Restore**:
Putting a backup back in the place of the database. What was written after the backup is lost.
_Avoid_: rollback (of a version of the platform), recovery

**Restore drill**:
A restore done on purpose into an empty platform, to prove that the backups can be used.
_Avoid_: test restore, simulation

**Sign of life**:
The regular call that tells the outside watcher that the errors and the jobs are being watched. Its silence is the alert.
_Avoid_: ping, health check (a question somebody asks the platform)

## Photos

**Size**:
One of the three pictures made from a photo, by how large it is shown: card, page, full. Never larger than the photo.
_Avoid_: thumbnail, variant, resolution, format

**Original**:
A photo as it was sent, with its hidden data. Kept by MarocSphere to make other **sizes** later; its address is given to nobody.
_Avoid_: full size (one of the three sizes), source, raw file

**Hidden data**:
What a phone or a camera writes in a photo besides the picture: the place, the date, the device. No **size** has any.
_Avoid_: metadata, EXIF (in what users read)
