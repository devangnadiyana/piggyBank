# 0007. Logins are stateless signed tokens

## Decision

Logging in returns a JSON Web Token signed with HMAC-SHA256 (a secret from `PIGGYBANK_JWT_SECRET`, at least 32 bytes), valid for 7 days. The phone sends it as `Authorization: Bearer <token>`. Spring Security's resource server checks the signature and expiry on every request; the account id inside the token decides whose data is read.

Passwords are stored only as BCrypt hashes.

## Why

- A phone app has no cookies to protect, so there is no session to store and no CSRF to defend against.
- Any number of servers can check a token without sharing a session store.
- Using Spring Security's own resource server, rather than hand-written token checks, means the parts that are easy to get wrong are written and tested by others.

## Cost

A token cannot be withdrawn before it expires. Short-lived tokens with refresh tokens come before a public launch.
