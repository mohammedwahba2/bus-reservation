package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.utils.AppException;
import edu.busreservation.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

/** Governorate / city CRUD. */
public class GovernorateManager {

    private final DatabaseConnection db;
    private final DataStore store;

    public GovernorateManager(DatabaseConnection db, DataStore store) {
        this.db = db;
        this.store = store;
    }

    public Governorate add(String name) {
        String clean = ValidationUtils.requireText("Governorate name", name, 60);
        requireUniqueName(clean, null);
        long id = db.insert("INSERT INTO governorates(name) VALUES (?)", clean);
        Governorate g = new Governorate((int) id, clean);
        store.governorateIndex().insert(g.getId(), g);
        return g;
    }

    public void rename(Governorate governorate, String name) {
        String clean = ValidationUtils.requireText("Governorate name", name, 60);
        requireUniqueName(clean, governorate);
        db.update("UPDATE governorates SET name = ? WHERE id = ?", clean, governorate.getId());
        governorate.setName(clean);
    }

    /** A governorate can only be deleted when no trip and no student belongs to it. */
    public void delete(Governorate governorate) {
        int trips = tripCount(governorate);
        if (trips > 0) {
            throw new AppException(governorate.getName() + " still has " + trips
                    + " scheduled trip(s). Delete the trips first.");
        }
        int students = studentCount(governorate);
        if (students > 0) {
            throw new AppException(governorate.getName() + " is the home of " + students
                    + " student(s). Move them to another governorate first.");
        }
        if (db.queryLong("SELECT COUNT(*) FROM reservations WHERE governorate_id = ?", governorate.getId()) > 0) {
            throw new AppException(governorate.getName() + " still has reservation history.");
        }
        db.update("DELETE FROM governorates WHERE id = ?", governorate.getId());
        store.governorateIndex().delete(governorate.getId());
    }

    public int tripCount(Governorate g) {
        int count = 0;
        for (Trip t : store.trips()) {
            if (t.getGovernorate().getId() == g.getId()) {
                count++;
            }
        }
        return count;
    }

    public int studentCount(Governorate g) {
        int count = 0;
        for (Student s : store.students()) {
            if (s.getGovernorate().getId() == g.getId()) {
                count++;
            }
        }
        return count;
    }

    public List<Governorate> all() {
        return store.governorates().toList();
    }

    private void requireUniqueName(String name, Governorate except) {
        List<Governorate> all = new ArrayList<>(all());
        for (Governorate g : all) {
            if (g != except && g.getName().equalsIgnoreCase(name)) {
                throw new AppException("A governorate named \"" + name + "\" already exists");
            }
        }
    }
}
