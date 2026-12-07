package edu.busreservation.services;

import edu.busreservation.managers.DataStore;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Numbers shown on the dashboard. */
public class StatsService {

    /** Per-governorate figures for the dashboard chart. */
    public record GovernorateLoad(String name, int confirmed, int waiting) {
    }

    private final DataStore store;

    public StatsService(DataStore store) {
        this.store = store;
    }

    public int totalStudents() {
        return store.studentIndex().size();
    }

    public int totalBuses() {
        return store.busIndex().size();
    }

    public int totalTrips() {
        return store.tripIndex().size();
    }

    public int confirmedSeats() {
        int total = 0;
        for (Trip t : store.trips()) {
            total += t.confirmedCount();
        }
        return total;
    }

    public int waitingStudents() {
        int total = 0;
        for (Trip t : store.trips()) {
            total += t.waitingCount();
        }
        return total;
    }

    public int availableSeats() {
        int total = 0;
        for (Trip t : store.trips()) {
            total += t.availableSeats();
        }
        return total;
    }

    public int totalSeats() {
        int total = 0;
        for (Trip t : store.trips()) {
            total += t.getCapacity();
        }
        return total;
    }

    /** Reservations that still have at least one confirmed or waiting leg. */
    public int activeReservations() {
        int total = 0;
        for (Reservation r : store.reservationList()) {
            if (r.isActive()) {
                total++;
            }
        }
        return total;
    }

    /** Share of all seats that are taken, 0 to 1. */
    public double occupancy() {
        int seats = totalSeats();
        return seats == 0 ? 0 : (double) confirmedSeats() / seats;
    }

    public List<GovernorateLoad> loadByGovernorate() {
        List<GovernorateLoad> result = new ArrayList<>();
        for (var g : store.governorates()) {
            int confirmed = 0;
            int waiting = 0;
            for (Trip t : store.trips()) {
                if (t.getGovernorate().getId() == g.getId()) {
                    confirmed += t.confirmedCount();
                    waiting += t.waitingCount();
                }
            }
            result.add(new GovernorateLoad(g.getName(), confirmed, waiting));
        }
        return result;
    }

    /**
     * The next departures after the given time, earliest first. The trips are placed in a
     * BST keyed by minute-of-day, and the in-order traversal returns them already sorted.
     * When no departure is left today, the first ones of tomorrow are returned.
     */
    public List<Trip> upcomingDepartures(LocalTime now, int limit) {
        List<Trip> upcoming = collectSorted(now, true);
        boolean tomorrow = upcoming.isEmpty();
        if (tomorrow) {
            upcoming = collectSorted(now, false);
        }
        return upcoming.size() > limit ? new ArrayList<>(upcoming.subList(0, limit)) : upcoming;
    }

    /** True when upcomingDepartures had to fall back to tomorrow's schedule. */
    public boolean noMoreDeparturesToday(LocalTime now) {
        return collectSorted(now, true).isEmpty();
    }

    private List<Trip> collectSorted(LocalTime now, boolean onlyLater) {
        edu.busreservation.datastructures.MyBST<Integer, Trip> byTime = new edu.busreservation.datastructures.MyBST<>();
        for (Trip t : store.trips()) {
            if (t.getType() != TripType.DEPARTURE) {
                continue;
            }
            if (onlyLater && t.getTime().isBefore(now)) {
                continue;
            }
            int minutes = t.getTime().getHour() * 60 + t.getTime().getMinute();
            byTime.insert(minutes * 100_000 + t.getId(), t);
        }
        return byTime.inorderTraversal().toList();
    }
}
