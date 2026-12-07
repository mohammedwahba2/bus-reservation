package edu.busreservation.models;

import edu.busreservation.datastructures.MyQueue;
import edu.busreservation.datastructures.SeatArray;
import edu.busreservation.utils.TimeUtils;

import java.time.LocalTime;

/**
 * One scheduled run of a bus (for example "Tanta, departure, 6:30 AM").
 * Every trip owns its own seat array and its own waiting queue, so trips never
 * affect each other.
 */
public class Trip {

    private int id;
    private Governorate governorate;
    private Bus bus;
    private TripType type;
    private LocalTime time;
    private int capacity;

    private SeatArray<Booking> seats;
    private final MyQueue<Booking> waiting = new MyQueue<>();

    public Trip(int id, Governorate governorate, Bus bus, TripType type, LocalTime time, int capacity) {
        this.id = id;
        this.governorate = governorate;
        this.bus = bus;
        this.type = type;
        this.time = time;
        this.capacity = capacity;
        this.seats = new SeatArray<>(capacity);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Governorate getGovernorate() {
        return governorate;
    }

    public void setGovernorate(Governorate governorate) {
        this.governorate = governorate;
    }

    public Bus getBus() {
        return bus;
    }

    public void setBus(Bus bus) {
        this.bus = bus;
    }

    public TripType getType() {
        return type;
    }

    public void setType(TripType type) {
        this.type = type;
    }

    public LocalTime getTime() {
        return time;
    }

    public void setTime(LocalTime time) {
        this.time = time;
    }

    public int getCapacity() {
        return capacity;
    }

    public SeatArray<Booking> getSeats() {
        return seats;
    }

    /** Replaces the seat array after the capacity changed. Occupants keep their seat numbers. */
    public void resizeSeats(int newCapacity) {
        this.seats = seats.resize(newCapacity);
        this.capacity = newCapacity;
    }

    public MyQueue<Booking> getWaiting() {
        return waiting;
    }

    public int confirmedCount() {
        return seats.occupiedCount();
    }

    public int availableSeats() {
        return seats.freeCount();
    }

    public int waitingCount() {
        return waiting.size();
    }

    public boolean isFull() {
        return seats.freeCount() == 0;
    }

    /** "6:30 AM" */
    public String timeText() {
        return TimeUtils.display(time);
    }

    /** "Tanta · Departure · 6:30 AM" */
    public String fullLabel() {
        return governorate.getName() + " · " + type.label() + " · " + timeText();
    }

    /** "Departure · 6:30 AM" */
    public String shortLabel() {
        return type.label() + " · " + timeText();
    }

    @Override
    public String toString() {
        return fullLabel();
    }
}
