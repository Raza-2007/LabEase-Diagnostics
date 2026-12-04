package lab.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A patient's booking. Patient details are fixed when booked; status and results change
 * as the lab processes the sample, so those two fields are mutable.
 */
public class Booking {
    private final String id;
    private final String name;
    private final int age;
    private final String gender;
    private final String phone;
    private final List<String> testCodes;
    private final String date;
    private final String slot;
    private final String collection;
    private final String createdAt;
    private Status status;
    private final Map<String, Double> results;   // parameter name -> measured value

    public Booking(String id, String name, int age, String gender, String phone, List<String> testCodes,
                   String date, String slot, String collection, String createdAt,
                   Status status, Map<String, Double> results) {
        this.id = id;
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.phone = phone;
        this.testCodes = List.copyOf(testCodes);
        this.date = date;
        this.slot = slot;
        this.collection = collection;
        this.createdAt = createdAt;
        this.status = status;
        this.results = new LinkedHashMap<>(results);
    }

    public String id() { return id; }
    public String name() { return name; }
    public int age() { return age; }
    public String gender() { return gender; }
    public String phone() { return phone; }
    public List<String> testCodes() { return testCodes; }
    public String date() { return date; }
    public String slot() { return slot; }
    public String collection() { return collection; }
    public String createdAt() { return createdAt; }
    public Status status() { return status; }
    public Map<String, Double> results() { return results; }

    public void setStatus(Status status) { this.status = status; }
}
