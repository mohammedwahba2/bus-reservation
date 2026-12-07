package edu.busreservation.services;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.managers.DataStore;
import edu.busreservation.managers.ReservationManager;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.utils.AppException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The reservation rules. Departure and return are handled as two independent legs:
 * each one is confirmed, queued or cancelled on its own.
 * <p>
 * Every operation follows the same pattern (see execute): take an Undo snapshot,
 * change the in-memory structures and SQLite inside one transaction, push the
 * snapshot on the Undo stack. If anything fails the transaction is rolled back and
 * the memory is reloaded from the database, so the two can never disagree.
 */
public class ReservationService {

    /** What the user asked for one leg: a trip and optionally a seat number (0 = automatic). */
    public record LegRequest(int tripId, int preferredSeat) {
    }

    /** What happened: the reservation and every waiting student who was promoted as a side effect. */
    public static class OperationResult {
        private final Reservation reservation;
        private final List<Booking> promoted = new ArrayList<>();

        OperationResult(Reservation reservation) {
            this.reservation = reservation;
        }

        public Reservation getReservation() {
            return reservation;
        }

        public List<Booking> getPromoted() {
            return promoted;
        }
    }

    private final DatabaseConnection db;
    private final DataStore store;
    private final ReservationManager reservations;
    private final WaitingListService waitingList;
    private final UndoManager undo;

    public ReservationService(DatabaseConnection db, DataStore store, ReservationManager reservations,
                              WaitingListService waitingList, UndoManager undo) {
        this.db = db;
        this.store = store;
        this.reservations = reservations;
        this.waitingList = waitingList;
        this.undo = undo;
    }

    // ================================================================ create

    public OperationResult createReservation(String studentId, int governorateId,
                                             LegRequest departure, LegRequest returnLeg) {
        Student student = store.getStudent(studentId);
        if (student == null) {
            throw new AppException("Student not found. Select a registered student.");
        }
        Governorate gov = store.getGovernorate(governorateId);
        if (gov == null) {
            throw new AppException("Select a governorate");
        }
        if (departure == null && returnLeg == null) {
            throw new AppException("Select at least one trip (departure or return)");
        }
        Trip depTrip = departure == null ? null : requireTrip(departure, TripType.DEPARTURE, gov);
        Trip retTrip = returnLeg == null ? null : requireTrip(returnLeg, TripType.RETURN, gov);
        requireReturnAfterDeparture(depTrip, retTrip);
        if (depTrip != null) {
            requireBusAvailable(depTrip);
            requireNoDuplicate(student, depTrip, null, null);
        }
        if (retTrip != null) {
            requireBusAvailable(retTrip);
            requireNoDuplicate(student, retTrip, null, null);
        }

        return execute("Add reservation for " + student.getFullName(), () -> {
            Reservation r = new Reservation(0, student, gov, LocalDateTime.now().withNano(0));
            OperationResult result = new OperationResult(r);
            reservations.insertReservation(r);
            if (depTrip != null) {
                addLeg(r, TripType.DEPARTURE, depTrip, departure.preferredSeat(), null);
            }
            if (retTrip != null) {
                addLeg(r, TripType.RETURN, retTrip, returnLeg.preferredSeat(), null);
            }
            return result;
        });
    }

    // ================================================================ cancel

    /** Cancels only one leg. The other leg is not touched. */
    public OperationResult cancelLeg(int reservationId, TripType leg) {
        Reservation r = requireReservation(reservationId);
        Booking b = r.getBooking(leg);
        if (b == null || !b.isActive()) {
            throw new AppException("The " + leg.label().toLowerCase() + " trip is already cancelled");
        }
        return execute("Cancel " + leg.label().toLowerCase() + " of reservation #" + reservationId, () -> {
            OperationResult result = new OperationResult(r);
            cancelLegInternal(b, result);
            return result;
        });
    }

    /** Cancels every active leg of the reservation. */
    public OperationResult cancelReservation(int reservationId) {
        Reservation r = requireReservation(reservationId);
        if (!r.isActive()) {
            throw new AppException("Reservation #" + reservationId + " is already cancelled");
        }
        return execute("Cancel reservation #" + reservationId, () -> {
            OperationResult result = new OperationResult(r);
            for (TripType leg : TripType.values()) {
                Booking b = r.getBooking(leg);
                if (b != null && b.isActive()) {
                    cancelLegInternal(b, result);
                }
            }
            return result;
        });
    }

