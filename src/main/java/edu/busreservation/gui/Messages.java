package edu.busreservation.gui;

import edu.busreservation.models.Booking;
import edu.busreservation.services.ReservationService;
import edu.busreservation.utils.AlertUtils;

/** Turns the result of a reservation operation into notifications. */
public final class Messages {

    private Messages() {
    }

    /** Shows the success message, plus one note per waiting student who was promoted by the operation. */
    public static void report(String success, ReservationService.OperationResult result) {
        AlertUtils.success(success);
        for (Booking promoted : result.getPromoted()) {
            AlertUtils.info(promoted.getStudent().getFullName() + " moved from the waiting list to seat "
                    + promoted.getSeatNo() + " on " + promoted.getTrip().fullLabel());
        }
    }
}
