package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.datastructures.MyBST;
import edu.busreservation.datastructures.MyLinkedList;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.utils.TimeUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * The in-memory copy of the database, organised with the hand-made data
 * structures:
 * <ul>
 *   <li>one MyBST per entity (students by Student ID, everything else by numeric id)</li>
 *   <li>one MyLinkedList with every reservation in creation order</li>
 *   <li>inside every Trip: a SeatArray and a MyQueue (see the Trip class)</li>
 * </ul>
 * SQLite stays the permanent storage. loadAll() rebuilds everything from it at
 * start-up and whenever the in-memory state has to be re-synchronised (after an
 * undo or a failed transaction).
 */
public class DataStore {

    private final DatabaseConnection db;

    private final MyBST<Integer, Governorate> governorates = new MyBST<>();
    private final MyBST<Integer, Bus> buses = new MyBST<>();
    private final MyBST<String, Student> students = new MyBST<>();
    private final MyBST<Integer, Trip> trips = new MyBST<>();
    private final MyBST<Integer, Reservation> reservations = new MyBST<>();
    private final MyLinkedList<Reservation> reservationList = new MyLinkedList<>();

    private long queueCounter;

    public DataStore(DatabaseConnection db) {
        this.db = db;
    }

    // ---------------------------------------------------------------- lookups (all BST searches)

    public Governorate getGovernorate(int id) {
        return governorates.search(id);
    }

    public Bus getBus(int id) {
        return buses.search(id);
    }

    public Student getStudent(String studentId) {
        return studentId == null ? null : students.search(studentId.trim());
    }

    public Trip getTrip(int id) {
        return trips.search(id);
    }

    public Reservation getReservation(int id) {
        return reservations.search(id);
    }

    // ---------------------------------------------------------------- collections (BST in-order traversals)

    public MyBST<Integer, Governorate> governorateIndex() {
        return governorates;
    }

    public MyBST<Integer, Bus> busIndex() {
        return buses;
    }

    public MyBST<String, Student> studentIndex() {
        return students;
    }

    public MyBST<Integer, Trip> tripIndex() {
        return trips;
    }

    public MyBST<Integer, Reservation> reservationIndex() {
        return reservations;
    }

    public MyLinkedList<Governorate> governorates() {
        return governorates.inorderTraversal();
    }

    public MyLinkedList<Bus> buses() {
        return buses.inorderTraversal();
    }

    public MyLinkedList<Student> students() {
        return students.inorderTraversal();
    }

    public MyLinkedList<Trip> trips() {
        return trips.inorderTraversal();
    }

    /** Every reservation in the order it was created. */
    public MyLinkedList<Reservation> reservationList() {
        return reservationList;
    }

    // ---------------------------------------------------------------- reservation registry

    /** Registers a reservation in the BST, the global list and the student's history. */
    public void addReservation(Reservation reservation) {
        reservations.insert(reservation.getId(), reservation);
        reservationList.insert(reservation);
        reservation.getStudent().getHistory().insert(reservation);
    }

    /** Removes a reservation from the BST, the global list and the student's history. */
    public void removeReservation(Reservation reservation) {
        reservations.delete(reservation.getId());
        reservationList.delete(reservation);
        reservation.getStudent().getHistory().delete(reservation);
    }

    public long nextQueueSeq() {
        queueCounter++;
        return queueCounter;
    }

    // ---------------------------------------------------------------- loading from SQLite

