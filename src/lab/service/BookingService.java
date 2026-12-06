package lab.service;

import lab.model.Booking;
import lab.model.LabTest;
import lab.model.Parameter;
import lab.model.Status;
import lab.store.BookingRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The business rules of the lab: creating bookings, moving them through their status,
 * and recording results. Web pages call this class; this class calls the store.
 * Methods are synchronized so two browser requests can't change the data at the same time.
 */
public class BookingService {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final BookingRepository store;
    private final List<Booking> bookings;

    public BookingService(BookingRepository store) {
        this.store = store;
        this.bookings = new ArrayList<>(store.loadAll());
    }

    public synchronized Booking create(String name, String age, String gender, String phone,
                                       List<String> testCodes, String date, String slot, String collection) {
        name = clean(name);
        if (name.isEmpty()) throw new IllegalArgumentException("Please enter the patient's name.");
        if (name.length() > 60) throw new IllegalArgumentException("Name is too long (max 60 characters).");

        int ageValue;
        try {
            ageValue = Integer.parseInt(clean(age));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Age must be a whole number.");
        }
        if (ageValue < 0 || ageValue > 120) throw new IllegalArgumentException("Age must be between 0 and 120.");

        gender = clean(gender);
        if (gender.isEmpty()) throw new IllegalArgumentException("Please select a gender.");

        String digits = clean(phone).replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{10}")) throw new IllegalArgumentException("Phone number must be 10 digits.");

        if (testCodes == null || testCodes.isEmpty()) throw new IllegalArgumentException("Please select at least one test.");
        for (String code : testCodes) {
            if (Catalog.byCode(code) == null) throw new IllegalArgumentException("Unknown test: " + code);
        }

        date = clean(date);
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Please choose a valid date.");
        }
        slot = clean(slot);
        if (slot.isEmpty()) throw new IllegalArgumentException("Please choose a time slot.");
        collection = clean(collection);
        if (collection.isEmpty()) throw new IllegalArgumentException("Please choose lab visit or home collection.");

        Booking b = new Booking(nextId(), name, ageValue, gender, digits, testCodes, date, slot, collection,
                LocalDateTime.now().format(STAMP), Status.BOOKED, Map.of());
        store.insert(b);
        bookings.add(b);
        return b;
    }

    /** Finds a booking by id, ignoring case and surrounding spaces. Returns null if not found. */
    public synchronized Booking find(String id) {
        if (id == null) return null;
        String wanted = id.trim();
        for (Booking b : bookings) {
            if (b.id().equalsIgnoreCase(wanted)) return b;
        }
        return null;
    }

    /** All bookings, newest first. */
    public synchronized List<Booking> all() {
        List<Booking> copy = new ArrayList<>(bookings);
        java.util.Collections.reverse(copy);
        return copy;
    }

    public synchronized void markCollected(String id) {
        Booking b = require(id);
        if (b.status() != Status.BOOKED) throw new IllegalStateException("Sample already collected for " + b.id());
        Status prev = b.status();
        b.setStatus(Status.SAMPLE_COLLECTED);
        try {
            store.update(b);
        } catch (RuntimeException e) {
            b.setStatus(prev);
            throw e;
        }
    }

    /**
     * Records a value for every parameter of every test in the booking, then marks the report ready.
     * Results can be re-entered later to correct a mistake. Nothing is saved if any value is invalid.
     */
    public synchronized void saveResults(String id, Map<String, String> input) {
        Booking b = require(id);
        if (b.status() == Status.BOOKED) throw new IllegalStateException("Collect the sample before entering results.");

        Map<String, Double> parsed = new LinkedHashMap<>();
        for (Parameter p : parametersFor(b)) {
            String raw = clean(input.get(p.name()));
            if (raw.isEmpty()) throw new IllegalArgumentException("Please enter a value for " + p.name() + ".");
            try {
                double v = Double.parseDouble(raw);
                if (v < 0 || Double.isNaN(v) || Double.isInfinite(v)) throw new NumberFormatException();
                parsed.put(p.name(), v);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(p.name() + " must be a positive number.");
            }
        }
        Map<String, Double> previousResults = new LinkedHashMap<>(b.results());
        Status previousStatus = b.status();
        b.results().clear();
        b.results().putAll(parsed);
        b.setStatus(Status.REPORT_READY);
        try {
            store.update(b);
        } catch (RuntimeException e) {
            b.results().clear();
            b.results().putAll(previousResults);
            b.setStatus(previousStatus);
            throw e;
        }
    }

    public int total(Booking b) {
        int sum = 0;
        for (LabTest t : testsFor(b)) sum += t.price();
        return sum;
    }

    public List<LabTest> testsFor(Booking b) {
        List<LabTest> list = new ArrayList<>();
        for (String code : b.testCodes()) list.add(Catalog.byCode(code));
        return list;
    }

    public List<Parameter> parametersFor(Booking b) {
        List<Parameter> list = new ArrayList<>();
        for (LabTest t : testsFor(b)) list.addAll(t.parameters());
        return list;
    }

    /** Adds a few sample bookings the first time the app runs, so the demo isn't empty. */
    public synchronized void seedIfEmpty() {
        if (!bookings.isEmpty()) return;
        LocalDate today = LocalDate.now();
        create("Priya Sharma", "29", "Female", "9876543210", List.of("CBC", "TFT"),
                today.toString(), "08:00 - 09:00", "Lab Visit");
        Booking b2 = create("Rahul Verma", "45", "Male", "9123456780", List.of("LIPID", "BSF"),
                today.toString(), "09:00 - 10:00", "Home Collection");
        markCollected(b2.id());
        Booking b3 = create("Anita Desai", "62", "Female", "9988776655", List.of("BSF", "KFT"),
                today.minusDays(1).toString(), "10:00 - 11:00", "Lab Visit");
        markCollected(b3.id());
        saveResults(b3.id(), Map.of("Fasting Glucose", "126", "Urea", "32",
                "Creatinine", "1.1", "Uric Acid", "7.9"));
    }

    // ---------- helpers ----------

    private Booking require(String id) {
        Booking b = find(id);
        if (b == null) throw new IllegalArgumentException("No booking found with id " + id);
        return b;
    }

    private String nextId() {
        int max = 1000;
        for (Booking b : bookings) {
            try {
                max = Math.max(max, Integer.parseInt(b.id().substring(4)));
            } catch (RuntimeException ignored) {
                // skip ids in an unexpected format
            }
        }
        return "LAB-" + (max + 1);
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
