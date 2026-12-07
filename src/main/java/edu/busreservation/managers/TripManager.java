package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Booking;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.UndoManager;
import edu.busreservation.services.WaitingListService;
import edu.busreservation.utils.AppException;
import edu.busreservation.utils.TimeUtils;
import edu.busreservation.utils.ValidationUtils;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Trip (schedule) CRUD. Trips are indexed in a BST by id. */
public class TripManager {

    private final DatabaseConnection db;
    private final DataStore store;
    private final WaitingListService waitingList;
    private final UndoManager undo;

    public TripManager(DatabaseConnection db, DataStore store, WaitingListService waitingList, UndoManager undo) {
        this.db = db;
        this.store = store;
        this.waitingList = waitingList;
        this.undo = undo;
    }

    public Trip add(Governorate governorate, Bus bus, TripType type, LocalTime time, int capacity) {
        ValidationUtils.requireSelection("a governorate", governorate);
        ValidationUtils.requireSelection("a bus", bus);
        ValidationUtils.requireSelection("a trip type", type);
        ValidationUtils.requireSelection("a time", time);
        validate(null, governorate, bus, type, time, capacity);
        long id = db.insert("INSERT INTO trips(governorate_id, bus_id, trip_type, trip_time, capacity) VALUES (?,?,?,?,?)",
                governorate.getId(), bus.getId(), type.name(), TimeUtils.store(time), capacity);
        Trip trip = new Trip((int) id, governorate, bus, type, time, capacity);
        store.tripIndex().insert(trip.getId(), trip);
        return trip;
    }

    /**
     * Changes bus, time and capacity of a trip. The governorate and the direction of
     * a trip never change (create a new trip instead). When the capacity grows, waiting
     * students are promoted into the new seats and returned so the screen can announce it.
     */
    public List<Booking> update(Trip trip, Bus bus, LocalTime time, int capacity) {
        ValidationUtils.requireSelection("a bus", bus);
        ValidationUtils.requireSelection("a time", time);
        validate(trip, trip.getGovernorate(), bus, trip.getType(), time, capacity);
        if (capacity < trip.getSeats().highestOccupied()) {
            throw new AppException("Seat " + trip.getSeats().highestOccupied()
                    + " is occupied, so the capacity cannot be lower than that");
        }
        List<Booking> promoted = db.inTransaction(() -> {
            db.update("UPDATE trips SET bus_id = ?, trip_time = ?, capacity = ? WHERE id = ?",
                    bus.getId(), TimeUtils.store(time), capacity, trip.getId());
            trip.setBus(bus);
            trip.setTime(time);
            if (capacity != trip.getCapacity()) {
                trip.resizeSeats(capacity);
            }
            return waitingList.promoteWhileSeatsAvailable(trip);
        });
        undo.clear();
        return promoted;
    }

    /** A trip can only be deleted when nobody is confirmed or waiting on it. */
    public void delete(Trip trip) {
        if (trip.confirmedCount() > 0 || trip.waitingCount() > 0) {
            throw new AppException("This trip has " + trip.confirmedCount() + " confirmed and "
                    + trip.waitingCount() + " waiting student(s). Cancel or move their reservations first.");
        }
        db.runInTransaction(() -> {
            db.update("DELETE FROM trip_reservations WHERE trip_id = ?", trip.getId());
            db.update("DELETE FROM trips WHERE id = ?", trip.getId());
        });
        store.loadAll();
        undo.clear();
    }

    public List<Trip> all() {
        return store.trips().toList();
    }

    /** Trips of one governorate and direction, earliest first. */
    public List<Trip> find(Governorate governorate, TripType type) {
        List<Trip> result = new ArrayList<>();
        for (Trip t : store.trips()) {
            boolean sameGov = governorate == null || t.getGovernorate().getId() == governorate.getId();
            boolean sameType = type == null || t.getType() == type;
            if (sameGov && sameType) {
                result.add(t);
            }
        }
        result.sort((a, b) -> a.getTime().compareTo(b.getTime()));
        return result;
    }

    private void validate(Trip self, Governorate governorate, Bus bus, TripType type, LocalTime time, int capacity) {
        if (bus.getStatus() != BusStatus.AVAILABLE) {
            throw new AppException("Bus " + bus.getBusNumber() + " is under maintenance and cannot be assigned");
        }
        if (capacity < 1) {
            throw new AppException("Capacity must be at least 1 seat");
        }
        if (capacity > bus.getCapacity()) {
            throw new AppException("Capacity (" + capacity + ") cannot exceed the bus capacity ("
                    + bus.getCapacity() + " seats)");
        }
        for (Trip t : store.trips()) {
            if (t == self) {
                continue;
            }
            if (t.getGovernorate().getId() == governorate.getId() && t.getType() == type && t.getTime().equals(time)) {
                throw new AppException(governorate.getName() + " already has a " + type.label().toLowerCase()
                        + " trip at " + TimeUtils.display(time));
            }
            if (t.getBus().getId() == bus.getId() && t.getTime().equals(time)) {
                throw new AppException("Bus " + bus.getBusNumber() + " is already assigned to another trip at "
                        + TimeUtils.display(time));
            }
        }
    }
}