    /** Rebuilds the whole in-memory state from the database. */
    public void loadAll() {
        governorates.clear();
        buses.clear();
        students.clear();
        trips.clear();
        reservations.clear();
        reservationList.clear();

        List<Governorate> govRows = db.query("SELECT id, name FROM governorates ORDER BY id",
                rs -> new Governorate(rs.getInt(1), rs.getString(2)));
        bulkInsert(governorates, govRows, Governorate::getId);

        List<Bus> busRows = db.query("SELECT id, bus_number, capacity, status FROM buses ORDER BY id",
                rs -> new Bus(rs.getInt(1), rs.getString(2), rs.getInt(3), BusStatus.valueOf(rs.getString(4))));
        bulkInsert(buses, busRows, Bus::getId);

        List<Student> studentRows = db.query(
                "SELECT student_id, full_name, phone, governorate_id, faculty, department FROM students ORDER BY student_id",
                rs -> new Student(rs.getString(1), rs.getString(2), rs.getString(3),
                        governorates.search(rs.getInt(4)), rs.getString(5), rs.getString(6)));
        bulkInsert(students, studentRows, Student::getStudentId);

        List<Trip> tripRows = db.query(
                "SELECT id, governorate_id, bus_id, trip_type, trip_time, capacity FROM trips ORDER BY id",
                rs -> new Trip(rs.getInt(1), governorates.search(rs.getInt(2)), buses.search(rs.getInt(3)),
                        TripType.valueOf(rs.getString(4)), TimeUtils.fromStore(rs.getString(5)), rs.getInt(6)));
        bulkInsert(trips, tripRows, Trip::getId);

        loadReservations();
    }

    private void loadReservations() {
        List<Reservation> rows = db.query(
                "SELECT id, student_id, governorate_id, created_at FROM reservations ORDER BY id",
                rs -> new Reservation(rs.getInt(1), students.search(rs.getString(2)),
                        governorates.search(rs.getInt(3)), LocalDateTime.parse(rs.getString(4))));
        bulkInsert(reservations, rows, Reservation::getId);
        for (Reservation r : rows) {
            reservationList.insert(r);
            r.getStudent().getHistory().insert(r);
        }

        // Waiting students are read in arrival order, so enqueueing them rebuilds each FIFO queue exactly.
        db.query("SELECT id, reservation_id, trip_id, leg, status, seat_no, queue_seq "
                        + "FROM trip_reservations ORDER BY COALESCE(queue_seq, 0), id",
                rs -> {
                    Reservation reservation = reservations.search(rs.getInt(2));
                    Trip trip = trips.search(rs.getInt(3));
                    Booking booking = new Booking(reservation, reservation.getStudent(), trip,
                            TripType.valueOf(rs.getString(4)));
                    booking.setId(rs.getInt(1));
                    booking.setStatus(BookingStatus.valueOf(rs.getString(5)));
                    booking.setSeatNo(rs.getInt(6));
                    booking.setQueueSeq(rs.getLong(7));
                    reservation.setBooking(booking.getLeg(), booking);
                    if (booking.getStatus() == BookingStatus.CONFIRMED) {
                        trip.getSeats().assign(booking.getSeatNo(), booking);
                    } else if (booking.getStatus() == BookingStatus.WAITING) {
                        trip.getWaiting().enqueue(booking);
                    }
                    return booking;
                });

        queueCounter = db.queryLong("SELECT COALESCE(MAX(queue_seq), 0) FROM trip_reservations");
    }

    /**
     * Inserts already-sorted data into a BST starting from the middle element, then
     * the middle of each half. This keeps the tree balanced, so lookups stay O(log n)
     * even though the ids were sorted.
     */
    private <K extends Comparable<K>, V> void bulkInsert(MyBST<K, V> tree, List<V> sorted, Function<V, K> keyOf) {
        insertRange(tree, sorted, keyOf, 0, sorted.size() - 1);
    }

    private <K extends Comparable<K>, V> void insertRange(MyBST<K, V> tree, List<V> sorted,
                                                          Function<V, K> keyOf, int low, int high) {
        if (low > high) {
            return;
        }
        int middle = (low + high) >>> 1;
        V value = sorted.get(middle);
        tree.insert(keyOf.apply(value), value);
        insertRange(tree, sorted, keyOf, low, middle - 1);
        insertRange(tree, sorted, keyOf, middle + 1, high);
    }
}
