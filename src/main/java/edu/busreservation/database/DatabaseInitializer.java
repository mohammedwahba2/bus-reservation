package edu.busreservation.database;

/**
 * Creates the SQLite schema. Everything uses "IF NOT EXISTS", so running it on an
 * existing database is safe.
 * <p>
 * Design notes:
 * <ul>
 *   <li>trip_reservations stores each leg of a reservation as its own row, so the
 *       departure and the return trip have independent status and seat.</li>
 *   <li>Partial unique indexes enforce the main rules inside the database too:
 *       one active booking per student per trip, one confirmed student per seat.</li>
 * </ul>
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize(DatabaseConnection db) {
        db.execute("""
                CREATE TABLE IF NOT EXISTS admins (
                    username      TEXT PRIMARY KEY,
                    full_name     TEXT NOT NULL,
                    salt          TEXT NOT NULL,
                    password_hash TEXT NOT NULL
                )""");

        db.execute("""
                CREATE TABLE IF NOT EXISTS governorates (
                    id   INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE COLLATE NOCASE
                )""");

        db.execute("""
                CREATE TABLE IF NOT EXISTS buses (
                    id         INTEGER PRIMARY KEY AUTOINCREMENT,
                    bus_number TEXT NOT NULL UNIQUE COLLATE NOCASE,
                    capacity   INTEGER NOT NULL CHECK (capacity BETWEEN 1 AND 80),
                    status     TEXT NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN ('AVAILABLE','MAINTENANCE'))
                )""");

        db.execute("""
                CREATE TABLE IF NOT EXISTS students (
                    student_id     TEXT PRIMARY KEY,
                    full_name      TEXT NOT NULL,
                    phone          TEXT NOT NULL,
                    governorate_id INTEGER NOT NULL REFERENCES governorates(id),
                    faculty        TEXT NOT NULL,
                    department     TEXT NOT NULL
                )""");

        db.execute("""
                CREATE TABLE IF NOT EXISTS trips (
                    id             INTEGER PRIMARY KEY AUTOINCREMENT,
                    governorate_id INTEGER NOT NULL REFERENCES governorates(id),
                    bus_id         INTEGER NOT NULL REFERENCES buses(id),
                    trip_type      TEXT NOT NULL CHECK (trip_type IN ('DEPARTURE','RETURN')),
                    trip_time      TEXT NOT NULL,
                    capacity       INTEGER NOT NULL CHECK (capacity >= 1),
                    UNIQUE (governorate_id, trip_type, trip_time)
                )""");
        // A bus cannot run two trips at the same time.
        db.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_trips_bus_time ON trips(bus_id, trip_time)");

        db.execute("""
                CREATE TABLE IF NOT EXISTS reservations (
                    id             INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id     TEXT NOT NULL REFERENCES students(student_id),
                    governorate_id INTEGER NOT NULL REFERENCES governorates(id),
                    created_at     TEXT NOT NULL
                )""");

        db.execute("""
                CREATE TABLE IF NOT EXISTS trip_reservations (
                    id             INTEGER PRIMARY KEY AUTOINCREMENT,
                    reservation_id INTEGER NOT NULL REFERENCES reservations(id) ON DELETE CASCADE,
                    student_id     TEXT NOT NULL REFERENCES students(student_id),
                    trip_id        INTEGER NOT NULL REFERENCES trips(id),
                    leg            TEXT NOT NULL CHECK (leg IN ('DEPARTURE','RETURN')),
                    status         TEXT NOT NULL CHECK (status IN ('CONFIRMED','WAITING','CANCELLED')),
                    seat_no        INTEGER,
                    queue_seq      INTEGER,
                    updated_at     TEXT
                )""");
        db.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_leg_per_reservation ON trip_reservations(reservation_id, leg)");
        db.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_active_student_trip ON trip_reservations(student_id, trip_id) WHERE status <> 'CANCELLED'");
        db.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_trip_seat ON trip_reservations(trip_id, seat_no) WHERE status = 'CONFIRMED'");
    }
}
