# 0010. The outlook is calculated by plain rules, and the AI only explains it

## Decision

`OutlookCalculator` works out where the money is heading with a few explicit rules:

- **Money to spend** is current accounts and cash, minus what is owed on cards. Savings are kept apart.
- **Everyday rate** is the average of the last 28 days of spending (fewer days if the log is newer), compared with the 28 days before. Bills are left out, because they are planned from Pay and bills.
- **Safe to spend** until the day before the next pay is money to spend, minus the bills due before then, minus a cushion (£50 by default). With no pay set up, the period is the next four weeks.
- **Projection:** the balance day by day for eight weeks: the everyday rate taken off each day, and each bill and payment on its date.
- Pay due today is taken to be in the balance already, and a bill due today to be still to come. Both choices err towards less money, never more.
- **Goals** need what remains divided by the weeks left (rounded up), compared with what is left over in an average week.
- **Heads-ups** are fixed rules: money running out, a low point before payday, spending faster than is safe, a goal falling behind, a category up 20% and at least £5 a week, a balance not updated for a week, or money to spare.

What-ifs (cut a category, or a one-off spend) run the same rules on changed inputs. The agent's tools (`get_money_outlook`, `get_ways_to_cut_back`, `time_to_spend`, `what_if`) return these results as plain sentences, and the agent only puts them into words.

## Why

- Projections are where a chatbot is most tempted to make numbers up. Here every figure comes from code with unit tests that pin each rule to hand-checkable numbers.
- Simple averages and calendar rules are easy to explain to the person ("based on the last 4 weeks") and easy to trust. A forecasting model can come later, with these rules as the baseline it has to beat.
- Erring towards less money means the outlook may be cautious, but it never encourages spending money that is not there.

## Cost

An average hides spiky spending (a big shop once a month), and the outlook knows nothing about one-off income or costs that are not on the page. Both are good next refinements.
