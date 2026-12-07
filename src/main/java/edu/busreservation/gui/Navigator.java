package edu.busreservation.gui;

import edu.busreservation.models.Reservation;
import edu.busreservation.models.Trip;

/** Lets a screen move to another screen inside the main window (no extra windows). */
public interface Navigator {

    void show(Route route);

    /** Opens the Reservation Details screen. */
    void openReservation(Reservation reservation);

    /** Opens the reservation form: a new reservation when the argument is null, otherwise an edit. */
    void openReservationForm(Reservation editing);

    /** Opens the seat map with the given trip selected. */
    void openSeatMap(Trip trip);

    /** Re-reads the Undo state (the sidebar button shows what would be undone). */
    void refreshUndo();
}
