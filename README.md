# piggyBank

**A personal money agent for everyday life in the UK.** piggyBank watches the prices of the things you actually buy, finds the cheapest way to get around, and tells you on your phone the moment a saving is worth acting on.

> **Status:** the version 1 backend is in place, with tests: accounts, the price watcher with alerts, receipts, budgets, bus fares, your money page in Notion with a forward-looking outlook, the agent and the morning briefing. The iPhone app is next. See the [roadmap](#roadmap).

## Why

Most money apps tell you where your money went. piggyBank works on where it is about to go. It watches prices and fares continuously, the way a trading system watches a market, and nudges you before you spend, not after.

### The AI is the interface, not the engine

piggyBank is not a chatbot wrapper. A language model understands your question and decides which tools to use, but every number comes from tested, deterministic code and the app's own data:

- an exact-pence money engine, with no floating-point money anywhere
- a price history for each product, built from receipts and other sources
- deal detection that tells a genuine price drop from a "was £3" offer
- an outlook engine that projects your balance, payday and goals from your own money page
- fare and basket calculators
- scheduled jobs that keep watching while the app is closed

The agent can only act through these tools, so its answers rest on data you can check, and its behaviour is covered by tests.

## Version 1

**Food**

- Photograph a receipt and the app reads the items and prices
- See your weekly food spending against a budget
- Watch your usual items and get a push notification when one genuinely drops in price

**Money page and outlook**

- Keep your balances, spending, pay and bills, and savings goals on a page in Notion; piggyBank reads it and never changes it
- See how long your money lasts at your current pace, what is safe to spend until payday, and your balance for the next eight weeks
- Heads-ups: a category creeping up, a low point before payday, a goal falling behind, or money to spare
- "What if" answers: cut eating out by half, or buy something today, and see the effect
- A receipt photo and the same spend logged in Notion are counted once

**Buses**

- Find the cheapest ticket for how you actually travel: singles, returns, day tickets or weekly passes
- Starting with your own fares; importing every operator's fares from open bus data comes next

**Agent**

- Ask in plain English, for example "how long will my money last?" or "what's the cheapest way to do my weekly shop?"
- A short morning briefing with the best moves for the day

## How it works

```mermaid
flowchart LR
    App["iPhone app<br/>React Native + Expo"] -->|HTTPS / JSON| API["Spring Boot API"]
    API --> DB[("PostgreSQL")]
    Sources["Receipts<br/>Price reports<br/>Store web pages"] --> API
    Notion["Your Notion money page<br/>balances, spending, bills, goals"] -->|read every 15 min| API
    API --> Agent["Agent<br/>language model + tools"]
    Agent --> Engines["Money, outlook, price and fare engines"]
    API --> Jobs["Scheduled jobs<br/>price checks, alerts, briefing"]
    Jobs -->|push notification| App
```

- **Prices:** every price from a receipt, a person or a shop page is added to a shared history. The deal detector compares each new price with the median of the last 90 days at the same shop: 10% or more below is a genuine drop. A shop's "was" price higher than anything seen recently is flagged as inflated.
- **Money page:** your Notion page has four tables: Accounts, Spending, Pay and bills, and Savings goals. piggyBank copies them into its own database every 15 minutes (or when asked), so answers are fast and still work if Notion is down. A row it cannot use, such as a spend with no amount, is skipped and named so you can fix it.
- **Outlook:** your everyday rate is the average of the last 28 days, leaving bills out because they are planned from Pay and bills. The balance is projected day by day for eight weeks with every bill and payday on its date. Safe to spend is your money minus the bills due before payday minus a cushion (£50 by default). A receipt matching a logged spend (same amount, at most a day apart) counts once.
- **Alerts:** a genuine drop, or a price at your target, creates an alert in the same database transaction. A job pushes waiting alerts to your phone every 30 seconds and retries failures (a transactional outbox), with a cool-down so you hear about a product once, not every hour.
- **Agent:** a tool-calling loop. The model asks for tools such as `get_money_outlook`, `what_if`, `get_spending_summary` or `cheapest_bus_ticket`, piggyBank runs them for the logged-in person only, and the model explains the results. Every tool only reads; none can pay, book or change anything.
- **Offline mode:** every outside service sits behind an interface with an offline stand-in (a sample receipt reader, a scripted agent, push notifications to the log, a sample money page), so the app and the whole test suite run with no keys and no cost.

## Principles

- **You stay in control.** The agent looks, compares and suggests. It never pays for or books anything without your confirmation.
- **Bank connection is optional and read-only**, through a regulated Open Banking provider, and the agent never sees bank logins. Receipts work without it.
- **Your data is yours.** Each person's data is kept separate, and nothing is sold.
- **Data is collected responsibly.** Prices come from receipts, people's reports and public web pages, fetched slowly, only from allowed sites, and in line with each site's robots.txt.

## Tech stack

| Layer | Choice |
|---|---|
| Mobile | React Native with Expo, TypeScript |
| Backend | Java 25, Spring Boot 4, Spring Security (JWT), Spring Data JPA |
| Database | PostgreSQL with Flyway migrations |
| AI | Language model with tool calling, behind a provider interface |
| Testing | JUnit, AssertJ, Testcontainers, a tiny local HTTP server standing in for outside services |
| Delivery | Docker, GitHub Actions, cloud deployment (planned) |

## Getting started

You need **Java 25** and **Docker**.

```bash
cd backend
docker compose up -d          # a local PostgreSQL
./mvnw spring-boot:run        # the API on http://localhost:8080 (on Windows: mvnw.cmd spring-boot:run)
```

It starts offline: no keys needed, nothing costs money. Try it:

```bash
# Sign up, and keep the token that comes back
curl -s localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"me@example.com","password":"a long password","displayName":"Me"}'
TOKEN=...   # paste the token

# Upload a receipt (offline, any image is read as a sample Tesco shop)
curl -s localhost:8080/api/receipts -H "Authorization: Bearer $TOKEN" -F image=@receipt.jpg

# Ask the agent
curl -s localhost:8080/api/agent/chat -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"message":"How much budget have I got left?"}'
```

Settings can go in a `.env` file in `backend` instead of the terminal: copy `.env.example` to `.env` and fill in what you need.

### Connect your Notion money page

piggyBank only reads the page. It never adds, changes or deletes anything in Notion.

1. In Notion, make a page for your money with these four tables on it. Names are matched loosely, so "Pay & bills" works too.

   | Table | Columns piggyBank reads |
   |---|---|
   | Accounts | the name, Type (Current, Savings, Credit card or Cash), Balance |
   | Spending | the name, Amount, Date, Category |
   | Pay and bills | the name, Amount, In or out, Every (Week, 2 weeks, 4 weeks, Month or Year), Next date |
   | Savings goals | the name, Target, Saved, By |

2. Create an internal connection in Notion's [developer portal](https://www.notion.so/developers/connections): **Internal connections** → **Create a new connection**, named piggyBank. Give it **Read content** only. Copy its API token from the **Configuration** tab.
3. Give it the page: open the page, then **•••** → **Connections** → piggyBank. It can see that page and what is inside it, and nothing else.
4. In `backend/.env` set `NOTION_TOKEN` to the API token, `NOTION_PAGE` to the page's link, and `PIGGYBANK_FINANCE_OWNER` to the email you sign up to piggyBank with. `.env` never leaves your computer.
5. Start the app and sign up with that email.
6. piggyBank reads the page every 15 minutes, or now with `POST /api/money/sync`. Then ask `GET /api/money/outlook`, or ask the agent "How long will my money last?".

Offline, without a Notion token, the owner sees a made-up sample page instead, so all of this can be tried with no setup.

Run the tests (Docker must be running; Testcontainers starts a throwaway PostgreSQL):

```bash
./mvnw verify
```

### Configuration

Settings come from environment variables; see `backend/.env.example`.

| Variable | What it does |
|---|---|
| `PIGGYBANK_OFFLINE` | `true` (default) uses the stand-ins; `false` uses Anthropic and Expo |
| `PIGGYBANK_JWT_SECRET` | Signs login tokens; at least 32 characters. Required on a server |
| `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL` | The language model for receipts, the agent and the briefing |
| `PIGGYBANK_AI_CALLS_PER_DAY` | Daily cap on paid AI calls (default 300) |
| `NOTION_TOKEN`, `NOTION_PAGE` | Your Notion connection's API token and your money page's link |
| `PIGGYBANK_FINANCE_OWNER` | The email of the one account the money page belongs to |
| `PIGGYBANK_CUSHION` | Money the outlook never plans to spend (default 50.00) |
| `PIGGYBANK_WEB_PRICES_USER_AGENT` | How piggyBank names itself to shop websites; add a contact link of your own (default `piggyBank/0.1`) |
| `EXPO_ACCESS_TOKEN` | Optional, for Expo push notifications |
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | A hosted PostgreSQL |

## API

Everything except sign-up, login and the health check needs `Authorization: Bearer <token>`. Amounts are strings in pounds, such as `"1.45"`. Errors are RFC 9457 problem details.

| Method and path | What it does |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | Sign up or log in; both return a token |
| `GET /api/me`, `PUT /api/me/budget`, `PUT /api/me/briefing` | Your account, weekly food budget and briefing switch |
| `POST /api/devices` | Register a phone's Expo push token |
| `POST /api/receipts` | Upload a receipt photo (multipart, part `image`) |
| `GET /api/receipts`, `GET` / `DELETE /api/receipts/{id}` | Your receipts |
| `GET /api/spending/week?date=` | The week's spending against your budget |
| `POST` / `GET /api/expenses`, `DELETE /api/expenses/{id}` | Spending typed in by hand |
| `POST /api/prices` | Report a price you saw on a shelf |
| `GET /api/products?query=`, `GET /api/products/{id}/prices` | Search products and see their price history |
| `POST` / `GET /api/watchlist`, `DELETE /api/watchlist/{id}` | Products you want alerts for |
| `GET /api/alerts` | Your alerts, newest first |
| `POST` / `GET /api/transport/fares`, `DELETE /api/transport/fares/{id}` | Your bus fares |
| `PUT` / `GET /api/transport/plan`, `GET /api/transport/cheapest` | Your usual week of trips, and the cheapest way to pay |
| `POST /api/money/sync`, `GET /api/money/sync` | Read the money page now; see how the last read went |
| `GET /api/money/outlook` | Balances, weekly rate, safe to spend, eight-week projection, goals, heads-ups |
| `GET /api/money/time-to-spend?amount=` | How long an amount lasts at your usual pace |
| `GET /api/money/what-if?cut=&percent=` or `?spend=` | The effect of cutting a category or a one-off spend |
| `POST /api/agent/chat` | Ask the agent; send `conversationId` back to continue |
| `GET /api/briefing` | Today's briefing |

## Roadmap

- [x] **0. Foundations:** project setup, database migrations, CI
- [x] **1. Accounts:** sign-up, login, per-user data
- [x] **2. Price watcher:** price history, deal detection, alerts, push notifications (backend)
- [x] **3. Receipts:** photo to items and prices, food spending and budget
- [x] **4. Buses:** fares and a cheapest-ticket calculator
- [x] **5. Agent:** tool-calling chat and morning briefing, with tests
- [x] **5b. Money page:** balances, spending, bills and goals from Notion; outlook, what-ifs and heads-ups
- [ ] **6. iPhone app:** React Native screens for all of the above, push notifications on a real phone
- [ ] **7. Launch:** cloud deployment and a TestFlight beta

**Next:** connecting Notion per person with Notion's sign-in, importing operators' fares from the Bus Open Data Service, smarter product matching between receipts, evaluation tests against the real model, then bills and subscriptions, eating out, things to do and trips that fit your budget and calendar, Android, and an optional bank connection.

## Repository layout

```
backend/   Spring Boot API (this is where the code is today)
docs/      decision records: why the main choices were made
mobile/    React Native (Expo) app (next)
```

## Decisions

Short notes on the main design choices live in [docs/decisions](docs/decisions).

## Author

Built by **Devang Nadiyana** ([GitHub](https://github.com/devangnadiyana)).

© 2026 Devang Nadiyana. All rights reserved.
