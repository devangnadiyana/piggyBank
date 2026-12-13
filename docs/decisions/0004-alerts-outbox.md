# 0004. Alerts go through a transactional outbox

## Decision

When a price is recorded and it is a genuine drop (or reaches a watcher's target), an `alerts` row is written **in the same database transaction**, with `sent_at` empty. A scheduled job (`AlertDispatcher`, every 30 seconds) pushes unsent alerts to the person's phones, marks them sent, and retries failures up to five times.

## Why

- Sending the push inside the request would tie the price report to a third-party service: if Expo is slow or down, reporting a price would fail too.
- Writing the alert in the same transaction as the price means there is never a recorded drop without an alert, or an alert for a price that was rolled back.
- Unsent alerts survive a restart, because they are rows, not messages in memory.
- A cool-down (3 days per product and person) and a freshness rule (prices older than 48 hours never alert) stop repeat and stale notifications.

## Cost

A push can arrive up to 30 seconds after the price. For shopping that is fine.
