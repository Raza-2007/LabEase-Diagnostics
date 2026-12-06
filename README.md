# LabEase Diagnostics — Lab Test Booking & Report Generator

A college demo project: a diagnostic laboratory web platform written in **plain Java 17**
(no frameworks, no external libraries), backed by **Supabase** (PostgreSQL) and deployed on **Railway**.
Patients book tests and track their report. Lab staff collect samples, enter results and generate a
printable report with Low / Normal / High flags.

## Live Demo
- **App URL:** https://labease-diagnostics-production.up.railway.app/
- **Try tracking a sample report:** Booking ID `LAB-1003` · Phone `9988776655`
- **Staff dashboard:** **Lab Staff** in the navigation bar (default demo PIN `1234`)

## Run locally
Requires only the JDK (17+).

- Double-click `run.bat` (or run it from a terminal), then open http://localhost:8080
- Staff area: **Lab Staff** in the menu, default PIN `1234` (configurable via `STAFF_PIN`)
- Tests: `run-tests.bat`

If Supabase is not configured, bookings are stored locally in `data/bookings.txt`.
Sample bookings (`LAB-1001` … `LAB-1003`) are created on first run.
Try tracking **LAB-1003** with phone **9988776655** to see a finished report.

## Connect to Supabase
1. Create a project in [Supabase](https://supabase.com).
2. Open **SQL Editor** in your Supabase dashboard and run [`supabase/schema.sql`](supabase/schema.sql) to create the `public.bookings` table with Row Level Security enabled and `service_role` table grants.
3. Copy `.env.example` to `.env` and fill in your values from **Project Settings -> API**:
   - `SUPABASE_URL` (e.g. `https://xyzcompany.supabase.co`)
   - `SUPABASE_SERVICE_ROLE_KEY` (server-side secret key; required when RLS is enabled)
4. Start the app (`run.bat`). On startup it prints `Storage: Supabase (...)` and seeds the 3 sample rows if the `bookings` table is empty.

## Hosting (Railway / Docker)
Deployed on **Railway** using the included [`Dockerfile`](Dockerfile) (`eclipse-temurin:17-jdk-alpine` build -> `eclipse-temurin:17-jre-alpine` runtime) with `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, and `STAFF_PIN` configured as environment variables (`PORT` is injected automatically).

> **Note:** Vercel does not natively run a Java `HttpServer` backend, so this plain Java 17 service runs on Railway (and works identically on Render or Fly.io).

## Demo walkthrough
1. **Book a Test**: pick tests, fill in details, then confirm. Note the booking ID.
2. **Lab Staff** (PIN `1234`): click **Mark collected** on the new booking, then **Enter results**.
   Saving generates the report.
3. **Track & Report**: enter the booking ID + phone, then **View Report**, then **Print / Save as PDF**.
4. **About**: explains how the Java application works (request flow, layers, Java concepts).

## Project structure
```
src/lab/Main.java                     entry point: loads env, picks store, starts HttpServer
src/lab/model/                        Booking, LabTest, Parameter, Status
src/lab/service/                      BookingService (rules, validation), Catalog (test menu)
src/lab/store/BookingRepository.java  storage interface
src/lab/store/BookingStore.java       local file store (data/bookings.txt)
src/lab/store/SupabaseBookingStore.java Supabase REST (PostgREST) store via Java 17 HttpClient
src/lab/store/Json.java               zero-dependency JSON serializer/parser
src/lab/store/Env.java                environment & .env loader
src/lab/web/                          Router (URL -> handler, staff login), Http (forms, cookies)
src/lab/view/                         Pages, AboutPage, Layout, Html (HTML generation)
supabase/schema.sql                   PostgreSQL schema for Supabase
Dockerfile                            container build for Railway / Render / Fly.io
public/style.css                      styling
test/lab/Tests.java                   plain-Java test runner
```
