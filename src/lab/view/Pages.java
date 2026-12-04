package lab.view;

import lab.model.Booking;
import lab.model.LabTest;
import lab.model.Parameter;
import lab.model.Status;
import lab.service.BookingService;
import lab.service.Catalog;
import lab.web.Http.Params;

import java.time.LocalDate;
import java.util.List;

import static lab.view.Html.esc;
import static lab.view.Html.rupees;
import static lab.view.Layout.alert;
import static lab.view.Layout.page;

/** Builds the HTML for every page. Each method returns a full page as a String. */
public final class Pages {
    public static final String[] SLOTS = {
            "07:00 - 08:00", "08:00 - 09:00", "09:00 - 10:00", "10:00 - 11:00",
            "11:00 - 12:00", "16:00 - 17:00", "17:00 - 18:00"
    };

    private Pages() { }

    // ------------------------------------------------------------------ public pages

    public static String home() {
        StringBuilder popular = new StringBuilder();
        for (String code : new String[]{"CBC", "LIPID", "TFT", "VITD"}) popular.append(testCard(Catalog.byCode(code), false));
        return page("Home", "home", """
                <section class="hero">
                  <div>
                    <h1>Book lab tests online.<br>Get your report without the wait.</h1>
                    <p class="lead">Choose your tests, pick a time slot, visit the lab or get a home collection,
                    and track your report with your booking ID.</p>
                    <div class="actions">
                      <a class="btn primary" href="/book">Book a Test</a>
                      <a class="btn" href="/track">Track my Report</a>
                    </div>
                  </div>
                  <div class="hero-card">
                    <div class="step"><span>1</span><div><b>Book</b><p>Pick tests, date &amp; slot</p></div></div>
                    <div class="step"><span>2</span><div><b>Sample</b><p>At the lab or at home</p></div></div>
                    <div class="step"><span>3</span><div><b>Report</b><p>View, print or save as PDF</p></div></div>
                  </div>
                </section>
                <h2>Popular tests</h2>
                <div class="grid">""" + popular + """
                </div>
                <p class="center"><a class="btn" href="/tests">See all tests &rarr;</a></p>
                """);
    }

    public static String tests() {
        StringBuilder cards = new StringBuilder();
        for (LabTest t : Catalog.all()) cards.append(testCard(t, true));
        return page("Tests", "tests", "<h1>Our tests</h1><p class=\"muted\">Prices include sample collection at the lab. "
                + "Home collection is free.</p><div class=\"grid\">" + cards + "</div>");
    }

    private static String testCard(LabTest t, boolean showParams) {
        StringBuilder sb = new StringBuilder("<div class=\"card test-card\">");
        sb.append("<div class=\"tag\">").append(esc(t.category())).append("</div>");
        sb.append("<h3>").append(esc(t.name())).append("</h3>");
        sb.append("<p class=\"muted small\">").append(esc(t.sample())).append(" &middot; Report: ")
          .append(esc(t.turnaround())).append(" &middot; ").append(t.parameters().size()).append(" parameter(s)</p>");
        if (showParams) {
            sb.append("<ul class=\"params\">");
            for (Parameter p : t.parameters()) sb.append("<li>").append(esc(p.name())).append("</li>");
            sb.append("</ul>");
        }
        sb.append("<div class=\"card-foot\"><span class=\"price\">").append(rupees(t.price())).append("</span>")
          .append("<a class=\"btn primary small\" href=\"/book?test=").append(esc(t.code())).append("\">Book</a></div>");
        return sb.append("</div>").toString();
    }

