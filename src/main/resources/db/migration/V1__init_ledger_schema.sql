-- ---------------------------------------------------------------------------
-- V1: accounts, the double-entry journal and the transactional outbox.
-- Money is stored as *minor units* (bigint) plus an ISO-4217 currency code.
--
-- Every column that is used for isolation or ordering is indexed. Uniqueness
-- is enforced by the database, never only by application code.
-- ---------------------------------------------------------------------------

create table account (
    id              uuid          not null,
    tenant_id       varchar(64)   not null,
    owner_reference varchar(128)  not null,
    currency        varchar(3)    not null,
    balance_minor   bigint        not null,
    status          varchar(16)   not null,
    version         bigint        not null,
    created_at      timestamp(6) with time zone not null,
    updated_at      timestamp(6) with time zone not null,
    constraint pk_account primary key (id),
    constraint ck_account_balance_non_negative check (balance_minor >= 0),
    constraint ck_account_currency_len check (char_length(currency) = 3)
);

create index ix_account_tenant_created on account (tenant_id, created_at desc);
create index ix_account_tenant_status on account (tenant_id, status);

create table ledger_transaction (
    id                 uuid          not null,
    tenant_id          varchar(64)   not null,
    type               varchar(16)   not null,
    source_account_id  uuid,
    target_account_id  uuid,
    amount_minor       bigint        not null,
    currency           varchar(3)    not null,
    idempotency_key    varchar(128)  not null,
    request_fingerprint varchar(64)  not null,
    description        varchar(255),
    occurred_at        timestamp(6) with time zone not null,
    constraint pk_ledger_transaction primary key (id),
    -- The single source of truth for "this movement happened exactly once".
    constraint ux_ledger_transaction_idempotency unique (tenant_id, idempotency_key),
    constraint ck_ledger_transaction_amount_positive check (amount_minor > 0),
    constraint ck_ledger_transaction_shape check (
        (type = 'DEPOSIT'    and source_account_id is null and target_account_id is not null) or
        (type = 'WITHDRAWAL' and source_account_id is not null and target_account_id is null) or
        (type = 'TRANSFER'   and source_account_id is not null and target_account_id is not null
                             and source_account_id <> target_account_id)
    )
);

create index ix_ledger_transaction_tenant_occurred on ledger_transaction (tenant_id, occurred_at desc);

create table ledger_entry (
    id             uuid          not null,
    tenant_id      varchar(64)   not null,
    transaction_id uuid          not null,
    account_id     uuid          not null,
    direction      varchar(8)    not null,
    amount_minor   bigint        not null,
    currency       varchar(3)    not null,
    occurred_at    timestamp(6) with time zone not null,
    constraint pk_ledger_entry primary key (id),
    constraint fk_ledger_entry_transaction foreign key (transaction_id) references ledger_transaction (id),
    constraint fk_ledger_entry_account foreign key (account_id) references account (id),
    constraint ck_ledger_entry_amount_positive check (amount_minor > 0),
    constraint ck_ledger_entry_direction check (direction in ('DEBIT', 'CREDIT'))
);

create index ix_ledger_entry_account_occurred on ledger_entry (tenant_id, account_id, occurred_at desc);
create index ix_ledger_entry_transaction on ledger_entry (transaction_id);

create table outbox_event (
    id             uuid          not null,
    tenant_id      varchar(64)   not null,
    aggregate_type varchar(32)   not null,
    aggregate_id   uuid          not null,
    event_type     varchar(64)   not null,
    payload        text          not null,
    occurred_at    timestamp(6) with time zone not null,
    published_at   timestamp(6) with time zone,
    attempts       integer       not null,
    constraint pk_outbox_event primary key (id)
);

create index ix_outbox_event_unpublished on outbox_event (published_at, occurred_at);
