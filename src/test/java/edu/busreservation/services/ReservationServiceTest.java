package edu.busreservation.services;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.ReservationService.LegRequest;
import edu.busreservation.utils.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Business rules, run against a real SQLite database that lives in memory. Departure has only
 * 2 seats and the return has 5, which makes full trips and waiting queues easy to create.
 */
class ReservationServiceTest {

    private DatabaseConnection db;
    private AppContext ctx;
    private Governorate tanta;
    private Trip departure;
    private Trip returnTrip;

    @BeforeEach
    void setUp() {
        db = DatabaseConnection.openMemory();
        ctx = AppContext.open(db, false);
        tanta = ctx.governorates.add("Tanta");
        Bus bus1 = ctx.buses.add("BUS-1", 10, BusStatus.AVAILABLE);
        Bus bus2 = ctx.buses.add("BUS-2", 10, BusStatus.AVAILABLE);
        departure = ctx.trips.add(tanta, bus1, TripType.DEPARTURE, LocalTime.of(6, 30), 2);
        returnTrip = ctx.trips.add(tanta, bus2, TripType.RETURN, LocalTime.of(15, 0), 5);
        for (int i = 1; i <= 5; i++) {
            ctx.students.add("10000" + i, "Student " + i, "0100000000" + i, tanta, "Engineering", "Computer");
        }
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    private LegRequest on(Trip trip) {
        return new LegRequest(trip.getId(), 0);
    }

    private Reservation book(int studentNumber, Trip dep, Trip ret) {
        return ctx.reservations.createReservation("10000" + studentNumber, tanta.getId(),
                dep == null ? null : on(dep), ret == null ? null : on(ret)).getReservation();
    }

    /** Looks the reservation up again, because Undo and reloads rebuild the objects. */
    private Reservation fresh(Reservation r) {
        return ctx.store.getReservation(r.getId());
    }

    // ---------------------------------------------------------------- queue + seats

    @Test
    void seatsAreConfirmedUntilTheTripIsFullThenStudentsWait() {
        Reservation r1 = book(1, departure, null);
        Reservation r2 = book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Reservation r4 = book(4, departure, null);

        assertEquals(BookingStatus.CONFIRMED, r1.getDeparture().getStatus());
        assertEquals(1, r1.getDeparture().getSeatNo());
        assertEquals(BookingStatus.CONFIRMED, r2.getDeparture().getStatus());
        assertEquals(2, r2.getDeparture().getSeatNo());
        assertEquals(BookingStatus.WAITING, r3.getDeparture().getStatus());
        assertEquals(BookingStatus.WAITING, r4.getDeparture().getStatus());
        assertEquals(0, departure.availableSeats());
        assertEquals(2, departure.waitingCount());
        assertEquals(1, r3.getDeparture().queuePosition());
        assertEquals(2, r4.getDeparture().queuePosition());
    }

    @Test
    void cancellingAConfirmedSeatPromotesTheFirstWaitingStudentIntoThatSeat() {
        Reservation r1 = book(1, departure, null);
        Reservation r2 = book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Reservation r4 = book(4, departure, null);

        ReservationService.OperationResult result = ctx.reservations.cancelReservation(r1.getId());

        assertEquals(1, result.getPromoted().size());
        assertEquals("Student 3", result.getPromoted().get(0).getStudent().getFullName());
        assertEquals(BookingStatus.CANCELLED, r1.getDeparture().getStatus());
        assertEquals(BookingStatus.CONFIRMED, r3.getDeparture().getStatus());
        assertEquals(1, r3.getDeparture().getSeatNo()); // the seat that was released
        assertEquals(BookingStatus.CONFIRMED, r2.getDeparture().getStatus());
        assertEquals(BookingStatus.WAITING, r4.getDeparture().getStatus());
        assertEquals(1, r4.getDeparture().queuePosition());
        assertEquals(0, departure.availableSeats());
    }

    @Test
    void waitingStudentsArePromotedStrictlyInArrivalOrder() {
        book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Reservation r4 = book(4, departure, null);
        Reservation r5 = book(5, departure, null);

        ctx.reservations.cancelReservation(fresh(r3).getId()); // leaves the middle of the line
        assertEquals(1, fresh(r4).getDeparture().queuePosition());
        assertEquals(2, fresh(r5).getDeparture().queuePosition());

        ctx.reservations.cancelReservation(1);
        assertEquals(BookingStatus.CONFIRMED, fresh(r4).getDeparture().getStatus());
        assertEquals(BookingStatus.WAITING, fresh(r5).getDeparture().getStatus());
    }

    @Test
    void cancellingAWaitingStudentDoesNotFreeASeat() {
        book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);

        ReservationService.OperationResult result = ctx.reservations.cancelReservation(r3.getId());

        assertTrue(result.getPromoted().isEmpty());
        assertEquals(0, departure.waitingCount());
        assertEquals(0, departure.availableSeats());
    }

