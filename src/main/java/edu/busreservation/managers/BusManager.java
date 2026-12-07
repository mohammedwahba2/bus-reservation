package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Trip;
import edu.busreservation.utils.AppException;
import edu.busreservation.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

/** Bus CRUD. */
public class BusManager {

    public static final int MAX_CAPACITY = 80;

    private final DatabaseConnection db;
    private final DataStore store;

    public BusManager(DatabaseConnection db, DataStore store) {
        this.db = db;
        this.store = store;
    }

    public Bus add(String busNumber, int capacity, BusStatus status) {
        String number = ValidationUtils.requireText("Bus number", busNumber, 20);
        requireCapacity(capacity);
        requireUniqueNumber(number, null);
        long id = db.insert("INSERT INTO buses(bus_number, capacity, status) VALUES (?,?,?)",
                number, capacity, status.name());
        Bus bus = new Bus((int) id, number, capacity, status);
        store.busIndex().insert(bus.getId(), bus);
        return bus;
    }

    public void update(Bus bus, String busNumber, int capacity, BusStatus status) {
        String number = ValidationUtils.requireText("Bus number", busNumber, 20);
        requireCapacity(capacity);
        requireUniqueNumber(number, bus);
        for (Trip t : tripsOf(bus)) {
            if (t.getCapacity() > capacity) {
                throw new AppException("Trip " + t.fullLabel() + " has " + t.getCapacity()
                        + " seats, which is more than the new bus capacity (" + capacity + ")");
            }
        }
        db.update("UPDATE buses SET bus_number = ?, capacity = ?, status = ? WHERE id = ?",
                number, capacity, status.name(), bus.getId());
        bus.setBusNumber(number);
        bus.setCapacity(capacity);
        bus.setStatus(status);
    }

    /** A bus can only be deleted when no trip uses it. */
    public void delete(Bus bus) {
        List<Trip> trips = tripsOf(bus);
        if (!trips.isEmpty()) {
            throw new AppException(bus.getBusNumber() + " is assigned to " + trips.size()
                    + " trip(s). Reassign or delete those trips first.");
        }
        db.update("DELETE FROM buses WHERE id = ?", bus.getId());
        store.busIndex().delete(bus.getId());
    }

    public List<Trip> tripsOf(Bus bus) {
        List<Trip> result = new ArrayList<>();
        for (Trip t : store.trips()) {
            if (t.getBus().getId() == bus.getId()) {
                result.add(t);
            }
        }
        return result;
    }

    public List<Bus> all() {
        return store.buses().toList();
    }

    private void requireCapacity(int capacity) {
        if (capacity < 1 || capacity > MAX_CAPACITY) {
            throw new AppException("Capacity must be between 1 and " + MAX_CAPACITY + " seats");
        }
    }

    private void requireUniqueNumber(String number, Bus except) {
        for (Bus b : store.buses()) {
            if (b != except && b.getBusNumber().equalsIgnoreCase(number)) {
                throw new AppException("Bus number " + number + " already exists");
            }
        }
    }
}
