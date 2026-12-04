package lab.view;

import static lab.view.Html.esc;

/** The shared page frame: header with navigation, main content area, footer. */
public final class Layout {
    public static final String LAB_NAME = "LabEase Diagnostics";

    private Layout() { }

    public static String page(String title, String active, String body) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s | %s</title>
                  <link rel="stylesheet" href="/style.css">
                </head>
                <body>
                  <header class="topbar no-print">
                    <div class="wrap topbar-inner">
                      <a class="brand" href="/"><span class="logo">+</span>%s</a>
                      <nav>%s</nav>
                    </div>
                  </header>
                  <main class="wrap">%s</main>
                  <footer class="no-print">
                    <div class="wrap">%s &middot; Diagnostic Laboratory Test Booking &amp; Report Generator &middot; built with plain Java 17</div>
                  </footer>
                </body>
                </html>
                """.formatted(esc(title), LAB_NAME, LAB_NAME, nav(active), body, LAB_NAME);
    }

    private static String nav(String active) {
        String[][] items = {
                {"home", "/", "Home"},
                {"tests", "/tests", "Tests"},
                {"book", "/book", "Book a Test"},
                {"track", "/track", "Track &amp; Report"},
                {"about", "/about", "About"},
                {"staff", "/staff", "Lab Staff"},
        };
        StringBuilder sb = new StringBuilder();
        for (String[] item : items) {
            sb.append("<a href=\"").append(item[1]).append('"')
              .append(item[0].equals(active) ? " class=\"active\"" : "")
              .append(item[0].equals("staff") ? " data-staff" : "")
              .append('>').append(item[2]).append("</a>");
        }
        return sb.toString();
    }

    public static String alert(String kind, String message) {
        if (message == null || message.isEmpty()) return "";
        return "<div class=\"alert " + kind + "\">" + esc(message) + "</div>";
    }
}
