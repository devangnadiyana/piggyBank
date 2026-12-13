# 0001. Money is a whole number of pence

## Decision

Every amount is a `Money` value holding a `long` number of pence, stored in PostgreSQL as `bigint`. Amounts travel in JSON as strings in pounds, such as `"1.45"`.

## Why

- `double` cannot hold 0.10 exactly, so sums drift (0.1 + 0.2 is 0.30000000000000004). A budget app that is a penny out loses trust.
- Pence are exact, fast to add and compare, and impossible to mix up with pounds because `Money` is its own type, not a bare number.
- Parsing refuses more than two decimal places instead of rounding silently, so "1.455" is an error, not a guess.
- Strings in JSON keep JavaScript on the phone from turning amounts back into floating-point numbers.

## Cost

Percentages and medians need care: the one place money is multiplied by a fraction rounds explicitly, with banker's rounding (`HALF_EVEN`), and that rounding is tested.