    /** The booking form. `form` holds earlier input, so a validation error doesn't wipe what was typed. */
    public static String book(Params form, String error) {
        List<String> chosen = form.all("test");
        StringBuilder tests = new StringBuilder();
        for (LabTest t : Catalog.all()) {
            tests.append("<label class=\"check-card\"><input type=\"checkbox\" name=\"test\" value=\"")
                 .append(esc(t.code())).append("\" data-price=\"").append(t.price()).append('"')
                 .append(chosen.contains(t.code()) ? " checked" : "").append("><span><b>")
                 .append(esc(t.name())).append("</b><small>").append(rupees(t.price())).append("</small></span></label>");
        }
        StringBuilder slots = new StringBuilder();
        for (String s : SLOTS) {
            slots.append("<option").append(s.equals(form.get("slot")) ? " selected" : "").append('>').append(s).append("</option>");
        }
        String gender = form.get("gender");
        String collection = form.get("collection").isEmpty() ? "Lab Visit" : form.get("collection");
        String date = form.get("date").isEmpty() ? LocalDate.now().plusDays(1).toString() : form.get("date");

        String body = "<h1>Book a test</h1>" + alert("error", error) + """
                <form method="post" action="/book" class="card form">
                  <h3>1. Choose tests</h3>
                  <div class="check-grid">""" + tests + """
                  </div>
                  <h3>2. Patient details</h3>
                  <div class="row">
                    <label>Full name<input name="name" required maxlength="60" value=\"""" + esc(form.get("name")) + """
                "></label>
                    <label>Age<input name="age" type="number" min="0" max="120" required value=\"""" + esc(form.get("age")) + """
                "></label>
                    <label>Gender<select name="gender" required>""" + option("", "Select", gender)
                + option("Female", "Female", gender) + option("Male", "Male", gender) + option("Other", "Other", gender) + """
                    </select></label>
                    <label>Phone (10 digits)<input name="phone" required pattern="[0-9 -]{10,13}" value=\"""" + esc(form.get("phone")) + """
                "></label>
                  </div>
                  <h3>3. Date, time &amp; collection</h3>
                  <div class="row">
                    <label>Date<input name="date" type="date" required min=\"""" + LocalDate.now() + "\" value=\"" + esc(date) + """
                "></label>
                    <label>Time slot<select name="slot" required>""" + slots + """
                    </select></label>
                    <div class="radios"><span>Collection</span>""" + radio("Lab Visit", collection) + radio("Home Collection", collection) + """
                    </div>
                  </div>
                  <div class="total-bar">
                    <span>Total: <b id="total">₹0</b></span>
                    <button class="btn primary" type="submit">Confirm Booking</button>
                  </div>
                </form>
                <script>
                  // Live total: add up data-price of every ticked test.
                  const boxes = document.querySelectorAll('input[name=test]');
                  function updateTotal() {
                    let sum = 0;
                    boxes.forEach(b => { if (b.checked) sum += Number(b.dataset.price); });
                    document.getElementById('total').textContent = '₹' + sum.toLocaleString('en-IN');
                  }
                  boxes.forEach(b => b.addEventListener('change', updateTotal));
                  updateTotal();
                </script>
                """;
        return page("Book a Test", "book", body);
    }

    private static String option(String value, String label, String selected) {
        return "<option value=\"" + esc(value) + "\"" + (value.equals(selected) ? " selected" : "") + ">" + esc(label) + "</option>";
    }

    private static String radio(String value, String selected) {
        return "<label class=\"radio\"><input type=\"radio\" name=\"collection\" value=\"" + esc(value) + "\""
                + (value.equals(selected) ? " checked" : "") + "> " + esc(value) + "</label>";
    }

    public static String bookingConfirmed(Booking b, BookingService service) {
        return page("Booking Confirmed", "book", "<div class=\"card narrow\">"
                + "<div class=\"success-icon\">&#10003;</div>"
                + "<h1 class=\"center\">Booking confirmed</h1>"
                + "<p class=\"center muted\">Save your booking ID. You'll need it with your phone number to see your report.</p>"
                + "<div class=\"booking-id\">" + esc(b.id()) + "</div>"
                + bookingSummary(b, service)
                + "<p class=\"center\"><a class=\"btn primary\" href=\"/track\">Track this booking</a> "
                + "<a class=\"btn\" href=\"/\">Back to home</a></p></div>");
    }