    @Test
    void eachTripHasItsOwnIndependentQueue() {
        Trip second = ctx.trips.add(tanta, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.DEPARTURE, LocalTime.of(9, 0), 1);
        book(1, departure, null);
        book(2, departure, null);
        book(3, departure, null); // waits on the first trip
        book(4, second, null);    // confirmed on the second trip
        Reservation waiting = book(5, second, null);

        assertEquals(1, departure.waitingCount());
        assertEquals(1, second.waitingCount());
        assertEquals(1, waiting.getDeparture().queuePosition());
    }

    // ---------------------------------------------------------------- independent legs

    @Test
    void departureAndReturnAreHandledIndependently() {
        book(1, departure, null);
        book(2, departure, null);

        Reservation r3 = book(3, departure, returnTrip); // departure is full, return has room

        assertEquals(BookingStatus.WAITING, r3.getDeparture().getStatus());
        assertEquals(BookingStatus.CONFIRMED, r3.getReturnLeg().getStatus());
        assertEquals(BookingStatus.WAITING, r3.overallStatus());
    }

    @Test
    void aFullReturnTripOnlyQueuesTheReturnLeg() {
        Trip tiny = ctx.trips.add(tanta, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.RETURN, LocalTime.of(17, 0), 1);
        book(1, departure, tiny);
        Reservation r2 = book(2, departure, tiny);

        assertEquals(BookingStatus.CONFIRMED, r2.getDeparture().getStatus());
        assertEquals(BookingStatus.WAITING, r2.getReturnLeg().getStatus());
        assertEquals(1, r2.getReturnLeg().queuePosition());
    }

    @Test
    void cancellingOneLegLeavesTheOtherUntouched() {
        Reservation r = book(1, departure, returnTrip);
        int returnSeat = r.getReturnLeg().getSeatNo();

        ctx.reservations.cancelLeg(r.getId(), TripType.DEPARTURE);

        assertEquals(BookingStatus.CANCELLED, r.getDeparture().getStatus());
        assertEquals(BookingStatus.CONFIRMED, r.getReturnLeg().getStatus());
        assertEquals(returnSeat, r.getReturnLeg().getSeatNo());
        assertEquals(BookingStatus.CONFIRMED, r.overallStatus());
    }

    @Test
    void aStudentWaitingOnTheReturnIsPromotedWhenThatSeatIsFreed() {
        Trip tiny = ctx.trips.add(tanta, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.RETURN, LocalTime.of(17, 0), 1);
        Reservation r1 = book(1, departure, tiny);
        Reservation r2 = book(2, departure, tiny);

        ctx.reservations.cancelLeg(r1.getId(), TripType.RETURN);

        assertEquals(BookingStatus.CONFIRMED, r2.getReturnLeg().getStatus());
        assertEquals(1, r2.getReturnLeg().getSeatNo());
        assertEquals(BookingStatus.CONFIRMED, r2.getDeparture().getStatus()); // unaffected
    }

    // ---------------------------------------------------------------- validation

    @Test
    void aStudentCannotBookTheSameTripTwice() {
        book(1, departure, null);
        AppException error = assertThrows(AppException.class, () -> book(1, departure, null));
        assertTrue(error.getMessage().contains("already booked"));
        assertEquals(1, departure.confirmedCount());
    }

    @Test
    void aCancelledTripCanBeBookedAgain() {
        Reservation r = book(1, departure, null);
        ctx.reservations.cancelReservation(r.getId());
        Reservation again = book(1, departure, null);
        assertEquals(BookingStatus.CONFIRMED, again.getDeparture().getStatus());
    }

