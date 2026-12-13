# 0002. The AI is the interface, not the engine

## Decision

The language model never works out a number. It reads the question, chooses from a fixed set of tools (`get_spending_summary`, `get_watchlist_deals`, `get_price_history`, `cheapest_bus_ticket`, `search_products`), and explains what the tools return. The tools are ordinary tested Java.

## Why

- Models are good at language and poor at arithmetic. Totals, medians and fares computed by code are right every time and can be unit tested.
- Every tool only reads, and only the logged-in person's data: the account comes from the login token, never from the model. The agent cannot pay, book or change anything, so a confused or manipulated model can do no harm beyond a bad sentence.
- The loop stops after five rounds of tool use, and a daily cap limits paid calls, so cost is bounded.
- The model sits behind an `LlmClient` interface, so it can be swapped for another provider or a stand-in (see 0005).

## Cost

Questions outside the tools get "I can't answer that yet" rather than a guess. New abilities mean new tools, which is deliberate.
