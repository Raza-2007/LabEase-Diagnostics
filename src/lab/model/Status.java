package lab.model;

/** The life-cycle of a booking. It only ever moves forward: BOOKED -> SAMPLE_COLLECTED -> REPORT_READY. */
public enum Status {
    BOOKED("Booked"),
    SAMPLE_COLLECTED("Sample Collected"),
    REPORT_READY("Report Ready");

    private final String label;

    Status(String label) { this.label = label; }

    public String label() { return label; }
}
