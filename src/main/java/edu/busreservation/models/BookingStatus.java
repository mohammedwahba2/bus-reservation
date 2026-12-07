package edu.busreservation.models;

public enum BookingStatus {
    CONFIRMED("Confirmed"),
    WAITING("Waiting"),
    CANCELLED("Cancelled");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
