# 0006. Web prices are read politely, and are off by default

## Decision

Shelf prices can be read from shop product pages, but only:

- from hosts on an explicit allow-list (`piggybank.web-prices.allowed-hosts`), and only over https for listings people add;
- for products someone is watching, every six hours;
- where the site's robots.txt allows it, re-read every 24 hours;
- with at least 10 seconds between requests to one site, or longer if robots.txt asks (a site asking for more than a minute is skipped);
- with a User-Agent that names piggyBank, plus a contact link set by whoever runs it.

The feature is off (`piggybank.web-prices.enabled=false`) until a shop's terms of use have been checked.

## Why

- Receipts and people's reports are the main source of prices; web pages fill gaps between shops.
- The allow-list means nobody can make the server fetch an address of their choosing.
- Being slow, honest and robots.txt-compliant keeps the load on shops negligible and the project's behaviour defensible.

## Cost

Fewer prices than aggressive scraping would collect. Before strangers use the app, legal advice on each shop's terms is needed.
