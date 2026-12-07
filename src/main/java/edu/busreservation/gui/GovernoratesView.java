package edu.busreservation.gui;

import edu.busreservation.gui.components.FormDialog;
import edu.busreservation.gui.components.TripFormDialog;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Governorates on the left; for the selected one, its departure and return
 * schedules on the right (each time can be added, edited or deleted).
 */
public class GovernoratesView extends BaseView {

    private final TableView<Governorate> table = UI.table("No governorates yet.");
    private final VBox schedule = new VBox(16);
    private final Button editButton = UI.button("Rename", "fth-edit-2", "secondary");
    private final Button deleteButton = UI.button("Delete", "fth-trash-2", "danger");

    public GovernoratesView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        Button addButton = UI.button("Add governorate", "fth-plus", "primary");
        addButton.setOnAction(e -> openNameForm(null));
        editButton.setOnAction(e -> openNameForm(table.getSelectionModel().getSelectedItem()));
        deleteButton.setOnAction(e -> delete());

        UI.addColumns(table,
                UI.textColumn("Governorate / city", Governorate::getName, 170),
                UI.textColumn("Students", g -> String.valueOf(ctx.governorates.studentCount(g)), 80),
                UI.textColumn("Trips", g -> String.valueOf(ctx.governorates.tripCount(g)), 70));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            updateButtons();
            showSchedule(n);
        });
        table.setMinWidth(360);
        table.setPrefWidth(380);
        table.setMaxWidth(420);

        HBox actions = UI.hbox(8, editButton, deleteButton);
        VBox left = new VBox(12, actions, table);
        VBox.setVgrow(table, Priority.ALWAYS);

        schedule.setMinWidth(420);
        HBox.setHgrow(schedule, Priority.ALWAYS);
        HBox content = new HBox(24, left, schedule);
        VBox.setVgrow(content, Priority.ALWAYS);

        getChildren().addAll(header("Governorates", "Cities the buses serve, and when they leave and return", addButton), content);
        updateButtons();
        showSchedule(null);
    }

    @Override
    public void refresh() {
        Governorate selected = table.getSelectionModel().getSelectedItem();
        table.setItems(FXCollections.observableArrayList(ctx.governorates.all()));
        if (selected != null) {
            table.getSelectionModel().select(ctx.store.getGovernorate(selected.getId()));
        } else if (!table.getItems().isEmpty()) {
            table.getSelectionModel().selectFirst();
        }
        updateButtons();
        showSchedule(table.getSelectionModel().getSelectedItem());
    }

    private void updateButtons() {
        boolean selected = table.getSelectionModel().getSelectedItem() != null;
        editButton.setDisable(!selected);
        deleteButton.setDisable(!selected);
    }

    // ---------------------------------------------------------------- schedule editor

    private void showSchedule(Governorate gov) {
        schedule.getChildren().clear();
        if (gov == null) {
            schedule.getChildren().add(UI.card(UI.label("Schedule", "h2"),
                    UI.wrapped("Select a governorate to manage its departure and return times.", "muted")));
            return;
        }
        schedule.getChildren().addAll(scheduleCard(gov, TripType.DEPARTURE), scheduleCard(gov, TripType.RETURN));
    }

    private VBox scheduleCard(Governorate gov, TripType type) {
        List<Trip> trips = ctx.trips.find(gov, type);
        Button add = UI.button("Add time", "fth-plus", "secondary");
        add.setOnAction(e -> {
            if (TripFormDialog.open(owner(), ctx, null, gov, type)) {
                nav.refreshUndo();
                refresh();
            }
        });
        VBox card = UI.card(UI.hbox(8,
                new VBox(2, UI.label(type.label() + " times", "h2"),
                        UI.label(gov.getName() + " · " + trips.size() + " trip(s)", "caption")),
                UI.hgrow(), add));
        card.setSpacing(8);

        if (trips.isEmpty()) {
            card.getChildren().add(UI.label("No " + type.label().toLowerCase() + " trips yet.", "muted"));
            return card;
        }
        VBox rows = new VBox();
        for (int i = 0; i < trips.size(); i++) {
            Trip t = trips.get(i);
            Label time = UI.label(t.timeText(), "board-time");
            VBox info = new VBox(2, UI.label("Bus " + t.getBus().getBusNumber(), "strong"),
                    UI.label(t.confirmedCount() + " of " + t.getCapacity() + " seats reserved"
                            + (t.waitingCount() > 0 ? " · " + t.waitingCount() + " waiting" : ""), "caption"));
            Button edit = UI.iconButton("fth-edit-2", "Edit this trip");
            edit.setOnAction(e -> {
                if (TripFormDialog.open(owner(), ctx, t, null, null)) {
                    nav.refreshUndo();
                    refresh();
                }
            });
            Button remove = UI.iconButton("fth-trash-2", "Delete this trip");
            remove.setOnAction(e -> deleteTrip(t));
            HBox row = new HBox(12, time, info, UI.hgrow(), edit, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add(i == trips.size() - 1 ? "board-row-last" : "board-row");
            rows.getChildren().add(row);
        }
        card.getChildren().add(rows);
        return card;
    }

    private void deleteTrip(Trip trip) {
        if (!AlertUtils.confirm(owner(), "Delete trip", "Delete " + trip.fullLabel() + "? This cannot be undone.",
                "Delete", true)) {
            return;
        }
        try {
            ctx.trips.delete(trip);
            nav.refreshUndo();
            AlertUtils.success("Trip deleted");
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
    }

    // ---------------------------------------------------------------- governorate CRUD

    private void openNameForm(Governorate existing) {
        TextField name = new TextField();
        name.setPromptText("e.g. Damietta");
        if (existing != null) {
            name.setText(existing.getName());
        }
        FormDialog dialog = new FormDialog(owner(), existing == null ? "Add governorate" : "Rename governorate",
                existing == null ? "Add a new city. You can schedule its trips afterwards." : null)
                .width(440)
                .wideField("Name", name)
                .primaryText(existing == null ? "Add governorate" : "Save");
        dialog.onSubmit(() -> {
            if (existing == null) {
                ctx.governorates.add(name.getText());
            } else {
                ctx.governorates.rename(existing, name.getText());
            }
        });
        if (dialog.showAndWait()) {
            AlertUtils.success(existing == null ? "Governorate added" : "Governorate renamed");
            refresh();
        }
    }

    private void delete() {
        Governorate gov = table.getSelectionModel().getSelectedItem();
        if (gov == null) {
            return;
        }
        if (!AlertUtils.confirm(owner(), "Delete governorate",
                "Delete " + gov.getName() + "? It can only be deleted when it has no trips and no students.",
                "Delete", true)) {
            return;
        }
        try {
            ctx.governorates.delete(gov);
            AlertUtils.success("Governorate deleted");
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
    }
}