    private static String bookingSummary(Booking b, BookingService service) {
        StringBuilder rows = new StringBuilder();
        for (LabTest t : service.testsFor(b)) {
            rows.append("<tr><td>").append(esc(t.name())).append("</td><td class=\"right\">").append(rupees(t.price())).append("</td></tr>");
        }
        return "<table class=\"kv\">"
                + "<tr><th>Patient</th><td>" + esc(b.name()) + " (" + b.age() + ", " + esc(b.gender()) + ")</td></tr>"
                + "<tr><th>Phone</th><td>" + esc(b.phone()) + "</td></tr>"
                + "<tr><th>Date &amp; slot</th><td>" + esc(b.date()) + ", " + esc(b.slot()) + "</td></tr>"
                + "<tr><th>Collection</th><td>" + esc(b.collection()) + "</td></tr>"
                + "<tr><th>Status</th><td>" + badge(b.status()) + "</td></tr></table>"
                + "<table class=\"table\"><tr><th>Test</th><th class=\"right\">Price</th></tr>" + rows
                + "<tr class=\"total-row\"><td>Total</td><td class=\"right\">" + rupees(service.total(b)) + "</td></tr></table>";
    }

    public static String track(String id, String phone, Booking found, BookingService service, String error) {
        StringBuilder sb = new StringBuilder("<h1>Track your booking</h1>");
        sb.append("<form method=\"post\" action=\"/track\" class=\"card form inline-form\">")
          .append("<label>Booking ID<input name=\"id\" placeholder=\"LAB-1001\" required value=\"").append(esc(id)).append("\"></label>")
          .append("<label>Phone number<input name=\"phone\" required value=\"").append(esc(phone)).append("\"></label>")
          .append("<button class=\"btn primary\" type=\"submit\">Check status</button></form>");
        sb.append(alert("error", error));
        if (found != null) {
            sb.append("<div class=\"card\"><div class=\"card-head\"><h2>").append(esc(found.id())).append("</h2>")
              .append(badge(found.status())).append("</div>").append(timeline(found.status()))
              .append(bookingSummary(found, service));
            if (found.status() == Status.REPORT_READY) {
                sb.append("<form method=\"post\" action=\"/report\" class=\"center\">")
                  .append("<input type=\"hidden\" name=\"id\" value=\"").append(esc(found.id())).append("\">")
                  .append("<input type=\"hidden\" name=\"phone\" value=\"").append(esc(found.phone())).append("\">")
                  .append("<button class=\"btn primary\" type=\"submit\">View Report</button></form>");
            } else {
                sb.append("<p class=\"muted center\">Your report will be available here once the lab has entered the results.</p>");
            }
            sb.append("</div>");
        }
        return page("Track & Report", "track", sb.toString());
    }

    private static String timeline(Status current) {
        StringBuilder sb = new StringBuilder("<div class=\"timeline\">");
        for (Status s : Status.values()) {
            boolean done = s.ordinal() <= current.ordinal();
            sb.append("<div class=\"tl-step").append(done ? " done" : "").append("\"><span></span>").append(s.label()).append("</div>");
        }
        return sb.append("</div>").toString();
    }

    // ------------------------------------------------------------------ report

