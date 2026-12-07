package edu.busreservation.services;

import edu.busreservation.managers.DataStore;
import edu.busreservation.managers.ReservationManager;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Trip;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything about the waiting queues. Each trip owns an independent FIFO queue
 * (MyQueue); this service promotes the first waiting student when a seat is freed
 * and lists the queues for the Waiting List screen.
 */
public class WaitingListService {

    /** One line of the waiting list: the booking and its place in line (1 = next to be promoted). */
    public record WaitingEntry(Booking booking, int position) {
    }

    private final DataStore store;
    private final ReservationManager reservations;

    public WaitingListService(DataStore store, ReservationManager reservations) {
        this.store = store;
        this.reservations = reservations;
    }

    /**
     * Gives the freed seat to the student at the FRONT of the trip's queue (dequeue)
     * and changes their status from Waiting to Confirmed. Returns the promoted
     * booking, or null when nobody was waiting. O(1) plus one database update.
     */
    public Booking promoteNext(Trip trip, int seatNo) {
        Booking next = trip.getWaiting().dequeue();
        if (next == null) {
            return null;
        }
        trip.getSeats().assign(seatNo, next);
        next.setStatus(BookingStatus.CONFIRMED);
        next.setSeatNo(seatNo);
        next.setQueueSeq(0);
        reservations.updateBooking(next);
        return next;
    }

    /** Promotes waiting students while the trip still has free seats (used when capacity grows). */
    public List<Booking> promoteWhileSeatsAvailable(Trip trip) {
        List<Booking> promoted = new ArrayList<>();
        while (!trip.getWaiting().isEmpty() && trip.getSeats().firstFree() > 0) {
            Booking b = promoteNext(trip, trip.getSeats().firstFree());
            if (b != null) {
                promoted.add(b);
            }
        }
        return promoted;
    }

    /** The queue of one trip in FIFO order. */
    public List<WaitingEntry> entriesFor(Trip trip) {
        List<WaitingEntry> entries = new ArrayList<>();
        int position = 1;
        for (Booking b : trip.getWaiting()) {
            entries.add(new WaitingEntry(b, position++));
        }
        return entries;
    }

    /** Every waiting student of every trip. */
    public List<WaitingEntry> allEntries() {
        List<WaitingEntry> entries = new ArrayList<>();
        for (Trip t : store.trips()) {
            entries.addAll(entriesFor(t));
        }
        return entries;
    }

    public int totalWaiting() {
        int total = 0;
        for (Trip t : store.trips()) {
            total += t.waitingCount();
        }
        return total;
    }
}