    /**
     * Frees the seat of a confirmed booking and gives it to the first student of the
     * trip's waiting queue, or removes a waiting booking from the middle of the queue.
     */
    private void cancelLegInternal(Booking b, OperationResult result) {
        Trip trip = b.getTrip();
        if (b.getStatus() == BookingStatus.CONFIRMED) {
            int seat = b.getSeatNo();
            trip.getSeats().release(seat);
            b.setStatus(BookingStatus.CANCELLED);
            b.setSeatNo(0);
            reservations.updateBooking(b);
            Booking promoted = waitingList.promoteNext(trip, seat);
            if (promoted != null) {
                result.promoted.add(promoted);
            }
        } else if (b.getStatus() == BookingStatus.WAITING) {
            trip.getWaiting().remove(b);
            b.setStatus(BookingStatus.CANCELLED);
            b.setQueueSeq(0);
            reservations.updateBooking(b);
        }
    }

    // ================================================================ edit

    /**
     * Changes the trips of a reservation. A null request removes that leg (it is
     * cancelled); a different trip moves the student there; the same trip with a
     * different seat moves the student to that seat.
     */
    public OperationResult editReservation(int reservationId, LegRequest departure, LegRequest returnLeg) {
        Reservation r = requireReservation(reservationId);
        if (!r.isActive()) {
            throw new AppException("A cancelled reservation cannot be edited");
        }
        if (departure == null && returnLeg == null) {
            throw new AppException("A reservation needs at least one trip. Use Cancel to cancel all of it.");
        }
        Governorate gov = r.getGovernorate();
        Trip depTrip = departure == null ? null : requireTrip(departure, TripType.DEPARTURE, gov);
        Trip retTrip = returnLeg == null ? null : requireTrip(returnLeg, TripType.RETURN, gov);
        requireReturnAfterDeparture(depTrip, retTrip);
        checkEditedLeg(r, TripType.DEPARTURE, depTrip);
        checkEditedLeg(r, TripType.RETURN, retTrip);

        return execute("Edit reservation #" + reservationId, () -> {
            OperationResult result = new OperationResult(r);
            applyLeg(r, TripType.DEPARTURE, depTrip, departure == null ? 0 : departure.preferredSeat(), result);
            applyLeg(r, TripType.RETURN, retTrip, returnLeg == null ? 0 : returnLeg.preferredSeat(), result);
            return result;
        });
    }

    private void checkEditedLeg(Reservation r, TripType leg, Trip target) {
        if (target == null) {
            return;
        }
        Booking current = r.getBooking(leg);
        boolean unchanged = current != null && current.isActive() && current.getTrip() == target;
        if (!unchanged) {
            requireBusAvailable(target);
            requireNoDuplicate(r.getStudent(), target, r, leg);
        }
    }

    private void applyLeg(Reservation r, TripType leg, Trip target, int preferredSeat, OperationResult result) {
        Booking current = r.getBooking(leg);
        boolean active = current != null && current.isActive();
        if (target == null) {
            if (active) {
                cancelLegInternal(current, result);
            }
            return;
        }
        if (active && current.getTrip() == target) {
            boolean wantsOtherSeat = preferredSeat > 0 && current.getStatus() == BookingStatus.CONFIRMED
                    && preferredSeat != current.getSeatNo();
            if (wantsOtherSeat) {
                requireSeatFree(target, preferredSeat);
                target.getSeats().release(current.getSeatNo());
                target.getSeats().assign(preferredSeat, current);
                current.setSeatNo(preferredSeat);
                reservations.updateBooking(current);
            }
            return;
        }
        if (active) {
            cancelLegInternal(current, result);
        }
        addLeg(r, leg, target, preferredSeat, current);
    }

    // ================================================================ undo

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    /** Description of the operation Undo would revert, or null. */
    public String nextUndoDescription() {
        UndoRecord next = undo.peek();
        return next == null ? null : next.getDescription();
    }

    /**
     * Pops the newest snapshot from the Undo stack and restores it: the reservation
     * tables are rewritten, then the in-memory structures are rebuilt from them.
     * Returns the description of what was undone.
     */
    public String undoLast() {
        UndoRecord record = undo.pop();
        if (record == null) {
            throw new AppException("Nothing to undo");
        }
        try {
            db.runInTransaction(() -> record.writeTo(db));
        } catch (RuntimeException e) {
            undo.push(record);
            store.loadAll();
            throw e;
        }
        store.loadAll();
        return record.getDescription();
    }

