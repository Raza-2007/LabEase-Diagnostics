package lab.model;

/**
 * One measured value inside a test, e.g. "Hemoglobin" in a CBC, with its normal (reference) range.
 * A Java "record" is a compact, immutable data class: fields, constructor, getters, equals and
 * toString are generated for us.
 */
public record Parameter(String name, String unit, double low, double high) {

    /** Compares a result against the reference range: LOW, NORMAL or HIGH. */
    public String flag(double value) {
        if (value < low) return "LOW";
        if (value > high) return "HIGH";
        return "NORMAL";
    }

    /** Human-readable range, e.g. "13 - 17". */
    public String range() {
        return fmt(low) + " - " + fmt(high);
    }

    public static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
