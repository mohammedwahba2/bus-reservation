package edu.busreservation.datastructures;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeatArrayTest {

    @Test
    void newBusIsEmpty() {
        SeatArray<String> seats = new SeatArray<>(4);
        assertEquals(4, seats.capacity());
        assertEquals(4, seats.freeCount());
        assertEquals(1, seats.firstFree());
    }

    @Test
    void assignedSeatIsTaken() {
        SeatArray<String> seats = new SeatArray<>(4);
        seats.assign(2, "ann");
        assertFalse(seats.isFree(2));
        assertEquals("ann", seats.get(2));
        assertEquals(1, seats.occupiedCount());
        assertEquals(1, seats.firstFree());
    }

    @Test
    void twoStudentsCanNeverShareASeat() {
        SeatArray<String> seats = new SeatArray<>(4);
        seats.assign(3, "ann");
        assertThrows(IllegalStateException.class, () -> seats.assign(3, "bob"));
        assertEquals("ann", seats.get(3));
    }

    @Test
    void releaseFreesTheSeat() {
        SeatArray<String> seats = new SeatArray<>(2);
        seats.assign(1, "ann");
        seats.assign(2, "bob");
        assertEquals(-1, seats.firstFree());
        assertEquals("ann", seats.release(1));
        assertTrue(seats.isFree(1));
        assertEquals(1, seats.firstFree());
        assertNull(seats.release(1));
    }

    @Test
    void seatNumbersAreChecked() {
        SeatArray<String> seats = new SeatArray<>(2);
        assertThrows(IllegalArgumentException.class, () -> seats.isFree(0));
        assertThrows(IllegalArgumentException.class, () -> seats.assign(3, "x"));
    }

    @Test
    void resizeKeepsOccupantsInTheSameSeat() {
        SeatArray<String> seats = new SeatArray<>(3);
        seats.assign(2, "ann");
        SeatArray<String> bigger = seats.resize(6);
        assertEquals("ann", bigger.get(2));
        assertEquals(5, bigger.freeCount());
        assertThrows(IllegalArgumentException.class, () -> seats.resize(1));
    }

    @Test
    void displayDrawsEverySeat() {
        SeatArray<String> seats = new SeatArray<>(3);
        seats.assign(2, "ann");
        assertEquals("[1:_][2:X][3:_]", seats.display());
    }
}