    public static String report(Booking b, BookingService service, boolean staffView) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"no-print report-actions\">")
          .append(staffView ? "<a class=\"btn\" href=\"/staff\">&larr; Dashboard</a>" : "<a class=\"btn\" href=\"/track\">&larr; Back</a>")
          .append("<button class=\"btn primary\" onclick=\"window.print()\">Print / Save as PDF</button></div>");
        sb.append("<article class=\"report\">");
        sb.append("<header class=\"report-head\"><div><div class=\"report-brand\"><span class=\"logo\">+</span>")
          .append(Layout.LAB_NAME).append("</div><div class=\"muted small\">Diagnostic Laboratory &middot; "
                  + "Demo address, Sample City</div></div>")
          .append("<div class=\"report-title\">LABORATORY REPORT</div></header>");
        sb.append("<div class=\"report-meta\">")
          .append(meta("Patient", esc(b.name()))).append(meta("Age / Gender", b.age() + " / " + esc(b.gender())))
          .append(meta("Booking ID", esc(b.id()))).append(meta("Phone", esc(b.phone())))
          .append(meta("Sample date",esc(b.date()) + ", " + esc(b.slot()))).append(meta("Collection", esc(b.collection())))
          .append(meta("Booked at", esc(b.createdAt()))).append(meta("Reported on", LocalDate.now().toString()))
          .append("</div>");

        int abnormal = 0;
        for (LabTest t : service.testsFor(b)) {
            sb.append("<h3 class=\"report-test\">").append(esc(t.name())).append(" <small>").append(esc(t.sample())).append("</small></h3>");
            sb.append("<table class=\"table report-table\"><tr><th>Parameter</th><th>Result</th><th>Unit</th>"
                    + "<th>Reference range</th><th>Flag</th></tr>");
            for (Parameter p : t.parameters()) {
                Double v = b.results().get(p.name());
                String flag = v == null ? "" : p.flag(v);
                if (!flag.equals("NORMAL") && !flag.isEmpty()) abnormal++;
                sb.append("<tr class=\"").append(flag.toLowerCase()).append("\"><td>").append(esc(p.name())).append("</td>")
                  .append("<td class=\"result\">").append(v == null ? "-" : Parameter.fmt(v)).append("</td>")
                  .append("<td>").append(esc(p.unit())).append("</td><td>").append(p.range()).append("</td>")
                  .append("<td>").append(flagChip(flag)).append("</td></tr>");
            }
            sb.append("</table>");
        }
        sb.append("<div class=\"report-summary\">").append(abnormal == 0
                ? "All parameters are within the reference range."
                : abnormal + " parameter(s) outside the reference range are highlighted. Please consult your doctor.")
          .append("</div>");
        sb.append("<footer class=\"report-foot\"><div>This is a computer-generated report from a student demo application "
                + "and is not valid for medical use.</div><div class=\"sign\">Lab Pathologist<br><span class=\"muted small\">"
                + "Authorised signatory</span></div></footer>");
        sb.append("</article>");
        return page("Report " + b.id(), staffView ? "staff" : "track", sb.toString());
    }

    private static String meta(String label, String value) {
        return "<div><span>" + label + "</span><b>" + value + "</b></div>";
    }

    private static String flagChip(String flag) {
        return switch (flag) {
            case "LOW" -> "<span class=\"chip low\">&darr; Low</span>";
            case "HIGH" -> "<span class=\"chip high\">&uarr; High</span>";
            case "NORMAL" -> "<span class=\"chip normal\">Normal</span>";
            default -> "";
        };
    }

    public static String badge(Status s) {
        return "<span class=\"badge " + s.name().toLowerCase() + "\">" + s.label() + "</span>";
    }

    // ------------------------------------------------------------------ staff pages

    public static String staffLogin(String error) {
        return page("Staff Login", "staff", "<div class=\"card narrow\"><h1>Lab staff login</h1>" + alert("error", error)
                + "<form method=\"post\" action=\"/staff/login\" class=\"form\">"
                + "<label>Staff PIN<input name=\"pin\" type=\"password\" required autofocus></label>"
                + "<button class=\"btn primary\" type=\"submit\">Log in</button></form>"
                + "<p class=\"muted small\">Demo PIN: <code>1234</code></p></div>");
    }

    public static String staffDashboard(List<Booking> all, BookingService service, String filter, String message, String error) {
        int booked = 0, collected = 0, ready = 0;
        for (Booking b : all) {
            switch (b.status()) {
                case BOOKED -> booked++;
                case SAMPLE_COLLECTED -> collected++;
                case REPORT_READY -> ready++;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"card-head\"><h1>Lab dashboard</h1><form method=\"post\" action=\"/staff/logout\">"
                + "<button class=\"btn small\">Log out</button></form></div>");
        sb.append(alert("ok", message)).append(alert("error", error));
        sb.append("<div class=\"stats\">")
          .append(stat("All bookings", all.size(), "", filter)).append(stat("Booked", booked, "BOOKED", filter))
          .append(stat("Sample collected", collected, "SAMPLE_COLLECTED", filter)).append(stat("Report ready", ready, "REPORT_READY", filter))
          .append("</div>");

        sb.append("<div class=\"card table-wrap\"><table class=\"table\"><tr><th>ID</th><th>Patient</th><th>Tests</th>"
                + "<th>Date &amp; slot</th><th>Collection</th><th>Amount</th><th>Status</th><th>Action</th></tr>");
        int shown = 0;
        for (Booking b : all) {
            if (!filter.isEmpty() && !b.status().name().equals(filter)) continue;
            shown++;
            sb.append("<tr><td><b>").append(esc(b.id())).append("</b></td><td>").append(esc(b.name()))
              .append("<div class=\"muted small\">").append(b.age()).append(", ").append(esc(b.gender())).append(" &middot; ")
              .append(esc(b.phone())).append("</div></td><td>").append(esc(String.join(", ", b.testCodes()))).append("</td>")
              .append("<td>").append(esc(b.date())).append("<div class=\"muted small\">").append(esc(b.slot())).append("</div></td>")
              .append("<td>").append(esc(b.collection())).append("</td><td>").append(rupees(service.total(b))).append("</td>")
              .append("<td>").append(badge(b.status())).append("</td><td>").append(action(b)).append("</td></tr>");
        }
        if (shown == 0) sb.append("<tr><td colspan=\"8\" class=\"center muted\">No bookings here yet.</td></tr>");
        sb.append("</table></div>");
        return page("Lab Dashboard", "staff", sb.toString());
    }

    private static String stat(String label, int count, String key, String filter) {
        return "<a class=\"stat" + (key.equals(filter) ? " active" : "") + "\" href=\"/staff" + (key.isEmpty() ? "" : "?status=" + key)
                + "\"><b>" + count + "</b><span>" + label + "</span></a>";
    }

    private static String action(Booking b) {
        String id = esc(b.id());
        return switch (b.status()) {
            case BOOKED -> "<form method=\"post\" action=\"/staff/collect\"><input type=\"hidden\" name=\"id\" value=\"" + id
                    + "\"><button class=\"btn small\">Mark collected</button></form>";
            case SAMPLE_COLLECTED -> "<a class=\"btn primary small\" href=\"/staff/results?id=" + id + "\">Enter results</a>";
            case REPORT_READY -> "<a class=\"btn primary small\" href=\"/report?id=" + id + "\">View report</a> "
                    + "<a class=\"link small\" href=\"/staff/results?id=" + id + "\">Edit</a>";
        };
    }

    /** Result-entry form: one input per parameter, grouped by test, with unit and range as hints. */
    public static String results(Booking b, BookingService service, Params previous, String error) {
        StringBuilder sb = new StringBuilder("<h1>Enter results &middot; " + esc(b.id()) + "</h1>");
        sb.append("<p class=\"muted\">").append(esc(b.name())).append(" &middot; ").append(b.age()).append(", ")
          .append(esc(b.gender())).append("</p>").append(alert("error", error));
        sb.append("<form method=\"post\" action=\"/staff/results\" class=\"card form\">")
          .append("<input type=\"hidden\" name=\"id\" value=\"").append(esc(b.id())).append("\">");
        for (LabTest t : service.testsFor(b)) {
            sb.append("<h3>").append(esc(t.name())).append("</h3><div class=\"row\">");
            for (Parameter p : t.parameters()) {
                String value = previous != null ? previous.get(p.name())
                        : b.results().containsKey(p.name()) ? Parameter.fmt(b.results().get(p.name())) : "";
                sb.append("<label>").append(esc(p.name())).append(" <small class=\"muted\">(").append(esc(p.unit()))
                  .append(p.unit().isEmpty() ? "" : ", ").append("normal ").append(p.range()).append(")</small>")
                  .append("<input name=\"").append(esc(p.name())).append("\" inputmode=\"decimal\" required value=\"")
                  .append(esc(value)).append("\"></label>");
            }
            sb.append("</div>");
        }
        sb.append("<div class=\"total-bar\"><a class=\"btn\" href=\"/staff\">Cancel</a>"
                + "<button class=\"btn primary\" type=\"submit\">Save &amp; generate report</button></div></form>");
        return page("Enter Results", "staff", sb.toString());
    }

    public static String error(int code, String message) {
        return page("Error", "", "<div class=\"card narrow center\"><h1>" + code + "</h1><p>" + esc(message)
                + "</p><a class=\"btn primary\" href=\"/\">Go home</a></div>");
    }
}
