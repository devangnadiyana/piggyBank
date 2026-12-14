# 0009. Each spend is counted once, wherever it came from

## Decision

Spending reaches piggyBank three ways: logged on the money page, photographed as a receipt, or typed into the app. One ledger (`SpendingLedger`) combines them:

- every spend logged on the money page counts;
- a receipt or an app spend counts too, unless it matches a logged spend: the same amount to the penny, at most one day apart;
- each logged spend matches at most one receipt or app spend, and the closest dates pair up first.

The weekly spending summary, the outlook and the agent all read from this one ledger.

## Why

- People will log a shop in Notion and also photograph the receipt. Counting both would double their spending and make every projection wrong.
- The amount to the penny is a strong signal: two different spends of exactly £23.47 within a day are rare. One day either side covers a shop logged the next morning.
- Matching rather than choosing one source means a receipt still adds its item-level prices to the price history, while its total is counted only once.

## Cost

Two genuinely different spends of the same amount a day apart, one logged and one only photographed, would be counted once. That is rare, and showing which spends were matched in the app is a planned refinement.
