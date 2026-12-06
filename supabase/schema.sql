-- LabEase Diagnostics - Supabase PostgreSQL schema
-- Run this script once in your Supabase project's SQL Editor.

create table if not exists public.bookings (
    id text primary key,
    name text not null,
    age integer not null check (age >= 0 and age <= 120),
    gender text not null,
    phone text not null,
    test_codes text[] not null default '{}',
    date text not null,
    slot text not null,
    collection text not null,
    created_at text not null,
    status text not null check (status in ('BOOKED', 'SAMPLE_COLLECTED', 'REPORT_READY')),
    results jsonb not null default '{}'::jsonb,
    inserted_at timestamptz not null default now()
);

-- Enable Row Level Security so public/anon browser requests cannot read patient data directly.
-- Grant table access explicitly to service_role (bypasses RLS) for the Java backend.
alter table public.bookings enable row level security;
grant select, insert, update, delete on table public.bookings to service_role;
