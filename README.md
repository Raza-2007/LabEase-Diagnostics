# LabEase Diagnostics — Lab Test Booking & Report Generator

A college demo project: a diagnostic laboratory web platform written in **plain Java 17**
(no frameworks, no libraries). Patients book tests and track their report. Lab staff collect
samples, enter results and generate a printable report with Low / Normal / High flags.

## Run it
Requires only the JDK (17+).

- Double-click `run.bat` (or run it from a terminal), then open http://localhost:8080
- Staff area: **Lab Staff** in the menu, PIN `1234`
- Tests: `run-tests.bat`

Sample bookings (LAB-1001 … LAB-1003) are created on first run. To reset the data, stop the app
and delete `data/bookings.txt`.

Try tracking **LAB-1003** with phone **9988776655** to see a finished report.

## Demo walkthrough
1. **Book a Test**: pick tests, fill in details, then confirm. Note the booking ID.
2. **Lab Staff** (PIN 1234): click **Mark collected** on the new booking, then **Enter results**.
   Saving generates the report.
3. **Track & Report**: enter the booking ID + phone, then **View Report**, then **Print / Save as PDF**.
4. **About**: explains how the Java application works (request flow, layers, Java concepts).

## Project structure
```
src/lab/Main.java                 entry point: wires objects, starts HttpServer on :8080
src/lab/model/                    Booking, LabTest, Parameter, Status
src/lab/service/                  BookingService (rules, validation), Catalog (test menu)
src/lab/store/BookingStore.java   saves/loads data/bookings.txt
src/lab/web/                      Router (URL -> handler, staff login), Http (forms, cookies)
src/lab/view/                     Pages, AboutPage, Layout, Html (HTML generation)
public/style.css                  styling
test/lab/Tests.java               plain-Java test runner (10 tests)
```
