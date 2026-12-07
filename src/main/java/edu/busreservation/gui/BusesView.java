package edu.busreservation.gui;

import edu.busreservation.gui.components.FormDialog;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Trip;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import edu.busreservation.utils.ValidationUtils;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Fleet management. Selecting a bus shows the trips it runs and how full they are. */
public class BusesView extends BaseView {

    private final TableView<Bus> table = UI.table("No buses yet. Add the first one.");
    private final VBox details = UI.card();
    private final Button editButton = UI.button("Edit", "fth-edit-2", "secondary");
    private final Button deleteButton = UI.button("Delete", "fth-trash-2", "danger");

    public BusesView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        Button addButton = UI.button("Add bus", "fth-plus", "primary");
        addButton.setOnAction(e -> openForm(null));
        editButton.setOnAction(e -> openForm(table.getSelectionModel().getSelectedItem()));
        deleteButton.setOnAction(e -> delete());

        UI.addColumns(table,
                UI.textColumn("Bus ID", b -> String.valueOf(b.getId()), 70),
                UI.textColumn("Bus number", Bus::getBusNumber, 120),
                UI.textColumn("Capacity", b -> b.getCapacity() + " seats", 100),
                UI.textColumn("Assigned trips", b -> String.valueOf(ctx.buses.tripsOf(b).size()), 110),
                UI.nodeColumn("Status", b -> UI.busStatusBadge(b.getStatus()), 120));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            updateButtons();
            showDetails(n);
        });

        details.setPrefWidth(380);
        details.setMinWidth(340);
        details.setMaxWidth(420);
        HBox content = new HBox(16, table, details);
        HBox.setHgrow(table, Priority.ALWAYS);
        VBox.setVgrow(content, Priority.ALWAYS);

        HBox toolbar = UI.hbox(8, UI.hgrow(), editButton, deleteButton);
        getChildren().addAll(header("Buses", "The fleet and the trips each bus runs", addButton), toolbar, content);
        updateButtons();
        showDetails(null);
    }

    @Override
    public void refresh() {
        Bus selected = table.getSelectionModel().getSelectedItem();
        table.setItems(FXCollections.observableArrayList(ctx.buses.all()));
        if (selected != null) {
            Bus again = ctx.store.getBus(selected.getId());
            table.getSelectionModel().select(again);
        }
        updateButtons();
        showDetails(table.getSelectionModel().getSelectedItem());
    }

    private void updateButtons() {
        boolean selected = table.getSelectionModel().getSelectedItem() != null;
        editButton.setDisable(!selected);
        deleteButton.setDisable(!selected);
    }

    private void showDetails(Bus bus) {
        details.getChildren().clear();
        if (bus == null) {
            details.getChildren().addAll(UI.label("Bus details", "h2"),
                    UI.wrapped("Select a bus to see its trips and seat usage.", "muted"));
            return;
        }
        List<Trip> trips = ctx.buses.tripsOf(bus);
        trips.sort((a, b) -> a.getTime().compareTo(b.getTime()));
        int booked = 0;
        int seats = 0;
        for (Trip t : trips) {
            booked += t.confirmedCount();
            seats += t.getCapacity();
        }
        details.getChildren().addAll(
                UI.hbox(8, UI.label(bus.getBusNumber(), "h2"), UI.hgrow(), UI.busStatusBadge(bus.getStatus())),
                UI.label(bus.getCapacity() + " seats · " + trips.size() + " trip(s)", "caption"),
                UI.label("Reserved " + booked + " of " + seats + " seats across its trips", "caption"),
                UI.meter(seats == 0 ? 0 : (double) booked / seats, ""),
                UI.divider());
        if (trips.isEmpty()) {
            details.getChildren().add(UI.wrapped("This bus has no trips yet. It can be deleted.", "muted"));
            return;
        }
        VBox rows = new VBox(0);
        for (Trip t : trips) {
            Label time = UI.label(t.timeText(), "strong");
            time.setMinWidth(76);
            VBox info = new VBox(2, UI.label(t.getGovernorate().getName() + " · " + t.getType().label(), "caption"));
            Label load = UI.label(t.confirmedCount() + "/" + t.getCapacity() + " seats", "caption");
            HBox row = new HBox(12, time, info, UI.hgrow(), load);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("board-row");
            row.setCursor(Cursor.HAND);
            row.setOnMouseClicked(ev -> nav.openSeatMap(t));
            rows.getChildren().add(row);
        }
        details.getChildren().add(rows);
    }

    private void openForm(Bus existing) {
        TextField number = new TextField();
        TextField capacity = new TextField();
        ComboBox<BusStatus> status = new ComboBox<>(FXCollections.observableArrayList(BusStatus.values()));
        status.setValue(BusStatus.AVAILABLE);
        status.setConverter(new javafx.util.StringConverter<BusStatus>() {
            @Override
            public String toString(BusStatus value) {
                return value == null ? "" : value.label();
            }

            @Override
            public BusStatus fromString(String text) {
                return null;
            }
        });
        number.setPromptText("e.g. BUS-401");
        capacity.setPromptText("1 - " + edu.busreservation.managers.BusManager.MAX_CAPACITY);
        if (existing != null) {
            number.setText(existing.getBusNumber());
            capacity.setText(String.valueOf(existing.getCapacity()));
            status.setValue(existing.getStatus());
        }
        FormDialog dialog = new FormDialog(owner(), existing == null ? "Add bus" : "Edit bus",
                "A bus under maintenance cannot take new reservations or trips.")
                .field("Bus number", number)
                .field("Capacity (seats)", capacity)
                .wideField("Status", status)
                .primaryText(existing == null ? "Add bus" : "Save changes");
        dialog.onSubmit(() -> {
            int seats = ValidationUtils.requireInt("Capacity", capacity.getText(), 1,
                    edu.busreservation.managers.BusManager.MAX_CAPACITY);
            if (existing == null) {
                ctx.buses.add(number.getText(), seats, status.getValue());
            } else {
                ctx.buses.update(existing, number.getText(), seats, status.getValue());
            }
        });
        if (dialog.showAndWait()) {
            AlertUtils.success(existing == null ? "Bus added" : "Bus updated");
            refresh();
        }
    }

    private void delete() {
        Bus bus = table.getSelectionModel().getSelectedItem();
        if (bus == null) {
            return;
        }
        if (!AlertUtils.confirm(owner(), "Delete bus", "Delete " + bus.getBusNumber() + "? This cannot be undone.",
                "Delete", true)) {
            return;
        }
        try {
            ctx.buses.delete(bus);
            AlertUtils.success("Bus deleted");
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
    }
}
