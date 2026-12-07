package edu.busreservation.services;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.database.DatabaseInitializer;
import edu.busreservation.managers.BusManager;
import edu.busreservation.managers.DataStore;
import edu.busreservation.managers.GovernorateManager;
import edu.busreservation.managers.ReservationManager;
import edu.busreservation.managers.StudentManager;
import edu.busreservation.managers.TripManager;

/**
 * Wires every layer together: database, in-memory data structures, managers and
 * services. Screens receive one AppContext and use whatever they need from it.
 */
public class AppContext {

    public final DatabaseConnection db;
    public final DataStore store;
    public final UndoManager undo;
    public final StudentManager students;
    public final GovernorateManager governorates;
    public final BusManager buses;
    public final TripManager trips;
    public final ReservationManager reservationDao;
    public final WaitingListService waitingList;
    public final ReservationService reservations;
    public final StatsService stats;
    public final AuthService auth;

    private AppContext(DatabaseConnection db) {
        this.db = db;
        this.store = new DataStore(db);
        this.undo = new UndoManager();
        this.reservationDao = new ReservationManager(db, store);
        this.waitingList = new WaitingListService(store, reservationDao);
        this.students = new StudentManager(db, store, undo);
        this.governorates = new GovernorateManager(db, store);
        this.buses = new BusManager(db, store);
        this.trips = new TripManager(db, store, waitingList, undo);
        this.reservations = new ReservationService(db, store, reservationDao, waitingList, undo);
        this.stats = new StatsService(store);
        this.auth = new AuthService(db);
    }

    /**
     * Creates the schema when needed, loads the data into memory and, when asked and
     * the database is empty, fills it with the demo data.
     */
    public static AppContext open(DatabaseConnection db, boolean seedWhenEmpty) {
        DatabaseInitializer.initialize(db);
        AppContext ctx = new AppContext(db);
        ctx.auth.ensureDefaultAdmin();
        ctx.store.loadAll();
        if (seedWhenEmpty && ctx.store.governorateIndex().isEmpty()) {
            SampleDataSeeder.seed(ctx);
        }
        return ctx;
    }
}
