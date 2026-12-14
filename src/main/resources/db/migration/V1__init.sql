create table account (
    id                uuid primary key,
    platform          text not null,
    external_id       text not null,
    display_name      text not null,
    access_token_enc  text not null,
    refresh_token_enc text,
    expires_at        timestamptz,
    updated_at        timestamptz not null default now(),
    unique (platform, external_id)
);

create table oauth_state (
    state      text primary key,
    platform   text not null,
    expires_at timestamptz not null
);

create table post (
    id              uuid primary key,
    account_id      uuid not null references account (id) on delete cascade,
    idempotency_key text unique,
    status          text not null,
    title           text,
    caption         text,
    external_id     text,
    error           text,
    created_at      timestamptz not null default now(),
    updated_at      timestamptz not null default now()
);
