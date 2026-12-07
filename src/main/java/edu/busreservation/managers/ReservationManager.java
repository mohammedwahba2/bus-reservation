package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Booking;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Saving and finding reservations. The business rules (capacity, waiting list,
 * undo) live in ReservationService; this class only talks to SQLite and the
 * in-memory structures.
 */
public class ReservationManager {

    private final DatabaseConnection db;
    private final DataStore store;

    public ReservationManager(DatabaseConnection db, DataStore store) {
        this.db = db;
        this.store = store;
    }

    // ---------------------------------------------------------------- persistence

    /** Creates the reservation row, then registers it in the BST, the list and the student's history. */
    public void insertReservation(Reservation reservation) {
        long id = db.insert("INSERT INTO reservations(student_id, governorate_id, created_at) VALUES (?,?,?)",
                reservation.getStudent().getStudentId(), reservation.getGovernorate().getId(),
                reservation.getCreatedAt().withNano(0).toString());
        reservation.setId((int) id);
        store.addReservation(reservation);
    }

    public void insertBooking(Booking b) {
        long id = db.insert("INSERT INTO trip_reservations(reservation_id, student_id, trip_id, leg, status, seat_no, queue_seq, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?)",
                b.getReservation().getId(), b.getStudent().getStudentId(), b.getTrip().getId(), b.getLeg().name(),
                b.getStatus().name(), b.getSeatNo() == 0 ? null : b.getSeatNo(),
                b.getQueueSeq() == 0 ? null : b.getQueueSeq(), LocalDateTime.now().withNano(0).toString());
        b.setId((int) id);
    }

    public void updateBooking(Booking b) {
        db.update("UPDATE trip_reservations SET trip_id = ?, status = ?, seat_no = ?, queue_seq = ?, updated_at = ? WHERE id = ?",
                b.getTrip().getId(), b.getStatus().name(), b.getSeatNo() == 0 ? null : b.getSeatNo(),
                b.getQueueSeq() == 0 ? null : b.getQueueSeq(), LocalDateTime.now().withNano(0).toString(), b.getId());
    }

    // ---------------------------------------------------------------- searching

    /** BST search by reservation id. */
    public Reservation findById(int id) {
        return store.getReservation(id);
    }

    /** BST search for the student, then the student's linked list of reservations. */
    public List<Reservation> findByStudent(String studentId) {
        Student s = store.getStudent(studentId);
        List<Reservation> found = new ArrayList<>();
        if (s != null) {
            for (Reservation r : s.getHistory()) {
                found.add(r);
            }
        }
        return found;
    }

    public List<Reservation> all() {
        return store.reservationList().toList();
    }

    /**
     * Smart search used by the Reservations screen: a number is tried first as a
     * Reservation ID (BST), then as a Student ID (BST + linked list); any other text
     * matches student names.
     */
    public List<Reservation> search(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return all();
        }
        List<Reservation> result = new ArrayList<>();
        if (q.matches("\\d{1,9}")) {
            Reservation byId = findById(Integer.parseInt(q));
            if (byId != null) {
                result.add(byId);
                return result;
            }
        }
        if (store.getStudent(q) != null) {
            return findByStudent(q);
        }
        String lower = q.toLowerCase(Locale.ROOT);
        for (Reservation r : store.reservationList()) {
            if (r.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(lower)
                    || r.getStudent().getStudentId().contains(lower)) {
                result.add(r);
            }
        }
        return result;
    }
}
