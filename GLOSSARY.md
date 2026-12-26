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

**Held mail**:
A **Mail** that a test environment keeps instead of sending, because its recipient is not on the list of
people who may receive one.
_Avoid_: blocked mail, failed mail
