package lab.store;

import lab.model.Booking;
import lab.model.Status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Saves and loads bookings to a plain text file - our "database".
 *
 * Format: one booking per line, fields separated by '|':
 *   id|name|age|gender|phone|CBC,LIPID|date|slot|collection|createdAt|STATUS|Hemoglobin=13.5;WBC Count=7
 *
 * Because a patient could type '|' or a new line into their name, every field is escaped
 * (\ becomes \\, | becomes \p, newline becomes \n) before writing and un-escaped when reading.
 */
public class BookingStore implements BookingRepository {
    private final Path file;

    public BookingStore(Path file) {
        this.file = file;
    }

    @Override
    public List<Booking> loadAll() {
        List<Booking> list = new ArrayList<>();
        if (!Files.exists(file)) return list;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) list.add(parse(line));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return list;
    }

    @Override
    public void insert(Booking booking) {
        List<Booking> all = loadAll();
        all.add(booking);
        saveAll(all);
    }

    @Override
    public void update(Booking booking) {
        List<Booking> all = loadAll();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(booking.id())) {
                all.set(i, booking);
                saveAll(all);
                return;
            }
        }
        throw new IllegalStateException("Booking not found in store: " + booking.id());
    }

    /** Writes everything to a temp file first, then swaps it in, so a crash never leaves a half-written file. */
    public void saveAll(List<Booking> bookings) {
        List<String> lines = new ArrayList<>();
        for (Booking b : bookings) lines.add(format(b));
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tmp = Files.createTempFile(parent, "bookings", ".tmp");
            Files.write(tmp, lines, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---------- line <-> Booking ----------

    private static String format(Booking b) {
        StringBuilder results = new StringBuilder();
        for (Map.Entry<String, Double> r : b.results().entrySet()) {
            if (results.length() > 0) results.append(';');
            results.append(r.getKey()).append('=').append(r.getValue());
        }
        String[] fields = {
                b.id(), b.name(), String.valueOf(b.age()), b.gender(), b.phone(),
                String.join(",", b.testCodes()), b.date(), b.slot(), b.collection(),
                b.createdAt(), b.status().name(), results.toString()
        };
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) line.append('|');
            line.append(escape(fields[i]));
        }
        return line.toString();
    }

    private static Booking parse(String line) {
        String[] f = line.split("\\|", -1);
        for (int i = 0; i < f.length; i++) f[i] = unescape(f[i]);

        Map<String, Double> results = new LinkedHashMap<>();
        if (!f[11].isEmpty()) {
            for (String pair : f[11].split(";")) {
                int eq = pair.lastIndexOf('=');
                results.put(pair.substring(0, eq), Double.parseDouble(pair.substring(eq + 1)));
            }
        }
        List<String> tests = f[5].isEmpty() ? List.of() : Arrays.asList(f[5].split(","));
        return new Booking(f[0], f[1], Integer.parseInt(f[2]), f[3], f[4], tests,
                f[6], f[7], f[8], f[9], Status.valueOf(f[10]), results);
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace("|", "\\p").replace("\r", "").replace("\n", "\\n");
    }

    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                out.append(next == 'p' ? '|' : next == 'n' ? '\n' : next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
