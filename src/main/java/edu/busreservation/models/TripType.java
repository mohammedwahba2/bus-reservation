package edu.busreservation.models;

/** Direction of a trip. A reservation has one departure leg and one return leg. */
public enum TripType {
    DEPARTURE("Departure"),
    RETURN("Return");

    private final String label;

    TripType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
