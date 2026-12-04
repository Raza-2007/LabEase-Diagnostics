package lab.web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small helpers around the JDK's HttpExchange (one request + its response):
 * reading query strings / form posts / cookies, and sending HTML or redirects.
 */
public final class Http {
    private Http() { }

    /** Parsed form or query values. A key can repeat (e.g. several ticked checkboxes). */
    public static final class Params {
        private final Map<String, List<String>> map = new LinkedHashMap<>();

        public String get(String key) {
            List<String> v = map.get(key);
            return v == null || v.isEmpty() ? "" : v.get(0);
        }

        public List<String> all(String key) {
            return map.getOrDefault(key, List.of());
        }

        void add(String key, String value) {
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
        }
    }

    public static Params query(HttpExchange ex) {
        return parse(ex.getRequestURI().getRawQuery());
    }

    public static Params form(HttpExchange ex) throws IOException {
        byte[] body = ex.getRequestBody().readNBytes(100_000);   // limit size of a form post
        return parse(new String(body, StandardCharsets.UTF_8));
    }

    private static Params parse(String raw) {
        Params p = new Params();
        if (raw == null || raw.isEmpty()) return p;
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq);
            String v = eq < 0 ? "" : pair.substring(eq + 1);
            try {
                p.add(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ignored) {
                // malformed %-encoding: skip this pair
            }
        }
        return p;
    }

    public static String cookie(HttpExchange ex, String name) {
        List<String> headers = ex.getRequestHeaders().get("Cookie");
        if (headers == null) return null;
        for (String header : headers) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && kv[0].equals(name)) return kv[1];
            }
        }
        return null;
    }

    public static void html(HttpExchange ex, int status, String html) throws IOException {
        send(ex, status, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    public static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }

    /** "Post/Redirect/Get": after a form post we redirect, so refreshing the page doesn't resubmit it. */
    public static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(303, -1);
        ex.close();
    }
}