    // ================================================================ shared helpers

    /** Snapshot, run in a transaction, push on the undo stack; reload memory when anything fails. */
    private OperationResult execute(String description, Supplier<OperationResult> work) {
        UndoRecord snapshot = UndoRecord.capture(description, store);
        try {
            OperationResult result = db.inTransaction(work);
            undo.push(snapshot);
            return result;
        } catch (RuntimeException e) {
            store.loadAll();
            throw e;
        }
    }

    /**
     * Puts the student on a trip: a seat when one is free (the preferred one when
     * given), otherwise at the rear of the trip's waiting queue. When an existing
     * (cancelled) booking is passed it is reused so each reservation keeps one row per leg.
     */
    private Booking addLeg(Reservation r, TripType leg, Trip trip, int preferredSeat, Booking existing) {
        Booking b = existing != null ? existing : new Booking(r, r.getStudent(), trip, leg);
        b.setTrip(trip);
        int free = trip.getSeats().firstFree();
        if (free > 0) {
            int seat = free;
            if (preferredSeat > 0) {
                requireSeatFree(trip, preferredSeat);
                seat = preferredSeat;
            }
            trip.getSeats().assign(seat, b);
            b.setStatus(BookingStatus.CONFIRMED);
            b.setSeatNo(seat);
            b.setQueueSeq(0);
        } else {
            b.setStatus(BookingStatus.WAITING);
            b.setSeatNo(0);
            b.setQueueSeq(store.nextQueueSeq());
            trip.getWaiting().enqueue(b);
        }
        if (existing != null) {
            reservations.updateBooking(b);
        } else {
            reservations.insertBooking(b);
            r.setBooking(leg, b);
        }
        return b;
    }

    private void requireSeatFree(Trip trip, int seatNo) {
        if (seatNo > trip.getCapacity() || !trip.getSeats().isFree(seatNo)) {
            throw new AppException("Seat " + seatNo + " on " + trip.shortLabel() + " is not available");
        }
    }

    private Reservation requireReservation(int id) {
        Reservation r = store.getReservation(id);
        if (r == null) {
            throw new AppException("Reservation #" + id + " was not found");
        }
        return r;
    }

    private Trip requireTrip(LegRequest request, TripType leg, Governorate gov) {
        Trip trip = store.getTrip(request.tripId());
        if (trip == null) {
            throw new AppException("The selected " + leg.label().toLowerCase() + " trip no longer exists");
        }
        if (trip.getType() != leg) {
            throw new AppException(trip.shortLabel() + " is not a " + leg.label().toLowerCase() + " trip");
        }
        if (trip.getGovernorate().getId() != gov.getId()) {
            throw new AppException(trip.fullLabel() + " does not run to " + gov.getName());
        }
        return trip;
    }

    private void requireBusAvailable(Trip trip) {
        if (trip.getBus().getStatus() != BusStatus.AVAILABLE) {
            throw new AppException("Bus " + trip.getBus().getBusNumber() + " is under maintenance, so "
                    + trip.shortLabel() + " cannot take new reservations");
        }
    }

    private void requireReturnAfterDeparture(Trip departure, Trip returnTrip) {
        if (departure != null && returnTrip != null && !returnTrip.getTime().isAfter(departure.getTime())) {
            throw new AppException("The return trip (" + returnTrip.timeText()
                    + ") must be later than the departure trip (" + departure.timeText() + ")");
        }
    }

    /** A student cannot hold two active bookings on the same trip (ignoring one leg of one reservation). */
    private void requireNoDuplicate(Student student, Trip trip, Reservation ignore, TripType ignoreLeg) {
        for (Reservation res : student.getHistory()) {
            for (TripType leg : TripType.values()) {
                Booking b = res.getBooking(leg);
                boolean skipped = res == ignore && leg == ignoreLeg;
                if (!skipped && b != null && b.isActive() && b.getTrip().getId() == trip.getId()) {
                    throw new AppException(student.getFullName() + " is already booked on " + trip.fullLabel()
                            + " (reservation #" + res.getId() + ")");
                }
            }
        }
    }
}
