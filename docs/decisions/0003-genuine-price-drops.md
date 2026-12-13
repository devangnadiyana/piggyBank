# 0003. A genuine drop is measured against the median, not the "was" price

## Decision

A new price is compared with the **median** of the same product's prices at the **same shop** over the **last 90 days**, using only prices seen before it. With at least 3 earlier prices, 10% or more below the median is a `GENUINE_DROP`. A shop's "was" price above anything seen in that window is flagged as inflated.

## Why

- Shops can raise a price for a short time and then "cut" it back. The median ignores a short spike, so a fake offer does not look like a deal.
- Comparing across shops would call Aldi's everyday price a "drop" against Waitrose; comparing within one shop asks the useful question: is this cheaper than this shop usually is?
- Under three prices there is no "usual" yet, and the verdict says so (`NOT_ENOUGH_HISTORY`) rather than guessing.
- The window, minimum and threshold are settings (`piggybank.deals.*`), so they can be tuned with real data.

## Cost

A new product needs a few prices before it can alert, and a slow drift downwards is never "10% below". A target price on the watchlist covers both cases: it alerts whenever the price reaches what the person set, with or without history.
