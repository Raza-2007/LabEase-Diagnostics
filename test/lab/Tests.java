package lab;

import lab.model.Booking;
import lab.model.Parameter;
import lab.model.Status;
import lab.service.BookingService;
import lab.service.Catalog;
import lab.store.BookingStore;

import java.nio.file.Files;
import java.nio.file.Path;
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
