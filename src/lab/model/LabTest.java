package lab.model;

import java.util.List;

/** A test offered by the lab (e.g. "Complete Blood Count"), with its price and parameters. */
public record LabTest(String code, String name, String category, int price,
                      String sample, String turnaround, List<Parameter> parameters) {
}
