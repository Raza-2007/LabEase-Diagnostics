package lab;

import lab.model.Booking;
import lab.model.Parameter;
import lab.model.Status;
import lab.service.BookingService;
import lab.service.Catalog;
import lab.store.BookingStore;
import lab.store.Env;
import lab.store.Json;
import lab.store.SupabaseBookingStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A tiny test runner written in plain Java (no JUnit), so the project needs nothing but the JDK.
 * Each test is a method; check() records failures and main() prints a summary.
 */
public class Tests {
    private static int passed = 0, failed = 0;

    public static void main(String[] args) throws Exception {
        run("parameter flags low / normal / high", Tests::parameterFlags);
        run("catalog has 8 tests", Tests::catalogSize);
        run("booking total adds test prices", Tests::bookingTotal);
        run("booking ids are sequential", Tests::sequentialIds);
        run("find is case-insensitive", Tests::findCaseInsensitive);
        run("validation rejects bad bookings", Tests::validation);
        run("special characters survive save + reload", Tests::persistence);
        run("results need collected sample", Tests::statusFlow);
        run("non-numeric result rejected", Tests::nonNumericResult);
        run("full flow reaches REPORT_READY", Tests::fullFlow);
        run("json round-trips special characters and nested types", Tests::jsonRoundTrip);
        run("env loader reads .env with quotes and comments", Tests::envLoader);
        run("supabase store CRUD and service rollback work", Tests::supabaseStoreFlow);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        System.out.println(failed == 0 ? "ALL PASSED" : "SOME TESTS FAILED");
        if (failed > 0) System.exit(1);
    }

    // ---------- tests ----------

    static void parameterFlags() {
        Parameter p = new Parameter("Test", "g/dL", 4.5, 5.5);
        check("LOW".equals(p.flag(4.0)), "4.0 should be LOW");
        check("NORMAL".equals(p.flag(5.0)), "5.0 should be NORMAL");
        check("NORMAL".equals(p.flag(4.5)), "boundary 4.5 should be NORMAL");
        check("HIGH".equals(p.flag(6)), "6 should be HIGH");
    }

    static void catalogSize() {
        check(Catalog.all().size() == 8, "expected 8 tests, got " + Catalog.all().size());
        check(Catalog.byCode("CBC") != null, "CBC should exist");
        check(Catalog.byCode("NOPE") == null, "unknown code should be null");
    }

    static void bookingTotal() throws Exception {
        BookingService s = freshService();
        Booking b = s.create("Asha", "30", "Female", "9876543210", List.of("CBC", "LIPID"),
                "2026-12-10", "09:00 - 10:00", "Lab Visit");
        int expected = Catalog.byCode("CBC").price() + Catalog.byCode("LIPID").price();
        check(s.total(b) == expected, "total should be " + expected + " but was " + s.total(b));
    }

