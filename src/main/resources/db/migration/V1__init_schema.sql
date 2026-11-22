-- Схема БД туроператора «Тут-И-Там» (PostgreSQL)
-- Применяется Flyway при запуске с профилем docker/production.

create table if not exists contracts (
    uuid varchar(36) primary key,
    num_hash varchar(100) not null unique
);

create table if not exists member_list (
    uuid varchar(36) primary key,
    contracts_uuid varchar(36) not null references contracts (uuid) on delete cascade,
    tourists_uuid varchar(36) not null
);

create table if not exists tourists (
    uuid varchar(36) primary key,
    fio varchar(100) not null,
    birthdate timestamp with time zone,
    phone_num varchar(11),
    email varchar(100),
    created_at timestamp with time zone,
    social_id varchar(100) unique,
    medical_type integer
);

create table if not exists guides (
    uuid varchar(36) primary key,
    fio varchar(100) not null,
    password_hash varchar(100) not null,
    phone_num varchar(11),
    email varchar(100) not null unique,
    social_id varchar(100) unique
);

create table if not exists manager (
    uuid varchar(36) primary key,
    fio varchar(100) not null,
    password_hash varchar(100) not null,
    phone_num varchar(11),
    email varchar(100) not null unique
);

create table if not exists tours (
    uuid varchar(36) primary key,
    name varchar(100) not null,
    description varchar(255),
    is_active boolean,
    direction varchar(100),
    price numeric(12, 2),
    start_date timestamp with time zone,
    finish_date timestamp with time zone,
    capacity integer
);

create table if not exists groups (
    uuid varchar(36) primary key,
    name varchar(100) not null,
    creation_datetime timestamp with time zone,
    manager_uuid varchar(36),
    guides_uuid varchar(36),
    tours_uuid varchar(36)
);

create table if not exists tourists_groups (
    uuid varchar(36) primary key,
    tourists_uuid varchar(36) not null,
    groups_uuid varchar(36) not null,
    number_of_participants integer
);

create table if not exists events (
    uuid varchar(36) primary key,
    name varchar(100) not null,
    datetime timestamp with time zone,
    duration integer,
    type integer
);

create table if not exists tour_journal (
    uuid varchar(36) primary key,
    tours_uuid varchar(36) not null,
    events_uuid varchar(36) not null,
    status integer,
    start_date timestamp with time zone,
    finish_date timestamp with time zone,
    reminder_sent boolean
);

create table if not exists feedback (
    uuid varchar(36) primary key,
    text varchar(255),
    rating integer,
    tourists_uuid varchar(36) not null,
    tours_uuid varchar(36) not null,
    submitted_at timestamp with time zone
);

create table if not exists support_tickets (
    uuid varchar(36) primary key,
    tourists_uuid varchar(36) not null,
    groups_uuid varchar(36),
    tours_uuid varchar(36),
    manager_uuid varchar(36),
    message varchar(1000) not null,
    status varchar(20) not null,
    created_at timestamp with time zone not null,
    resolved_at timestamp with time zone
);

create index if not exists idx_tourists_groups_group on tourists_groups (groups_uuid);
create index if not exists idx_tourists_groups_tourist on tourists_groups (tourists_uuid);
create index if not exists idx_journal_tour on tour_journal (tours_uuid);
create index if not exists idx_journal_start on tour_journal (start_date);
create index if not exists idx_groups_tour on groups (tours_uuid);
create index if not exists idx_groups_guide on groups (guides_uuid);
create index if not exists idx_feedback_tour on feedback (tours_uuid);
create index if not exists idx_member_list_contract on member_list (contracts_uuid);
create index if not exists idx_support_status on support_tickets (status);