    @Test
    void aTakenSeatCannotBeChosen() {
        ctx.reservations.createReservation("100001", tanta.getId(), new LegRequest(departure.getId(), 2), null);
        assertThrows(AppException.class, () ->
                ctx.reservations.createReservation("100002", tanta.getId(), new LegRequest(departure.getId(), 2), null));
        // the failed attempt reloaded the memory from SQLite, so read the trip again
        assertEquals(1, ctx.store.getTrip(departure.getId()).confirmedCount());
        assertEquals(1, ctx.store.reservationList().size());
    }

    @Test
    void aSeatChosenOnAReturnTripIsAssigned() {
        Reservation r = ctx.reservations.createReservation("100001", tanta.getId(), null,
                new LegRequest(returnTrip.getId(), 4)).getReservation();
        assertEquals(4, r.getReturnLeg().getSeatNo());
        assertEquals(1, returnTrip.confirmedCount());
    }

    @Test
    void returnMustBeLaterThanDeparture() {
        Trip early = ctx.trips.add(tanta, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.RETURN, LocalTime.of(6, 0), 5);
        assertThrows(AppException.class, () -> book(1, departure, early));
    }

    @Test
    void atLeastOneTripIsRequired() {
        assertThrows(AppException.class, () -> book(1, null, null));
    }

    @Test
    void unknownStudentIsRejected() {
        assertThrows(AppException.class, () -> ctx.reservations.createReservation("999999", tanta.getId(), on(departure), null));
    }

    @Test
    void aTripOfAnotherGovernorateIsRejected() {
        Governorate other = ctx.governorates.add("Baltim");
        Trip foreign = ctx.trips.add(other, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.DEPARTURE, LocalTime.of(8, 0), 5);
        assertThrows(AppException.class, () -> book(1, foreign, null));
    }

    @Test
    void aBusUnderMaintenanceTakesNoReservations() {
        Bus bus = departure.getBus();
        ctx.buses.update(bus, bus.getBusNumber(), bus.getCapacity(), BusStatus.MAINTENANCE);
        assertThrows(AppException.class, () -> book(1, departure, null));
    }

    @Test
    void failedValidationLeavesNothingBehind() {
        book(1, departure, null);
        assertThrows(AppException.class, () -> book(1, departure, returnTrip)); // duplicate departure
        assertEquals(0, returnTrip.confirmedCount());
        assertEquals(1, ctx.store.reservationList().size());
    }

    // ---------------------------------------------------------------- undo

    @Test
    void undoingACancellationRestoresTheSeatAndTheQueue() {
        Reservation r1 = book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);

        ctx.reservations.cancelReservation(r1.getId());
        assertEquals(BookingStatus.CONFIRMED, fresh(r3).getDeparture().getStatus()); // promoted

        String undone = ctx.reservations.undoLast();

