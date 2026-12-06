package lab.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import lab.model.Booking;
import lab.model.Status;
import lab.service.BookingService;
import lab.view.AboutPage;
import lab.view.Pages;
import lab.web.Http.Params;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Receives every HTTP request and decides which page or action handles it, based on the
 * method (GET/POST) and the path. Staff URLs check the login cookie first.
 */
public class Router implements HttpHandler {
    private static final String DEFAULT_STAFF_PIN = "1234";
    private static final String COOKIE = "staff_session";

    private final BookingService service;
    private final Path staticDir;
    private final String staffPin;
    /** Random token given to the browser after a correct PIN; regenerated each time the app starts. */
    private final String staffToken = newToken();

    private static String newToken() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public Router(BookingService service, Path staticDir) {
        this(service, staticDir, DEFAULT_STAFF_PIN);
    }

    public Router(BookingService service, Path staticDir, String staffPin) {
        this.service = service;
        this.staticDir = staticDir;
        this.staffPin = (staffPin == null || staffPin.isBlank()) ? DEFAULT_STAFF_PIN : staffPin.trim();
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        try {
            if (path.startsWith("/staff") && !path.equals("/staff/login") && !isStaff(ex)) {
                Http.redirect(ex, "/staff/login");
                return;
            }
            switch (method + " " + path) {
                case "GET /" -> Http.html(ex, 200, Pages.home());
                case "GET /tests" -> Http.html(ex, 200, Pages.tests());
                case "GET /book" -> Http.html(ex, 200, Pages.book(Http.query(ex), null));
                case "POST /book" -> bookSubmit(ex);
                case "GET /track" -> Http.html(ex, 200, Pages.track("", "", null, service, null));
                case "POST /track" -> trackSubmit(ex);
                case "GET /report", "POST /report" -> report(ex, method);
                case "GET /about" -> Http.html(ex, 200, AboutPage.render());
                case "GET /style.css" -> css(ex);

                case "GET /staff/login" -> Http.html(ex, 200, Pages.staffLogin(null));
                case "POST /staff/login" -> staffLogin(ex);
                case "POST /staff/logout" -> staffLogout(ex);
                case "GET /staff" -> dashboard(ex);
                case "POST /staff/collect" -> collect(ex);
                case "GET /staff/results" -> resultsForm(ex);
                case "POST /staff/results" -> resultsSubmit(ex);

                default -> Http.html(ex, 404, Pages.error(404, "Page not found."));
            }
        } catch (Exception e) {
            e.printStackTrace();
            Http.html(ex, 500, Pages.error(500, "Something went wrong. Please try again."));
        }
    }

    // ---------- patient actions ----------

    private void bookSubmit(HttpExchange ex) throws IOException {
        Params f = Http.form(ex);
        try {
            Booking b = service.create(f.get("name"), f.get("age"), f.get("gender"), f.get("phone"),
                    f.all("test"), f.get("date"), f.get("slot"), f.get("collection"));
            Http.html(ex, 200, Pages.bookingConfirmed(b, service));
        } catch (IllegalArgumentException e) {
            Http.html(ex, 400, Pages.book(f, e.getMessage()));
        }
    }

    private void trackSubmit(HttpExchange ex) throws IOException {
        Params f = Http.form(ex);
        Booking b = patientBooking(f.get("id"), f.get("phone"));
        String error = b == null ? "No booking matches that ID and phone number." : null;
        Http.html(ex, 200, Pages.track(f.get("id"), f.get("phone"), b, service, error));
    }

    /** Staff can open any report by link; patients must post their booking ID + phone. */
    private void report(HttpExchange ex, String method) throws IOException {
        Booking b;
        boolean staff = isStaff(ex);
        if (method.equals("GET")) {
            if (!staff) {
                Http.redirect(ex, "/track");
                return;
            }
            b = service.find(Http.query(ex).get("id"));
        } else {
            Params f = Http.form(ex);
            b = patientBooking(f.get("id"), f.get("phone"));
        }
        if (b == null || b.status() != Status.REPORT_READY) {
            Http.html(ex, 404, Pages.error(404, "Report not available yet."));
            return;
        }
        Http.html(ex, 200, Pages.report(b, service, staff && method.equals("GET")));
    }

    private Booking patientBooking(String id, String phone) {
        Booking b = service.find(id);
        String digits = phone == null ? "" : phone.replaceAll("[\\s-]", "");
        return b != null && b.phone().equals(digits) ? b : null;
    }

    // ---------- staff actions ----------

    private void staffLogin(HttpExchange ex) throws IOException {
        if (staffPin.equals(Http.form(ex).get("pin"))) {
            ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=" + staffToken + "; Path=/; HttpOnly; SameSite=Strict");
            Http.redirect(ex, "/staff");
        } else {
            Http.html(ex, 401, Pages.staffLogin("Incorrect PIN."));
        }
    }

    private void staffLogout(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=; Path=/; Max-Age=0");
        Http.redirect(ex, "/");
    }

    private void dashboard(HttpExchange ex) throws IOException {
        Params q = Http.query(ex);
        String filter = q.get("status");
        try {
            if (!filter.isEmpty()) Status.valueOf(filter);
        } catch (IllegalArgumentException e) {
            filter = "";
        }
        Http.html(ex, 200, Pages.staffDashboard(service.all(), service, filter, q.get("msg"), q.get("err")));
    }

    private void collect(HttpExchange ex) throws IOException {
        String id = Http.form(ex).get("id");
        try {
            service.markCollected(id);
            Http.redirect(ex, "/staff?msg=" + enc("Sample collected for " + id + "."));
        } catch (IllegalArgumentException | IllegalStateException e) {
            Http.redirect(ex, "/staff?err=" + enc(e.getMessage()));
        }
    }

    private void resultsForm(HttpExchange ex) throws IOException {
        Booking b = service.find(Http.query(ex).get("id"));
        if (b == null || b.status() == Status.BOOKED) {
            Http.redirect(ex, "/staff?err=" + enc("That booking isn't ready for results."));
            return;
        }
        Http.html(ex, 200, Pages.results(b, service, null, null));
    }

    private void resultsSubmit(HttpExchange ex) throws IOException {
        Params f = Http.form(ex);
        Booking b = service.find(f.get("id"));
        if (b == null) {
            Http.redirect(ex, "/staff?err=" + enc("Booking not found."));
            return;
        }
        Map<String, String> values = new HashMap<>();   // parameter name -> typed value
        for (var p : service.parametersFor(b)) values.put(p.name(), f.get(p.name()));
        try {
            service.saveResults(b.id(), values);
            Http.redirect(ex, "/report?id=" + enc(b.id()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            Http.html(ex, 400, Pages.results(b, service, f, e.getMessage()));
        }
    }

    // ---------- helpers ----------

    private boolean isStaff(HttpExchange ex) {
        return staffToken.equals(Http.cookie(ex, COOKIE));
    }

    private void css(HttpExchange ex) throws IOException {
        Http.send(ex, 200, "text/css; charset=utf-8", Files.readAllBytes(staticDir.resolve("style.css")));
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
