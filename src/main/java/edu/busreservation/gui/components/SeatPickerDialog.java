package edu.busreservation.gui.components;

import edu.busreservation.models.Trip;
import edu.busreservation.utils.AppException;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** A modal seat chooser used while creating or editing a reservation. */
public final class SeatPickerDialog {

    private SeatPickerDialog() {
    }

    /**
     * Returns the chosen seat number, 0 when the user asked for automatic assignment,
     * or null when the dialog was cancelled.
     */
    public static Integer pick(Window owner, Trip trip, int currentSeat) {
        int[] result = {-1};
        Label hint = UI.label(currentSeat > 0 ? "Seat " + currentSeat + " selected" : "Choose a free seat", "muted");

        SeatMapPane map = new SeatMapPane(trip, false, currentSeat, seat -> {
            result[0] = seat;
            hint.setText("Seat " + seat + " selected");
        });
        if (currentSeat > 0) {
            result[0] = currentSeat;
        }

        FormDialog dialog = new FormDialog(owner, "Choose a seat",
                trip.fullLabel() + " · " + trip.availableSeats() + " of " + trip.getCapacity() + " seats free")
                .width(420)
                .primaryText("Use this seat");

        Button auto = UI.button("Assign automatically", "fth-zap", "secondary");
        auto.setOnAction(e -> {
            result[0] = 0;
            dialog.closeWithSuccess();
        });

        VBox body = new VBox(16, map, SeatMapPane.legend(true), hint, auto);
        body.setAlignment(Pos.CENTER);
        dialog.content(body);
        dialog.onSubmit(() -> {
            if (result[0] < 1) {
                throw new AppException("Pick a seat on the map, or use automatic assignment");
            }
        });

        return dialog.showAndWait() ? Integer.valueOf(result[0]) : null;
    }
}
