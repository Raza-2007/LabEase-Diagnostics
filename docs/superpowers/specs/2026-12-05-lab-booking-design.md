# Diagnostic Lab — Test Booking & Report Generator: Design

## Intent
A college project demo: a diagnostic laboratory web platform written in plain Java with a
simple, clean UI. It must run reliably during a demo and be easy to explain line by line,
including a small About page that describes the platform and how the Java application works.

## Goals
- Patients can browse the lab's tests, book one or more, and track their booking / view the report.
- Lab staff can see all bookings, mark samples collected, enter results, and generate a report.
- Reports are printable (browser Print → Save as PDF), with values flagged Low / Normal / High
  against reference ranges.
- About page: what the platform does + how the Java app works (request flow diagram, layers, packages).

## Non-goals
- Real authentication, payments, SMS/email, multi-branch labs, production hardening.

## Anti-goals
- Anything that needs extra installs (Maven, Gradle, databases) or framework "magic" that is hard
  to explain in a viva.

## Constraints
- JDK 17 only, no third-party libraries. Built and run with `javac` / `java` via `run.bat`.

## Approaches (picked: A)
- **A. Plain Java web app (chosen)** — built-in `com.sun.net.httpserver.HttpServer`, HTML/CSS pages,
  file storage. Zero installs, fully traceable.
- B. Spring Boot + DB — industry standard but needs Maven and hides the flow behind annotations.
- C. Swing desktop app — pure Java but dated-looking, weaker "platform" feel.

## Design (my calls, open to correction)
- **Layers / packages:** `model` (Patient, LabTest, Booking, Result…), `store` (file-backed
  repositories), `service` (booking + report logic), `web` (HTTP handlers / router), `view`
  (HTML page builder + shared layout), `Main` (wires everything, starts server on port 8080).
- **Test catalog:** ~8 common tests (CBC, Lipid Profile, Blood Sugar, Thyroid, LFT, KFT,
  Vitamin D, Urine Routine), each with parameters, units, reference ranges and price (₹).
- **Booking:** patient name, age, gender, phone, selected tests, date, slot, collection type
  (lab visit / home). Booking ID like `LAB-1001`. Status: BOOKED → SAMPLE_COLLECTED → REPORT_READY.
- **Roles:** no login. Separate "Patient" and "Lab Staff" sections in the nav, with a simple staff
  PIN (`1234`) on the staff area so the demo shows the idea of access control.
- **Storage:** plain text files in `data/`, loaded at startup, saved on each change, so data
  survives restarts. A few sample bookings are seeded on first run so the demo isn't empty.
- **Pages:** Home, Tests, Book, Booking confirmation, Track booking, Staff dashboard,
  Enter results, Report, About.
- **Tests:** a tiny plain-Java test runner for the service logic (flagging, totals, status flow).

## Left to the builder
Exact styling, wording, and sample data.
