package edu.busreservation.datastructures;

/**
 * Seats of one trip stored in a plain Java array. Seat numbers are 1-based
 * (seat 1 lives at array index 0). A null cell means the seat is free.
 * <p>
 * Role in the application: guarantees that two students can never receive the
 * same seat, because assign() refuses an occupied cell. Direct index access
 * makes isFree / assign / release O(1); finding the first free seat is O(n).
 *
 * @param <T> the occupant type (a booking)
 */
public class SeatArray<T> {

    private final Object[] seats;

    public SeatArray(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("A bus needs at least one seat");
        }
        this.seats = new Object[capacity];
    }

    public int capacity() {
        return seats.length;
    }

    private void check(int seatNo) {
        if (seatNo < 1 || seatNo > seats.length) {
            throw new IllegalArgumentException("Seat " + seatNo + " does not exist (1-" + seats.length + ")");
        }
    }

    public boolean isFree(int seatNo) {
        check(seatNo);
        return seats[seatNo - 1] == null;
    }

    /** Puts the occupant in a seat. Throws if the seat is already taken. O(1). */
    public void assign(int seatNo, T occupant) {
        check(seatNo);
        if (occupant == null) {
            throw new IllegalArgumentException("Occupant is required");
        }
        if (seats[seatNo - 1] != null) {
            throw new IllegalStateException("Seat " + seatNo + " is already taken");
        }
        seats[seatNo - 1] = occupant;
    }

    /** Empties a seat and returns who was sitting there (or null). O(1). */
    @SuppressWarnings("unchecked")
    public T release(int seatNo) {
        check(seatNo);
        T previous = (T) seats[seatNo - 1];
        seats[seatNo - 1] = null;
        return previous;
    }

    @SuppressWarnings("unchecked")
    public T get(int seatNo) {
        check(seatNo);
        return (T) seats[seatNo - 1];
    }

    /** Lowest free seat number, or -1 when the bus is full. O(n). */
    public int firstFree() {
        for (int i = 0; i < seats.length; i++) {
            if (seats[i] == null) {
                return i + 1;
            }
        }
        return -1;
    }

    public int occupiedCount() {
        int count = 0;
        for (Object seat : seats) {
            if (seat != null) {
                count++;
            }
        }
        return count;
    }

    public int freeCount() {
        return seats.length - occupiedCount();
    }

    /** Highest occupied seat number, or 0 when nobody is seated. */
    public int highestOccupied() {
        for (int i = seats.length - 1; i >= 0; i--) {
            if (seats[i] != null) {
                return i + 1;
            }
        }
        return 0;
    }

    /** Returns a new array with another capacity, keeping every occupant in the same seat number. */
    public SeatArray<T> resize(int newCapacity) {
        if (newCapacity < highestOccupied()) {
            throw new IllegalArgumentException("Seat " + highestOccupied() + " is occupied; capacity cannot go below it");
        }
        SeatArray<T> bigger = new SeatArray<>(newCapacity);
        for (int i = 0; i < Math.min(seats.length, newCapacity); i++) {
            bigger.seats[i] = seats[i];
        }
        return bigger;
    }

    /** Text picture such as "[1:X][2:_][3:X]". O(n). */
    public String display() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < seats.length; i++) {
            sb.append('[').append(i + 1).append(':').append(seats[i] == null ? '_' : 'X').append(']');
        }
        return sb.toString();
    }
}
