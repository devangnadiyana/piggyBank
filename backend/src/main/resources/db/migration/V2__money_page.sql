-- piggyBank's copy of each person's money page (their Notion tables). Each read of the page
-- replaces the person's rows, so a row changed or deleted in Notion changes here too.
-- source_id is the row's id in Notion, so the same row is never stored twice.

create table finance_accounts (
    id             uuid primary key,
    account_id     uuid         not null references accounts (id) on delete cascade,
    source_id      varchar(100) not null,
    name           varchar(200) not null,
    kind           varchar(20)  not null,
    balance_pence  bigint       not null,   -- for a credit card, the amount owed
    updated_at     timestamptz  not null,   -- when the balance was last changed in Notion
    unique (account_id, source_id)
);

create table finance_spends (
    id            uuid primary key,
    account_id    uuid         not null references accounts (id) on delete cascade,
    source_id     varchar(100) not null,
    description   varchar(500) not null,
    amount_pence  bigint       not null,    -- negative for a refund
    spent_on      date         not null,
    category      varchar(100) not null,
    unique (account_id, source_id)
);

create index finance_spends_by_day on finance_spends (account_id, spent_on);

create table finance_regulars (
    id            uuid primary key,
    account_id    uuid         not null references accounts (id) on delete cascade,
    source_id     varchar(100) not null,
    name          varchar(200) not null,
    amount_pence  bigint       not null check (amount_pence >= 0),
    direction     varchar(3)   not null,
    every         varchar(20)  not null,
    next_on       date         not null,
    unique (account_id, source_id)
);

create table finance_goals (
    id            uuid primary key,
    account_id    uuid         not null references accounts (id) on delete cascade,
    source_id     varchar(100) not null,
    name          varchar(200) not null,
    target_pence  bigint       not null check (target_pence > 0),
    saved_pence   bigint       not null,
    due_on        date,
    unique (account_id, source_id)
);

-- How the last read of each person's money page went.
create table finance_syncs (
    account_id  uuid primary key references accounts (id) on delete cascade,
    source      varchar(20) not null,
    synced_at   timestamptz,
    rows_read   integer     not null default 0,
    warnings    text        not null default '',
    problem     varchar(500)
);
