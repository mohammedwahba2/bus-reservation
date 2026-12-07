package edu.busreservation.services;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.managers.DataStore;
import edu.busreservation.models.Booking;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.TripType;

import java.util.ArrayList;
import java.util.List;

/**
 * One entry of the Undo stack: a full snapshot of every reservation and booking
 * taken just before an operation ran (the "memento" pattern).
 * <p>
 * Restoring it rewrites the reservation tables with the snapshot rows, so seats,
 * statuses AND the order of every waiting queue (queue_seq) go back exactly as
 * they were, including a promotion that the undone operation had triggered.
 */
public final class UndoRecord {

    private record ReservationRow(int id, String studentId, int governorateId, String createdAt) {
    }

    private record BookingRow(int id, int reservationId, String studentId, int tripId, String leg,
                              String status, int seatNo, long queueSeq) {
    }

    private final String description;
    private final List<ReservationRow> reservationRows = new ArrayList<>();
    private final List<BookingRow> bookingRows = new ArrayList<>();

    private UndoRecord(String description) {
        this.description = description;
    }

    /** Takes the snapshot from the current in-memory state. O(reservations). */
    public static UndoRecord capture(String description, DataStore store) {
        UndoRecord record = new UndoRecord(description);
        for (Reservation r : store.reservationList()) {
            record.reservationRows.add(new ReservationRow(r.getId(), r.getStudent().getStudentId(),
                    r.getGovernorate().getId(), r.getCreatedAt().toString()));
            for (TripType leg : TripType.values()) {
                Booking b = r.getBooking(leg);
                if (b != null) {
                    record.bookingRows.add(new BookingRow(b.getId(), r.getId(), r.getStudent().getStudentId(),
                            b.getTrip().getId(), leg.name(), b.getStatus().name(), b.getSeatNo(), b.getQueueSeq()));
                }
            }
        }
        return record;
    }

    /** Rewrites the reservation tables with the snapshot (call inside a transaction). */
    public void writeTo(DatabaseConnection db) {
        db.update("DELETE FROM trip_reservations");
        db.update("DELETE FROM reservations");
        for (ReservationRow row : reservationRows) {
            db.update("INSERT INTO reservations(id, student_id, governorate_id, created_at) VALUES (?,?,?,?)",
                    row.id(), row.studentId(), row.governorateId(), row.createdAt());
        }
        for (BookingRow row : bookingRows) {
            db.update("INSERT INTO trip_reservations(id, reservation_id, student_id, trip_id, leg, status, seat_no, queue_seq, updated_at) "
                            + "VALUES (?,?,?,?,?,?,?,?,datetime('now'))",
                    row.id(), row.reservationId(), row.studentId(), row.tripId(), row.leg(), row.status(),
                    row.seatNo() == 0 ? null : row.seatNo(),
                    row.queueSeq() == 0 ? null : row.queueSeq());
        }
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return description;
    }
}
