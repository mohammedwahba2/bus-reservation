package edu.busreservation.models;

/**
 * One leg of a reservation: a student on one trip. The departure leg and the
 * return leg of the same reservation are two independent Booking objects, each
 * with its own status and seat.
 */
public class Booking {

    private int id;
    private final Reservation reservation;
    private final Student student;
    private Trip trip;
    private final TripType leg;
    private BookingStatus status = BookingStatus.WAITING;
    private int seatNo;      // 0 when the student has no seat
    private long queueSeq;   // arrival number in the waiting queue, 0 when not waiting

    public Booking(Reservation reservation, Student student, Trip trip, TripType leg) {
        this.reservation = reservation;
        this.student = student;
        this.trip = trip;
        this.leg = leg;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public Student getStudent() {
        return student;
    }

    public Trip getTrip() {
        return trip;
    }

    public void setTrip(Trip trip) {
        this.trip = trip;
    }

    public TripType getLeg() {
        return leg;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public int getSeatNo() {
        return seatNo;
    }

    public void setSeatNo(int seatNo) {
        this.seatNo = seatNo;
    }

    public long getQueueSeq() {
        return queueSeq;
    }

    public void setQueueSeq(long queueSeq) {
        this.queueSeq = queueSeq;
    }

    public boolean isActive() {
        return status != BookingStatus.CANCELLED;
    }

    /** Position in the waiting queue of the trip (1 = next in line), or 0 when not waiting. */
    public int queuePosition() {
        return status == BookingStatus.WAITING ? trip.getWaiting().positionOf(this) : 0;
    }

    @Override
    public String toString() {
        return student.getFullName();
    }
}
