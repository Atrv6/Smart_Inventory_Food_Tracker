-- SmartPantry schema v1 (PostgreSQL 15+)

create table users (
    id                   uuid primary key default gen_random_uuid(),
    name                 varchar(60)  not null,
    email                varchar(254) not null,
    password_hash        varchar(100) not null,
    daily_calorie_goal   integer      not null default 2000 check (daily_calorie_goal between 500 and 10000),
    daily_water_goal_ml  integer      not null default 2000 check (daily_water_goal_ml between 0 and 10000),
    expiry_warning_days  integer      not null default 3 check (expiry_warning_days between 1 and 30),
    active_household_id  uuid,
    created_at           timestamptz  not null default now(),
    updated_at           timestamptz  not null default now()
);
create unique index ux_users_email on users (lower(email));

create table households (
    id                 uuid primary key default gen_random_uuid(),
    name               varchar(60)  not null,
    description        varchar(240),
    invite_code        varchar(12)  not null unique,
    members_can_delete boolean      not null default true,
    created_at         timestamptz  not null default now(),
    updated_at         timestamptz  not null default now()
);

alter table users
    add constraint fk_users_active_household
        foreign key (active_household_id) references households (id) on delete set null;

create table household_members (
    household_id uuid        not null references households (id) on delete cascade,
    user_id      uuid        not null references users (id) on delete cascade,
    role         varchar(10) not null check (role in ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at    timestamptz not null default now(),
    primary key (household_id, user_id)
);
create index ix_household_members_user on household_members (user_id);

create table pantry_items (
    id                  uuid primary key default gen_random_uuid(),
    household_id        uuid          not null references households (id) on delete cascade,
    name                varchar(100)  not null,
    quantity            numeric(10, 2) not null check (quantity >= 0),
    unit                varchar(10)   not null,
    category            varchar(20)   not null,
    location            varchar(20)   not null,
    expiry_date         date          not null,
    low_stock_threshold numeric(10, 2) check (low_stock_threshold >= 0),
    notes               varchar(500),
    added_by            uuid references users (id) on delete set null,
    updated_by          uuid references users (id) on delete set null,
    created_at          timestamptz   not null default now(),
    updated_at          timestamptz   not null default now(),
    version             bigint        not null default 0
);
create index ix_pantry_household_expiry on pantry_items (household_id, expiry_date);

create table shopping_items (
    id           uuid primary key default gen_random_uuid(),
    household_id uuid          not null references households (id) on delete cascade,
    name         varchar(100)  not null,
    quantity     numeric(10, 2) not null default 1 check (quantity > 0),
    unit         varchar(10)   not null,
    category     varchar(20)   not null,
    priority     varchar(10)   not null default 'MEDIUM',
    purchased    boolean       not null default false,
    purchased_at timestamptz,
    notes        varchar(200),
    added_by     uuid references users (id) on delete set null,
    created_at   timestamptz   not null default now(),
    updated_at   timestamptz   not null default now()
);
create index ix_shopping_household on shopping_items (household_id);

create table waste_logs (
    id              uuid primary key default gen_random_uuid(),
    household_id    uuid          not null references households (id) on delete cascade,
    user_id         uuid references users (id) on delete set null,
    name            varchar(100)  not null,
    category        varchar(20)   not null,
    quantity        numeric(10, 2) not null check (quantity >= 0),
    unit            varchar(10)   not null,
    reason          varchar(20)   not null,
    estimated_value numeric(10, 2) not null default 0 check (estimated_value >= 0),
    wasted_on       date          not null,
    created_at      timestamptz   not null default now()
);
create index ix_waste_household_date on waste_logs (household_id, wasted_on);

create table day_logs (
    user_id  uuid    not null references users (id) on delete cascade,
    log_date date    not null,
    water_ml integer not null default 0 check (water_ml >= 0),
    notes    varchar(500),
    primary key (user_id, log_date)
);

create table meal_entries (
    id              uuid primary key default gen_random_uuid(),
    user_id         uuid          not null references users (id) on delete cascade,
    log_date        date          not null,
    meal_type       varchar(10)   not null,
    name            varchar(100)  not null,
    quantity        numeric(10, 2) not null check (quantity > 0),
    unit            varchar(10)   not null,
    calories        double precision not null default 0,
    protein         double precision not null default 0,
    carbs           double precision not null default 0,
    fat             double precision not null default 0,
    fiber           double precision not null default 0,
    sugar           double precision not null default 0,
    sodium          double precision not null default 0,
    estimate_source varchar(20)   not null,
    pantry_item_id  uuid references pantry_items (id) on delete set null,
    created_at      timestamptz   not null default now()
);
create index ix_meal_entries_user_date on meal_entries (user_id, log_date);

create table saved_recipes (
    id           uuid primary key default gen_random_uuid(),
    user_id      uuid         not null references users (id) on delete cascade,
    title        varchar(150) not null,
    description  varchar(1000),
    minutes      integer,
    ingredients  text[]       not null default '{}',
    instructions text[]       not null default '{}',
    favorite     boolean      not null default false,
    created_at   timestamptz  not null default now()
);
create index ix_saved_recipes_user on saved_recipes (user_id, created_at desc);
