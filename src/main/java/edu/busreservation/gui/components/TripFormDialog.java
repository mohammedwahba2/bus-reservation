package edu.busreservation.gui.components;

import edu.busreservation.models.Booking;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import edu.busreservation.utils.TimeUtils;
import edu.busreservation.utils.ValidationUtils;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** The add/edit form for a trip, shared by the Trip schedule and Governorates screens. */
public final class TripFormDialog {

    private TripFormDialog() {
    }

    /**
     * Opens the form.
     *
     * @param existing     the trip to edit, or null to create one
     * @param presetGov    governorate to preselect when creating (may be null)
     * @param presetType   direction to preselect when creating (may be null)
     * @return true when the trip was saved
     */
    public static boolean open(Window owner, AppContext ctx, Trip existing, Governorate presetGov, TripType presetType) {
        ComboBox<Governorate> governorate = new ComboBox<>(FXCollections.observableArrayList(ctx.governorates.all()));
        ComboBox<TripType> type = new ComboBox<>(FXCollections.observableArrayList(TripType.values()));
        type.setConverter(UI.converter(TripType::label));
        List<Bus> usable = new ArrayList<>();
        for (Bus b : ctx.buses.all()) {
            if (b.getStatus() == BusStatus.AVAILABLE || (existing != null && existing.getBus() == b)) {
                usable.add(b);
            }
        }
        ComboBox<Bus> bus = new ComboBox<>(FXCollections.observableArrayList(usable));
        TextField time = new TextField();
        TextField capacity = new TextField();
        time.setPromptText("e.g. 7:30 AM");
        governorate.setPromptText("Select");
        type.setPromptText("Select");
        bus.setPromptText("Select");

        if (existing != null) {
            governorate.setValue(existing.getGovernorate());
            type.setValue(existing.getType());
            governorate.setDisable(true);
            type.setDisable(true);
            bus.setValue(existing.getBus());
            time.setText(TimeUtils.display(existing.getTime()));
            capacity.setText(String.valueOf(existing.getCapacity()));
        } else {
            if (presetGov != null) {
                governorate.setValue(presetGov);
                governorate.setDisable(true);
            }
            if (presetType != null) {
                type.setValue(presetType);
                type.setDisable(true);
            }
        }
        bus.valueProperty().addListener((obs, oldBus, newBus) -> {
            if (newBus != null && capacity.getText().isBlank()) {
                capacity.setText(String.valueOf(newBus.getCapacity()));
            }
        });

        boolean[] saved = {false};
        FormDialog dialog = new FormDialog(owner, existing == null ? "Add trip" : "Edit trip",
                existing == null ? "A bus cannot run two trips at the same time."
                        : "The governorate and direction of a trip cannot change.")
                .field("Governorate", governorate)
                .field("Direction", type)
                .field("Time", time)
                .field("Bus", bus)
                .wideField("Seats on this trip", capacity)
                .primaryText(existing == null ? "Add trip" : "Save changes");
        dialog.onSubmit(() -> {
            ValidationUtils.requireSelection("a governorate", governorate.getValue());
            ValidationUtils.requireSelection("a direction", type.getValue());
            LocalTime parsed = TimeUtils.parseFlexible(time.getText());
            ValidationUtils.requireSelection("a bus", bus.getValue());
            int seats = ValidationUtils.requireInt("Seats", capacity.getText(), 1, 80);
            if (existing == null) {
                ctx.trips.add(governorate.getValue(), bus.getValue(), type.getValue(), parsed, seats);
            } else {
                List<Booking> promoted = ctx.trips.update(existing, bus.getValue(), parsed, seats);
                if (!promoted.isEmpty()) {
                    AlertUtils.info(promoted.size() + " waiting student(s) received the new seats");
                }
            }
            saved[0] = true;
        });
        dialog.showAndWait();
        if (saved[0]) {
            AlertUtils.success(existing == null ? "Trip added" : "Trip updated");
        }
        return saved[0];
    }
}
