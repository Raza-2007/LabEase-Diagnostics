package lab.service;

import lab.model.LabTest;
import lab.model.Parameter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The lab's fixed menu of tests. Kept in code (not a file) because it rarely changes.
 * Reference ranges are typical adult values, simplified for this demo.
 */
public final class Catalog {
    private static final Map<String, LabTest> TESTS = new LinkedHashMap<>();

    static {
        add(new LabTest("CBC", "Complete Blood Count", "Haematology", 350, "Blood (EDTA)", "Same day", List.of(
                new Parameter("Hemoglobin", "g/dL", 12.0, 17.0),
                new Parameter("WBC Count", "x10^3/uL", 4.0, 11.0),
                new Parameter("Platelet Count", "x10^3/uL", 150, 450),
                new Parameter("RBC Count", "x10^6/uL", 4.2, 5.9))));
        add(new LabTest("LIPID", "Lipid Profile", "Biochemistry", 600, "Blood (fasting)", "Same day", List.of(
                new Parameter("Total Cholesterol", "mg/dL", 125, 200),
                new Parameter("HDL Cholesterol", "mg/dL", 40, 60),
                new Parameter("LDL Cholesterol", "mg/dL", 50, 130),
                new Parameter("Triglycerides", "mg/dL", 50, 150))));
        add(new LabTest("BSF", "Blood Sugar (Fasting)", "Biochemistry", 120, "Blood (fasting)", "4 hours", List.of(
                new Parameter("Fasting Glucose", "mg/dL", 70, 100))));
        add(new LabTest("TFT", "Thyroid Profile (T3, T4, TSH)", "Endocrinology", 550, "Blood", "Next day", List.of(
                new Parameter("T3", "ng/dL", 80, 200),
                new Parameter("T4", "ug/dL", 5.0, 12.0),
                new Parameter("TSH", "uIU/mL", 0.4, 4.0))));
        add(new LabTest("LFT", "Liver Function Test", "Biochemistry", 700, "Blood", "Same day", List.of(
                new Parameter("Total Bilirubin", "mg/dL", 0.3, 1.2),
                new Parameter("SGOT (AST)", "U/L", 5, 40),
                new Parameter("SGPT (ALT)", "U/L", 7, 56),
                new Parameter("Albumin", "g/dL", 3.5, 5.0))));
        add(new LabTest("KFT", "Kidney Function Test", "Biochemistry", 650, "Blood", "Same day", List.of(
                new Parameter("Urea", "mg/dL", 15, 40),
                new Parameter("Creatinine", "mg/dL", 0.6, 1.3),
                new Parameter("Uric Acid", "mg/dL", 3.5, 7.2))));
        add(new LabTest("VITD", "Vitamin D (25-OH)", "Immunoassay", 1200, "Blood", "Next day", List.of(
                new Parameter("Vitamin D (25-OH)", "ng/mL", 30, 100))));
        add(new LabTest("URINE", "Urine Routine", "Clinical Pathology", 200, "Urine", "Same day", List.of(
                new Parameter("pH", "", 4.5, 8.0),
                new Parameter("Specific Gravity", "", 1.005, 1.030),
                new Parameter("Pus Cells", "/hpf", 0, 5))));
    }

    private Catalog() { }

    private static void add(LabTest t) { TESTS.put(t.code(), t); }

    public static List<LabTest> all() { return List.copyOf(TESTS.values()); }

    /** Returns the test for a code, or null if there is no such test. */
    public static LabTest byCode(String code) { return TESTS.get(code); }
}
