# piggyBank

**A personal money agent for everyday life in the UK.** piggyBank watches the prices of the things you actually buy, finds the cheapest way to get around, and tells you on your phone the moment a saving is worth acting on.

> **Status:** early development. Version 1 covers **food shopping** and **buses**, on iPhone. See the [roadmap](#roadmap).

## Why

Most money apps tell you where your money went. piggyBank works on where it is about to go. It watches prices and fares continuously, the way a trading system watches a market, and nudges you before you spend, not after.

### The AI is the interface, not the engine

piggyBank is not a chatbot wrapper. A language model understands your question and decides which tools to use, but every number comes from tested, deterministic code and the app's own data:

- an exact-pence money engine, with no floating-point money anywhere
- a price history for each product, built from receipts and other sources
- deal detection that tells a genuine price drop from a "was £3" offer
- fare and basket calculators
- scheduled jobs that keep watching while the app is closed

The agent can only act through these tools, so its answers rest on data you can check, and its behaviour is covered by tests.

## Version 1

**Food**

- Photograph a receipt and the app reads the items and prices
- See your weekly food spending against a budget
- Watch your usual items and get a push notification when one genuinely drops in price

**Buses**

- Find the cheapest ticket for how you actually travel: singles, day tickets or weekly passes
- Starting with Newcastle and the North East, using open bus data

**Agent**

- Ask in plain English, for example "what's the cheapest way to do my weekly shop?"
- A short morning briefing with the best moves for the day

## How it works

```mermaid
flowchart LR
    App["iPhone app<br/>React Native + Expo"] -->|HTTPS / JSON| API["Spring Boot API"]
    API --> DB[("PostgreSQL")]
    Sources["Receipts<br/>Open bus data<br/>Store web pages"] --> API
    API --> Agent["Agent<br/>language model + tools"]
    Agent --> Engines["Money, price and fare engines"]
    API --> Jobs["Scheduled jobs<br/>price checks, alerts, briefing"]
    Jobs -->|push notification| App
```

- **Mobile app:** shows your prices, spending and alerts, and receives push notifications.
- **API:** handles accounts, receipts, prices and fares, and runs the agent.
- **Scheduled jobs:** collect prices, detect deals, send alerts and prepare the morning briefing.
- **Agent:** a language model that can only reach piggyBank's own services, through defined tools.

AI providers sit behind interfaces with offline stand-ins, so the whole test suite runs without API keys.

## Principles

- **You stay in control.** The agent looks, compares and suggests. It never pays for or books anything without your confirmation.
- **Bank connection is optional and read-only**, through a regulated Open Banking provider, and the agent never sees bank logins. Receipts and statement uploads work without it.
- **Your data is yours.** Each person's data is kept separate, and nothing is sold.
- **Data is collected responsibly.** Prices come from receipts, open data and public web pages, fetched slowly and in line with each site's robots.txt.

## Tech stack

| Layer | Choice |
|---|---|
| Mobile | React Native with Expo, TypeScript |
| Backend | Java 25, Spring Boot 4, Spring Security, Spring Data JPA |
| Database | PostgreSQL with Flyway migrations |
| AI | Language model with tool calling, behind a provider interface |
| Testing | JUnit, Mockito, AssertJ, Testcontainers |
| Delivery | Docker, GitHub Actions, cloud deployment (planned) |

## Roadmap

- [ ] **0. Foundations:** project setup, database, CI, first endpoint
- [ ] **1. Accounts:** sign-up, login, per-user data
- [ ] **2. Price watcher:** products, price history, deal detection, first push alert on iPhone
- [ ] **3. Receipts:** photo to items and prices, food spending
- [ ] **4. Buses:** open bus data and a cheapest-ticket calculator
- [ ] **5. Agent:** chat and morning briefing, grounded in tools and covered by evaluation tests
- [ ] **6. Launch:** cloud deployment and a TestFlight beta

**Later:** bills and subscriptions, eating out, things to do and trips that fit your budget and calendar, Android, and an optional bank connection.

## Repository layout (planned)

```
backend/   Spring Boot API
mobile/    React Native (Expo) app
docs/      architecture notes and decision records
```

## Getting started

Setup instructions will be added with milestone 0.

## Author

Built by **Devang Nadiyana** ([GitHub](https://github.com/devangnadiyana)).

© 2026 Devang Nadiyana. All rights reserved.
