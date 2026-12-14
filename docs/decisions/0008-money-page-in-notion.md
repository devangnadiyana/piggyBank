# 0008. The money page lives in Notion, and piggyBank only reads it

## Decision

A person's money picture (balances, every spend, pay and regular bills, savings goals) lives on a page in their own Notion, in four tables: Accounts, Spending, Pay and bills, and Savings goals. piggyBank reads the page through a Notion internal connection and copies it into its own database every 15 minutes, or when asked. It never changes the page: the connection only needs Notion's Read content capability, and piggyBank has no code that writes to Notion.

In this version one person's page is connected, named in the settings by their piggyBank email. The token is a setting too, never stored in the database or the code.

## Why

- A bank connection is the obvious source, but it means trusting an app with bank access. Notion is a place the person already plans in, can edit from their phone, and fully controls.
- Reading only keeps the risk small: a bug in piggyBank cannot change anyone's money records.
- A local copy makes every answer fast, keeps working when Notion is slow or down, and keeps piggyBank well inside Notion's rate limit (about three requests a second).
- Each sync replaces the whole copy. The page is small, so this is cheap, and an edit or deletion in Notion always reaches piggyBank with no bookkeeping.
- Rows that cannot be used (no amount, an unknown frequency) are skipped and named, so one typo never stops the rest from being read.
- Notion's API version is pinned (`2026-03-11`), so a change on Notion's side cannot quietly change what piggyBank reads.

## Cost

Balances are only as fresh as the last time the person updated them, so the outlook warns when a balance is over a week old. One person per server for now; connecting each person's own Notion needs Notion's OAuth sign-in, which is next.
