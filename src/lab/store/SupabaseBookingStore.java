package lab.store;

import lab.model.Booking;
import lab.model.Status;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists bookings in Supabase PostgreSQL over Supabase's PostgREST REST API
 * using Java 17's built-in {@link HttpClient} (no external libraries required).
 */
public class SupabaseBookingStore implements BookingRepository {
    private static final String TABLE_PATH = "/rest/v1/bookings";
    private static final String SELECT_COLS = "id,name,age,gender,phone,test_codes,date,slot,collection,created_at,status,results";

    @FunctionalInterface
    public interface Transport {
        Response send(String method, String url, String jsonBody, String preferHeader)
                throws IOException, InterruptedException;
    }

    public record Response(int statusCode, String body) { }

    private final String baseUrl;
    private final Transport transport;

    public SupabaseBookingStore(String supabaseUrl, String apiKey) {
        this(supabaseUrl, defaultTransport(apiKey));
    }

    public SupabaseBookingStore(String supabaseUrl, Transport transport) {
        String trimmed = supabaseUrl == null ? "" : supabaseUrl.trim();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        if (trimmed.isEmpty()) throw new IllegalArgumentException("SUPABASE_URL must not be blank.");
        this.baseUrl = trimmed;
        this.transport = transport;
    }

    private static Transport defaultTransport(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Supabase API key must not be blank.");
        }
        String key = apiKey.trim();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        return (method, url, jsonBody, preferHeader) -> {
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("apikey", key)
                    .header("Authorization", "Bearer " + key)
                    .header("Accept", "application/json");
            if (preferHeader != null && !preferHeader.isEmpty()) {
                req.header("Prefer", preferHeader);
            }
            if (jsonBody != null) {
                req.header("Content-Type", "application/json");
                req.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
            } else {
                req.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> res = client.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(res.statusCode(), res.body());
        };
    }

    @Override
    public List<Booking> loadAll() {
        String url = baseUrl + TABLE_PATH + "?select=" + SELECT_COLS + "&order=id.asc";
        Response res = execute("GET", url, null, null);
        Object parsed = Json.parse(res.body());
        if (!(parsed instanceof List<?> rows)) {
            throw new IllegalStateException("Expected JSON array from Supabase, got: " + res.body());
        }
        List<Booking> bookings = new ArrayList<>(rows.size());
        for (Object item : rows) {
            if (!(item instanceof Map<?, ?> row)) {
                throw new IllegalStateException("Expected JSON object row from Supabase.");
            }
            bookings.add(fromRow(row));
        }
        return bookings;
    }

    @Override
    public void insert(Booking b) {
        String url = baseUrl + TABLE_PATH;
        execute("POST", url, Json.stringify(toInsertRow(b)), "return=minimal");
    }

    @Override
    public void update(Booking b) {
        String url = baseUrl + TABLE_PATH + "?id=eq." + URLEncoder.encode(b.id(), StandardCharsets.UTF_8);
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("status", b.status().name());
        patch.put("results", b.results());
        execute("PATCH", url, Json.stringify(patch), "return=minimal");
    }

    private Response execute(String method, String url, String body, String prefer) {
        try {
            Response res = transport.send(method, url, body, prefer);
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                throw new IllegalStateException("Supabase " + method + " failed (" + res.statusCode() + "): " + res.body());
            }
            return res;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to reach Supabase: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Supabase request interrupted", e);
        }
    }

    static Map<String, Object> toInsertRow(Booking b) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", b.id());
        row.put("name", b.name());
        row.put("age", b.age());
        row.put("gender", b.gender());
        row.put("phone", b.phone());
        row.put("test_codes", b.testCodes());
        row.put("date", b.date());
        row.put("slot", b.slot());
        row.put("collection", b.collection());
        row.put("created_at", b.createdAt());
        row.put("status", b.status().name());
        row.put("results", b.results());
        return row;
    }

    static Booking fromRow(Map<?, ?> row) {
        String id = str(row.get("id"));
        String name = str(row.get("name"));
        int age = ((Number) row.get("age")).intValue();
        String gender = str(row.get("gender"));
        String phone = str(row.get("phone"));
        List<String> testCodes = new ArrayList<>();
        Object rawCodes = row.get("test_codes");
        if (rawCodes instanceof List<?> list) {
            for (Object code : list) testCodes.add(str(code));
        }
        String date = str(row.get("date"));
        String slot = str(row.get("slot"));
        String collection = str(row.get("collection"));
        String createdAt = str(row.get("created_at"));
        Status status = Status.valueOf(str(row.get("status")));

        Map<String, Double> results = new LinkedHashMap<>();
        Object rawResults = row.get("results");
        if (rawResults instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getValue() instanceof Number n) {
                    results.put(str(e.getKey()), n.doubleValue());
                }
            }
        }
        return new Booking(id, name, age, gender, phone, testCodes, date, slot, collection, createdAt, status, results);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
