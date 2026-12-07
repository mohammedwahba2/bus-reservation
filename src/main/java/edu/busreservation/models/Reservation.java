package edu.busreservation.models;

import java.time.LocalDateTime;

/**
 * A student's reservation for one governorate. It holds up to two independent
 * bookings: the departure leg and the return leg.
 */
public class Reservation {

    private int id;
    private final Student student;
    private final Governorate governorate;
    private final LocalDateTime createdAt;
    private Booking departure;
    private Booking returnLeg;

    public Reservation(int id, Student student, Governorate governorate, LocalDateTime createdAt) {
        this.id = id;
        this.student = student;
        this.governorate = governorate;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Student getStudent() {
        return student;
    }

    public Governorate getGovernorate() {
        return governorate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Booking getBooking(TripType leg) {
        return leg == TripType.DEPARTURE ? departure : returnLeg;
    }

    public void setBooking(TripType leg, Booking booking) {
        if (leg == TripType.DEPARTURE) {
            departure = booking;
        } else {
            returnLeg = booking;
        }
    }

    public Booking getDeparture() {
        return departure;
    }

    public Booking getReturnLeg() {
        return returnLeg;
    }

    /** True when at least one leg is still confirmed or waiting. */
    public boolean isActive() {
        return (departure != null && departure.isActive()) || (returnLeg != null && returnLeg.isActive());
    }

    /**
     * Overall status: CANCELLED when every leg is cancelled, WAITING when any
     * active leg is waiting, otherwise CONFIRMED.
     */
    public BookingStatus overallStatus() {
        if (!isActive()) {
            return BookingStatus.CANCELLED;
        }
        boolean waiting = (departure != null && departure.getStatus() == BookingStatus.WAITING)
                || (returnLeg != null && returnLeg.getStatus() == BookingStatus.WAITING);
        return waiting ? BookingStatus.WAITING : BookingStatus.CONFIRMED;
    }

    @Override
    public String toString() {
        return "#" + id + " " + student.getFullName();
    }
}
