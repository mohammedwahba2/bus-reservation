package edu.busreservation.gui;

/** The screens reachable from the sidebar. */
public enum Route {
    DASHBOARD("Dashboard", "fth-grid"),
    STUDENTS("Students", "fth-users"),
    GOVERNORATES("Governorates", "fth-map-pin"),
    BUSES("Buses", "fth-truck"),
    TRIPS("Trip schedule", "fth-clock"),
    RESERVATIONS("Reservations", "fth-bookmark"),
    SEATS("Seat map", "fth-layout"),
    WAITING("Waiting list", "fth-list");

    private final String title;
    private final String icon;

    Route(String title, String icon) {
        this.title = title;
        this.icon = icon;
    }

    public String title() {
        return title;
    }

    public String icon() {
        return icon;
    }
}
