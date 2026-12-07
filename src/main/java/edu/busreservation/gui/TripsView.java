package edu.busreservation.gui;

import edu.busreservation.gui.components.TripFormDialog;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All trips in one table, with filters by governorate, direction and free text. */
public class TripsView extends BaseView {

    private static final String ALL = "All";

    private final TableView<Trip> table = UI.table("No trips match the filters.");
    private final ComboBox<Object> governorateFilter = new ComboBox<>();
    private final ComboBox<Object> typeFilter = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final Label count = UI.label("", "caption");
    private final Button editButton = UI.button("Edit", "fth-edit-2", "secondary");
    private final Button deleteButton = UI.button("Delete", "fth-trash-2", "danger");

    public TripsView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        Button addButton = UI.button("Add trip", "fth-plus", "primary");
        addButton.setOnAction(e -> {
            if (TripFormDialog.open(owner(), ctx, null, null, null)) {
                nav.refreshUndo();
                refresh();
            }
        });
        editButton.setOnAction(e -> edit(table.getSelectionModel().getSelectedItem()));
        deleteButton.setOnAction(e -> delete());

        governorateFilter.setConverter(UI.converter(o -> o.toString()));
        typeFilter.setConverter(UI.converter(o -> o instanceof TripType ? ((TripType) o).label() : o.toString()));
        typeFilter.setItems(FXCollections.observableArrayList(ALL, TripType.DEPARTURE, TripType.RETURN));
        typeFilter.setValue(ALL);
        governorateFilter.setPrefWidth(170);
        typeFilter.setPrefWidth(150);

        governorateFilter.valueProperty().addListener((obs, o, n) -> reload());
        typeFilter.valueProperty().addListener((obs, o, n) -> reload());
        searchField.textProperty().addListener((obs, o, n) -> reload());
        HBox search = UI.searchBox(searchField, "Search by time, bus or governorate");
        search.setPrefWidth(300);

        HBox toolbar = UI.hbox(8, search, governorateFilter, typeFilter, count, UI.hgrow(), editButton, deleteButton);

        UI.addColumns(table,
                UI.textColumn("Time", Trip::timeText, 90),
                UI.nodeColumn("Direction", t -> UI.typeBadge(t.getType()), 110),
                UI.textColumn("Governorate", t -> t.getGovernorate().getName(), 120),
                UI.textColumn("Bus", t -> t.getBus().getBusNumber(), 100),
                UI.textColumn("Seats", t -> String.valueOf(t.getCapacity()), 70),
                UI.textColumn("Confirmed", t -> String.valueOf(t.confirmedCount()), 90),
                UI.textColumn("Available", t -> String.valueOf(t.availableSeats()), 90),
                UI.nodeColumn("Waiting", t -> t.waitingCount() == 0
                        ? UI.label("0", "muted") : UI.badge(String.valueOf(t.waitingCount()), "warning"), 90));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> updateButtons());
        table.setRowFactory(tv -> {
            TableRow<Trip> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    nav.openSeatMap(row.getItem());
                }
            });
            return row;
        });

        getChildren().addAll(header("Trip schedule", "Departures and returns, each with its own bus and seats", addButton),
                toolbar, table);
        updateButtons();
    }

    @Override
    public void refresh() {
        Object previous = governorateFilter.getValue();
        List<Object> options = new ArrayList<>();
        options.add(ALL);
        options.addAll(ctx.governorates.all());
        governorateFilter.setItems(FXCollections.observableArrayList(options));
        boolean stillThere = previous instanceof Governorate
                && ctx.store.getGovernorate(((Governorate) previous).getId()) != null;
        governorateFilter.setValue(stillThere ? ctx.store.getGovernorate(((Governorate) previous).getId()) : ALL);
        reload();
    }

    private void reload() {
        Object gov = governorateFilter.getValue();
        Object type = typeFilter.getValue();
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);

        List<Trip> shown = new ArrayList<>();
        for (Trip t : ctx.trips.all()) {
            boolean okGov = !(gov instanceof Governorate) || t.getGovernorate().getId() == ((Governorate) gov).getId();
            boolean okType = !(type instanceof TripType) || t.getType() == type;
            boolean okText = query.isEmpty()
                    || t.timeText().toLowerCase(Locale.ROOT).contains(query)
                    || t.getBus().getBusNumber().toLowerCase(Locale.ROOT).contains(query)
                    || t.getGovernorate().getName().toLowerCase(Locale.ROOT).contains(query);
            if (okGov && okType && okText) {
                shown.add(t);
            }
        }
        shown.sort((a, b) -> {
            int byGov = a.getGovernorate().getName().compareToIgnoreCase(b.getGovernorate().getName());
            if (byGov != 0) {
                return byGov;
            }
            int byType = a.getType().compareTo(b.getType());
            return byType != 0 ? byType : a.getTime().compareTo(b.getTime());
        });
        table.setItems(FXCollections.observableArrayList(shown));
        table.refresh();
        count.setText(shown.size() + " trip(s)");
        updateButtons();
    }

    private void updateButtons() {
        boolean selected = table.getSelectionModel().getSelectedItem() != null;
        editButton.setDisable(!selected);
        deleteButton.setDisable(!selected);
    }

    private void edit(Trip trip) {
        if (trip != null && TripFormDialog.open(owner(), ctx, trip, null, null)) {
            nav.refreshUndo();
            refresh();
        }
    }

    private void delete() {
        Trip trip = table.getSelectionModel().getSelectedItem();
        if (trip == null) {
            return;
        }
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
}
