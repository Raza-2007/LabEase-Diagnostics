package lab.view;

/** HTML helpers. esc() must wrap every value that came from a user, so typed "<script>" shows as text. */
public final class Html {
    private Html() { }

    public static String esc(Object value) {
        if (value == null) return "";
        String s = value.toString();
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    /** Formats rupees, e.g. 1250 -> "₹1,250". */
    public static String rupees(int amount) {
        return "₹" + String.format("%,d", amount);
    }
}
