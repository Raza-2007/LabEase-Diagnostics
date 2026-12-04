# Diagnostic Lab Booking & Report Generator Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A plain-Java web app where patients book lab tests and staff enter results to generate printable reports, plus an About page explaining how the Java app works.

**Architecture:** `Main` wires file-backed stores → services → HTTP handlers on JDK `HttpServer` (port 8080). Handlers build HTML through a shared `Layout`. Data lives in pipe-delimited text files under `data/`.

**Tech Stack:** JDK 17, `com.sun.net.httpserver`, no third-party libraries.

**Spec:** `docs/superpowers/specs/2026-12-05-lab-booking-design.md`

## Global Constraints
- JDK 17 only, zero dependencies; build/run via `run.bat` (javac → `out/`, java `lab.Main`).
- Port 8080. Staff PIN `1234`. Booking IDs `LAB-1001`, `LAB-1002`, …
- Status flow strictly BOOKED → SAMPLE_COLLECTED → REPORT_READY.
- Prices in ₹. All user input HTML-escaped on output.

## Review Focus
- Booking form with no tests selected / blank name / non-numeric age → re-show form with an error, no booking created.
- Unknown or lowercase booking ID on Track → "not found" message (lowercase still matches).
- Result entry with blank or non-numeric value → error, report not generated.
- Text containing `|`, `<script>` or newlines in patient name → stored safely, rendered escaped.
- Staff pages without PIN cookie → redirect to staff login.

---

### Task 1: Model + catalog + report logic (tested)
**Files:** Create `src/lab/model/{LabTest,Parameter,Booking,Status}.java`, `src/lab/service/Catalog.java`, `src/lab/service/ReportService.java`, `test/lab/Tests.java`
**Produces:** `Parameter(name, unit, double low, double high)`, `Parameter.flag(double) -> "LOW"|"NORMAL"|"HIGH"`; `LabTest(code, name, category, int price, List<Parameter>)`; `Catalog.all()`, `Catalog.byCode(String)`; `Booking` (id, name, age, gender, phone, testCodes, date, slot, collection, status, `Map<String,Double> results`, createdAt); `BookingService.total(Booking)`.
- [ ] Tests: `flag(4.0)` on range 4.5–5.5 = LOW, `flag(5.0)` = NORMAL, `flag(6)` = HIGH; catalog has 8 tests; total of CBC+LIPID = sum of prices.
- [ ] Implement, run `run-tests.bat`, expect `ALL PASSED`.

### Task 2: File store + BookingService (tested)
**Files:** Create `src/lab/store/BookingStore.java`, `src/lab/service/BookingService.java`
**Produces:** `BookingService.create(...) -> Booking` (validates; throws `IllegalArgumentException(message)`), `find(id)` (case-insensitive), `all()`, `markCollected(id)`, `saveResults(id, Map<String,String>)` (validates numeric, sets REPORT_READY), `seedIfEmpty()`.
- [ ] Tests: create assigns LAB-1001 then LAB-1002; reload from file preserves name containing `|` and newline; results before collection throws; non-numeric result throws; `find("lab-1001")` works; empty tests throws.
- [ ] Implement (escape `|`, `\n`, `\\` in fields), run tests, expect pass.

### Task 3: Web layer + pages
**Files:** Create `src/lab/Main.java`, `src/lab/web/{Router,Http}.java`, `src/lab/view/{Html,Layout,Pages}.java`, `run.bat`, `run-tests.bat`, `README.md`
- [ ] Routes: `/`, `/tests`, `/book` (GET/POST), `/booking?id=`, `/track`, `/report?id=`, `/about`, `/staff/login`, `/staff`, `/staff/collect` (POST), `/staff/results?id=` (GET/POST), `/staff/logout`, `/style.css`.
- [ ] Run `run.bat`, open http://localhost:8080, walk book → collect → results → report → About.
