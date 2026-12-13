-- The whole version 1 database. Flyway runs this file once, in a transaction, and records that it
-- has. Later changes go in new files (V2__..., V3__...): a file that has run is never edited,
-- because every database that already ran it would disagree with the new text.
--
-- Money is always a bigint of pence (see Money.java). Times are timestamptz, an instant in UTC.

create table accounts (
    id                        uuid primary key,
    email                     varchar(320) not null unique,
    password_hash             varchar(200) not null,
    display_name              varchar(80)  not null,
    weekly_food_budget_pence  bigint check (weekly_food_budget_pence >= 0),
    briefing_enabled          boolean      not null default true,
    created_at                timestamptz  not null
);

-- The phones that should receive push notifications for an account.
create table device_tokens (
    id          uuid primary key,
    account_id  uuid         not null references accounts (id) on delete cascade,
    token       varchar(255) not null unique,
    created_at  timestamptz  not null
);
create index device_tokens_account on device_tokens (account_id);

-- One row per product, shared by everybody. normalised_name stops "Semi Skimmed Milk" and
-- "semi  skimmed milk" becoming two products.
create table products (
    id               uuid primary key,
    name             varchar(200) not null,
    normalised_name  varchar(200) not null unique,
    created_at       timestamptz  not null
);

-- Every price anyone has seen, from any source. This table is the price history the deal
-- detector reads, so it is never updated, only added to.
create table price_observations (
    id               uuid primary key,
    product_id       uuid        not null references products (id) on delete cascade,
    store            varchar(30) not null,
    price_pence      bigint      not null check (price_pence >= 0),
    was_price_pence  bigint      check (was_price_pence >= 0),
    source           varchar(20) not null,
    observed_at      timestamptz not null,
    reported_by      uuid        references accounts (id) on delete set null
);
create index price_observations_history on price_observations (product_id, store, observed_at desc);

-- Where the web price reader may look up a product's shelf price.
create table store_listings (
    id          uuid primary key,
    product_id  uuid          not null references products (id) on delete cascade,
    store       varchar(30)   not null,
    url         varchar(2000) not null,
    unique (product_id, store)
);

create table watch_items (
    id                  uuid primary key,
    account_id          uuid        not null references accounts (id) on delete cascade,
    product_id          uuid        not null references products (id) on delete cascade,
    target_price_pence  bigint      check (target_price_pence >= 0),
    created_at          timestamptz not null,
    unique (account_id, product_id)
);
create index watch_items_product on watch_items (product_id);

-- Messages for a person. sent_at stays empty until the push has gone, so a push that fails is
-- retried on the next round (the "outbox" pattern).
create table alerts (
    id          uuid primary key,
    account_id  uuid         not null references accounts (id) on delete cascade,
    product_id  uuid         references products (id) on delete cascade,
    kind        varchar(30)  not null,
    title       varchar(120) not null,
    body        varchar(1000) not null,
    created_at  timestamptz  not null,
    sent_at     timestamptz,
    attempts    integer      not null default 0
);
create index alerts_account_time on alerts (account_id, created_at desc);
create index alerts_pending on alerts (created_at) where sent_at is null;

create table receipts (
    id                 uuid primary key,
    account_id         uuid         not null references accounts (id) on delete cascade,
    store              varchar(30)  not null,
    store_name         varchar(120) not null,
    purchased_on       date         not null,
    total_pence        bigint       not null,
    lines_match_total  boolean      not null,
    created_at         timestamptz  not null
);
create index receipts_account_date on receipts (account_id, purchased_on);

create table receipt_lines (
    id                uuid primary key,
    receipt_id        uuid         not null references receipts (id) on delete cascade,
    line_number       integer      not null,
    description       varchar(200) not null,
    product_id        uuid         references products (id) on delete set null,
    quantity          integer      not null check (quantity > 0),
    unit_price_pence  bigint       not null,
    line_total_pence  bigint       not null
);
create index receipt_lines_receipt on receipt_lines (receipt_id);

-- Spending typed in by hand: a coffee, a bus fare paid in cash.
create table expenses (
    id            uuid primary key,
    account_id    uuid         not null references accounts (id) on delete cascade,
    category      varchar(20)  not null,
    description   varchar(200) not null,
    amount_pence  bigint       not null check (amount_pence >= 0),
    spent_on      date         not null,
    created_at    timestamptz  not null
);
create index expenses_account_date on expenses (account_id, spent_on);

-- The bus tickets a person can buy, with today's prices.
create table fare_products (
    id           uuid primary key,
    account_id   uuid         not null references accounts (id) on delete cascade,
    operator     varchar(80)  not null,
    name         varchar(120) not null,
    kind         varchar(20)  not null,
    price_pence  bigint       not null check (price_pence >= 0),
    created_at   timestamptz  not null
);
create index fare_products_account on fare_products (account_id);

-- How many bus trips a person makes on each day of a usual week.
create table travel_plans (
    account_id       uuid primary key references accounts (id) on delete cascade,
    trips_monday     integer not null default 0 check (trips_monday between 0 and 20),
    trips_tuesday    integer not null default 0 check (trips_tuesday between 0 and 20),
    trips_wednesday  integer not null default 0 check (trips_wednesday between 0 and 20),
    trips_thursday   integer not null default 0 check (trips_thursday between 0 and 20),
    trips_friday     integer not null default 0 check (trips_friday between 0 and 20),
    trips_saturday   integer not null default 0 check (trips_saturday between 0 and 20),
    trips_sunday     integer not null default 0 check (trips_sunday between 0 and 20)
);

-- The words of each chat with the agent. Tool calls happen inside one turn and are not stored.
create table agent_messages (
    id               uuid primary key,
    account_id       uuid          not null references accounts (id) on delete cascade,
    conversation_id  uuid          not null,
    role             varchar(10)   not null,
    text             varchar(8000) not null,
    created_at       timestamptz   not null
);
create index agent_messages_conversation on agent_messages (conversation_id, created_at);