    static void sequentialIds() throws Exception {
        BookingService s = freshService();
        Booking a = s.create("A", "20", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        Booking b = s.create("B", "21", "Male", "9000000002", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        check("LAB-1001".equals(a.id()), "first id should be LAB-1001, was " + a.id());
        check("LAB-1002".equals(b.id()), "second id should be LAB-1002, was " + b.id());
    }

    static void findCaseInsensitive() throws Exception {
        BookingService s = freshService();
        s.create("A", "20", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        check(s.find("lab-1001") != null, "lowercase id should be found");
        check(s.find("  LAB-1001 ") != null, "id with spaces should be found");
        check(s.find("LAB-9999") == null, "unknown id should be null");
    }

    static void validation() throws Exception {
        BookingService s = freshService();
        expectError(() -> s.create("A", "20", "Male", "9000000001", List.of(), "2026-12-10", "09:00 - 10:00", "Lab Visit"), "no tests");
        expectError(() -> s.create("  ", "20", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit"), "blank name");
        expectError(() -> s.create("A", "abc", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit"), "bad age");
        expectError(() -> s.create("A", "20", "Male", "12", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit"), "bad phone");
        expectError(() -> s.create("A", "20", "Male", "9000000001", List.of("XYZ"), "2026-12-10", "09:00 - 10:00", "Lab Visit"), "unknown test");
        expectError(() -> s.create("A", "20", "Male", "9000000001", List.of("CBC"), "", "09:00 - 10:00", "Lab Visit"), "no date");
        check(s.all().isEmpty(), "no booking should have been created");
    }

    static void persistence() throws Exception {
        Path file = Files.createTempFile("bookings", ".txt");
        Files.delete(file);
        BookingService s = new BookingService(new BookingStore(file));
        String tricky = "Ravi | <script>\nKumar\\";
        Booking b = s.create(tricky, "40", "Male", "9000000001", List.of("BSF"), "2026-12-10", "09:00 - 10:00", "Home Collection");
        s.markCollected(b.id());
        s.saveResults(b.id(), Map.of("Fasting Glucose", "13.5"));

        BookingService reloaded = new BookingService(new BookingStore(file));
        Booking r = reloaded.find(b.id());
        check(r != null, "booking should reload");
        check(tricky.equals(r.name()), "name should round-trip exactly, got: " + r.name());
        check(r.status() == Status.REPORT_READY, "status should reload");
        check(r.results().get("Fasting Glucose") == 13.5, "result should reload");
        // next id continues after reload
        Booking next = reloaded.create("X", "20", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        check("LAB-1002".equals(next.id()), "id should continue after reload, was " + next.id());
    }

    static void statusFlow() throws Exception {
        BookingService s = freshService();
        Booking b = s.create("A", "20", "Male", "9000000001", List.of("CBC"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        expectError(() -> s.saveResults(b.id(), Map.of("Hemoglobin", "13")), "results before collection");
    }

    static void nonNumericResult() throws Exception {
        BookingService s = freshService();
        Booking b = s.create("A", "20", "Male", "9000000001", List.of("BSF"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        s.markCollected(b.id());
        expectError(() -> s.saveResults(b.id(), Map.of("Fasting Glucose", "abc")), "non-numeric");
        expectError(() -> s.saveResults(b.id(), Map.of()), "missing value");
        check(s.find(b.id()).status() == Status.SAMPLE_COLLECTED, "status unchanged after bad input");
    }

    static void fullFlow() throws Exception {
        BookingService s = freshService();
        Booking b = s.create("A", "20", "Male", "9000000001", List.of("BSF"), "2026-12-10", "09:00 - 10:00", "Lab Visit");
        check(b.status() == Status.BOOKED, "starts BOOKED");
        s.markCollected(b.id());
        check(s.find(b.id()).status() == Status.SAMPLE_COLLECTED, "then SAMPLE_COLLECTED");
        s.saveResults(b.id(), Map.of("Fasting Glucose", "92"));
        check(s.find(b.id()).status() == Status.REPORT_READY, "then REPORT_READY");
    }

    static void jsonRoundTrip() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("id", "LAB-1001");
        input.put("name", "Ravi \"Kumar\"\nLine\\2\t<script>");
        input.put("age", 34);
        input.put("test_codes", List.of("CBC", "BSF"));
        input.put("results", Map.of("Fasting Glucose", 98.5));
        input.put("active", true);
        input.put("note", null);

        String encoded = Json.stringify(input);
        @SuppressWarnings("unchecked")
        Map<String, Object> decoded = (Map<String, Object>) Json.parse(encoded);
        check(input.get("id").equals(decoded.get("id")), "id should match");
        check(input.get("name").equals(decoded.get("name")), "escaped string should match");
        check(((Number) decoded.get("age")).intValue() == 34, "age should match");
        check(List.of("CBC", "BSF").equals(decoded.get("test_codes")), "array should match");
        @SuppressWarnings("unchecked")
        Map<String, Object> res = (Map<String, Object>) decoded.get("results");
        check(((Number) res.get("Fasting Glucose")).doubleValue() == 98.5, "double result should match");
        check(Boolean.TRUE.equals(decoded.get("active")), "boolean should match");
        check(decoded.get("note") == null, "null should match");
    }

    static void envLoader() throws Exception {
        Path tmp = Files.createTempFile("lab", ".env");
        Files.writeString(tmp, """
                # Comment line
                SUPABASE_URL="https://demo.supabase.co"
                export SUPABASE_SERVICE_ROLE_KEY='secret-key'
                STAFF_PIN=5678
                """);
        Env env = Env.load(tmp);
        Files.deleteIfExists(tmp);
        check("https://demo.supabase.co".equals(env.get("SUPABASE_URL")), "url should load");
        check("secret-key".equals(env.get("SUPABASE_SERVICE_ROLE_KEY")), "quoted key should load");
        check("5678".equals(env.get("STAFF_PIN")), "pin should load");
        check("8080".equals(env.get("PORT", "8080")), "missing key should use default");
    }

    static void supabaseStoreFlow() {
        List<Map<String, Object>> table = new ArrayList<>();
        boolean[] failNext = {false};

        SupabaseBookingStore.Transport fakeTransport = (method, url, body, prefer) -> {
            if (failNext[0]) {
                failNext[0] = false;
                return new SupabaseBookingStore.Response(500, "{\"message\":\"db error\"}");
            }
            if (method.equals("GET") && url.startsWith("https://demo.supabase.co/rest/v1/bookings")) {
                return new SupabaseBookingStore.Response(200, Json.stringify(table));
            }
            if (method.equals("POST") && url.equals("https://demo.supabase.co/rest/v1/bookings")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> row = (Map<String, Object>) Json.parse(body);
                table.add(row);
                return new SupabaseBookingStore.Response(201, "");
            }
            if (method.equals("PATCH") && url.contains("id=eq.")) {
                String id = url.substring(url.indexOf("id=eq.") + 6);
                @SuppressWarnings("unchecked")
                Map<String, Object> patch = (Map<String, Object>) Json.parse(body);
                for (Map<String, Object> row : table) {
                    if (id.equals(row.get("id"))) {
                        row.putAll(patch);
                        return new SupabaseBookingStore.Response(204, "");
                    }
                }
                return new SupabaseBookingStore.Response(404, "not found");
            }
            return new SupabaseBookingStore.Response(400, "unexpected request: " + method + " " + url);
        };

        SupabaseBookingStore store = new SupabaseBookingStore("https://demo.supabase.co/", fakeTransport);
        BookingService service = new BookingService(store);
        Booking b = service.create("Meera Nair", "31", "Female", "9876543210",
                List.of("BSF"), "2026-12-10", "08:00 - 09:00", "Lab Visit");
        check("LAB-1001".equals(b.id()), "created id in supabase store");

        // Verify rollback if Supabase update fails
        failNext[0] = true;
        try {
            service.markCollected(b.id());
            check(false, "expected failure when supabase returns 500");
        } catch (IllegalStateException expected) {
            check(service.find(b.id()).status() == Status.BOOKED, "status should roll back on store error");
        }

        service.markCollected(b.id());
        service.saveResults(b.id(), Map.of("Fasting Glucose", "95"));

        // Reload into a fresh BookingService from the simulated Supabase table
        BookingService reloaded = new BookingService(store);
        Booking fetched = reloaded.find("LAB-1001");
        check(fetched != null, "booking should reload from supabase");
        check("Meera Nair".equals(fetched.name()), "name should match");
        check(fetched.status() == Status.REPORT_READY, "status should be REPORT_READY");
        check(fetched.results().get("Fasting Glucose") == 95.0, "result should reload");
    }

    // ---------- helpers ----------

    interface Body { void run() throws Exception; }

    static BookingService freshService() throws Exception {
        Path file = Files.createTempFile("bookings", ".txt");
        Files.delete(file);
        return new BookingService(new BookingStore(file));
    }

    static void expectError(Body body, String label) {
        try {
            body.run();
            check(false, "expected an error for: " + label);
        } catch (IllegalArgumentException | IllegalStateException expected) {
            // good
        } catch (Exception e) {
            check(false, "wrong exception for " + label + ": " + e);
        }
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("  PASS  " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("  FAIL  " + name + " -> " + t.getMessage());
        }
    }
}