        assertTrue(undone.contains("Cancel reservation"));
        assertEquals(BookingStatus.CONFIRMED, fresh(r1).getDeparture().getStatus());
        assertEquals(1, fresh(r1).getDeparture().getSeatNo());
        assertEquals(BookingStatus.WAITING, fresh(r3).getDeparture().getStatus());
        assertEquals(1, fresh(r3).getDeparture().queuePosition());
    }

    @Test
    void undoingACreationRemovesTheReservationAndFreesTheSeat() {
        Reservation r = book(1, departure, returnTrip);
        ctx.reservations.undoLast();

        assertNull(fresh(r));
        assertEquals(0, ctx.store.reservationList().size());
        Trip freshDeparture = ctx.store.getTrip(departure.getId());
        assertEquals(2, freshDeparture.availableSeats());
        assertEquals(5, ctx.store.getTrip(returnTrip.getId()).availableSeats());
    }

    @Test
    void undoIsLastInFirstOut() {
        book(1, departure, null);
        book(2, departure, null);
        assertEquals("Add reservation for Student 2", ctx.reservations.nextUndoDescription());
        ctx.reservations.undoLast();
        assertEquals("Add reservation for Student 1", ctx.reservations.nextUndoDescription());
        ctx.reservations.undoLast();
        assertFalse(ctx.reservations.canUndo());
        assertThrows(AppException.class, () -> ctx.reservations.undoLast());
    }

    @Test
    void undoRestoresAnEditedReservation() {
        Reservation r = book(1, departure, returnTrip);
        ctx.reservations.editReservation(r.getId(), on(departure), null); // drop the return leg
        assertEquals(BookingStatus.CANCELLED, fresh(r).getReturnLeg().getStatus());

        ctx.reservations.undoLast();

        assertEquals(BookingStatus.CONFIRMED, fresh(r).getReturnLeg().getStatus());
        assertEquals(1, ctx.store.getTrip(returnTrip.getId()).confirmedCount());
    }

    // ---------------------------------------------------------------- edit

    @Test
    void editingMovesALegToAnotherTripAndPromotesTheFirstWaitingStudent() {
        Reservation r1 = book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Trip later = ctx.trips.add(tanta, ctx.buses.add("BUS-3", 10, BusStatus.AVAILABLE),
                TripType.DEPARTURE, LocalTime.of(9, 0), 5);

        ctx.reservations.editReservation(r1.getId(), on(later), null);

        assertEquals(later.getId(), fresh(r1).getDeparture().getTrip().getId());
        assertEquals(BookingStatus.CONFIRMED, fresh(r1).getDeparture().getStatus());
        assertEquals(BookingStatus.CONFIRMED, fresh(r3).getDeparture().getStatus());
        assertEquals(1, fresh(r3).getDeparture().getSeatNo());
    }

    @Test
    void editingCanChangeTheSeatOnTheSameTrip() {
        Reservation r = book(1, null, returnTrip);
        ctx.reservations.editReservation(r.getId(), null, new LegRequest(returnTrip.getId(), 5));
        assertEquals(5, fresh(r).getReturnLeg().getSeatNo());
        assertTrue(ctx.store.getTrip(returnTrip.getId()).getSeats().isFree(1));
    }

    @Test
    void aCancelledReservationCannotBeEdited() {
        Reservation r = book(1, departure, null);
        ctx.reservations.cancelReservation(r.getId());
        assertThrows(AppException.class, () -> ctx.reservations.editReservation(r.getId(), on(departure), null));
    }

    // ---------------------------------------------------------------- persistence

    @Test
    void theStateSurvivesReloadingFromTheDatabase() {
        book(1, departure, returnTrip);
        book(2, departure, returnTrip);
        Reservation r3 = book(3, departure, returnTrip);
        Reservation r4 = book(4, departure, null);

        ctx.store.loadAll(); // what happens when the application restarts

        Reservation a = ctx.store.getReservation(r3.getId());
        Reservation b = ctx.store.getReservation(r4.getId());
        assertEquals(BookingStatus.WAITING, a.getDeparture().getStatus());
        assertEquals(BookingStatus.CONFIRMED, a.getReturnLeg().getStatus());
        assertEquals(1, a.getDeparture().queuePosition());
        assertEquals(2, b.getDeparture().queuePosition());
        assertEquals(2, ctx.store.getTrip(departure.getId()).waitingCount());
        assertEquals(3, ctx.store.getTrip(returnTrip.getId()).confirmedCount());
    }

    @Test
    void theWaitingOrderSurvivesReloadingAfterACancellation() {
        book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Reservation r4 = book(4, departure, null);
        ctx.reservations.cancelReservation(3);
        ctx.store.loadAll();

        assertEquals(1, ctx.store.getReservation(r4.getId()).getDeparture().queuePosition());
        assertEquals(BookingStatus.CANCELLED, ctx.store.getReservation(r3.getId()).getDeparture().getStatus());
    }

    // ---------------------------------------------------------------- referential integrity

    @Test
    void aStudentWithActiveBookingsCannotBeDeleted() {
        book(1, departure, null);
        Student student = ctx.store.getStudent("100001");
        assertThrows(AppException.class, () -> ctx.students.delete(student));
        assertNotNull(ctx.store.getStudent("100001"));
    }

    @Test
    void aStudentWithOnlyCancelledHistoryCanBeDeleted() {
        Reservation r = book(1, departure, null);
        ctx.reservations.cancelReservation(r.getId());
        ctx.students.delete(ctx.store.getStudent("100001"));
        assertNull(ctx.store.getStudent("100001"));
        assertEquals(0, ctx.store.reservationList().size());
    }

    @Test
    void aTripWithBookingsCannotBeDeleted() {
        book(1, departure, null);
        assertThrows(AppException.class, () -> ctx.trips.delete(departure));
        assertNotNull(ctx.store.getTrip(departure.getId()));
    }

    @Test
    void aBusWithTripsCannotBeDeleted() {
        assertThrows(AppException.class, () -> ctx.buses.delete(departure.getBus()));
    }

    @Test
    void aGovernorateWithTripsCannotBeDeleted() {
        assertThrows(AppException.class, () -> ctx.governorates.delete(tanta));
    }

    @Test
    void duplicateStudentIdIsRejected() {
        assertThrows(AppException.class, () ->
                ctx.students.add("100001", "Someone", "01000000000", tanta, "Science", "Math"));
    }

    @Test
    void emptyRequiredFieldsAreRejected() {
        assertThrows(AppException.class, () -> ctx.students.add("200001", "  ", "01000000000", tanta, "Science", "Math"));
        assertThrows(AppException.class, () -> ctx.students.add("200001", "Name", "01000000000", null, "Science", "Math"));
        assertThrows(AppException.class, () -> ctx.students.add("abc", "Name", "01000000000", tanta, "Science", "Math"));
    }

    // ---------------------------------------------------------------- trips and buses

    @Test
    void aTripCannotHaveMoreSeatsThanItsBus() {
        Bus small = ctx.buses.add("BUS-S", 4, BusStatus.AVAILABLE);
        assertThrows(AppException.class, () ->
                ctx.trips.add(tanta, small, TripType.DEPARTURE, LocalTime.of(12, 0), 9));
    }

    @Test
    void aBusCannotRunTwoTripsAtTheSameTime() {
        assertThrows(AppException.class, () ->
                ctx.trips.add(tanta, departure.getBus(), TripType.RETURN, LocalTime.of(6, 30), 2));
    }

    @Test
    void growingATripPromotesWaitingStudents() {
        book(1, departure, null);
        book(2, departure, null);
        Reservation r3 = book(3, departure, null);
        Reservation r4 = book(4, departure, null);

        ctx.trips.update(departure, departure.getBus(), departure.getTime(), 3);

        assertEquals(BookingStatus.CONFIRMED, fresh(r3).getDeparture().getStatus());
        assertEquals(3, fresh(r3).getDeparture().getSeatNo());
        assertEquals(BookingStatus.WAITING, fresh(r4).getDeparture().getStatus());
    }

    @Test
    void aTripCannotShrinkBelowAnOccupiedSeat() {
        ctx.reservations.createReservation("100001", tanta.getId(), null, new LegRequest(returnTrip.getId(), 5));
        assertThrows(AppException.class, () ->
                ctx.trips.update(returnTrip, returnTrip.getBus(), returnTrip.getTime(), 3));
    }

    // ---------------------------------------------------------------- BST lookups

    @Test
    void studentsAreFoundThroughTheBst() {
        Student s = ctx.store.getStudent("100003");
        assertNotNull(s);
        assertEquals("Student 3", s.getFullName());
        assertNull(ctx.store.getStudent("999999"));
        assertEquals(5, ctx.store.students().size());
    }

    @Test
    void reservationsAreFoundByReservationIdAndByStudentId() {
        Reservation r = book(2, departure, returnTrip);
        assertEquals(r.getId(), ctx.reservationDao.findById(r.getId()).getId());
        assertEquals(1, ctx.reservationDao.findByStudent("100002").size());
        assertEquals(1, ctx.reservationDao.search("100002").size());
        assertEquals(1, ctx.reservationDao.search(String.valueOf(r.getId())).size());
        assertEquals(1, ctx.reservationDao.search("student 2").size());
    }

    @Test
    void studentHistoryKeepsEveryReservationInOrder() {
        Reservation first = book(1, departure, null);
        ctx.reservations.cancelReservation(first.getId());
        Reservation second = book(1, departure, returnTrip);

        Student student = ctx.store.getStudent("100001");
        assertEquals(2, student.getHistory().size());
        assertEquals(first.getId(), student.getHistory().get(0).getId());
        assertEquals(second.getId(), student.getHistory().get(1).getId());
    }
}
