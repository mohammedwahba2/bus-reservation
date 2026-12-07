package edu.busreservation.models;

public enum BusStatus {
    AVAILABLE("Available"),
    MAINTENANCE("Maintenance");

    private final String label;

    BusStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
