package edu.busreservation.gui;

import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Trip;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.ReservationService;
import edu.busreservation.services.WaitingListService;
import edu.busreservation.utils.AlertUtils;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Waiting list of every trip, or of one trip. The position is the place in that
 * trip's FIFO queue: #1 gets the next seat that is released.
 */
public class WaitingListView extends BaseView {

    private static final String ALL = "All trips";

    private final TableView<WaitingListService.WaitingEntry> table = UI.table("Nobody is waiting. Every student has a seat.");
    private final ComboBox<Object> tripFilter = new ComboBox<>();
    private final HBox summary = new HBox(16);
    private final Button openButton = UI.button("Open reservation", "fth-eye", "secondary");
    private final Button removeButton = UI.button("Remove from list", "fth-x-circle", "danger");

    public WaitingListView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        tripFilter.setConverter(UI.converter(o -> o instanceof Trip ? ((Trip) o).fullLabel() : o.toString()));
        tripFilter.setPrefWidth(320);
        tripFilter.valueProperty().addListener((obs, o, n) -> reload());
        openButton.setOnAction(e -> open());
        removeButton.setOnAction(e -> remove());

        HBox toolbar = UI.hbox(8, UI.label("Show", "field-label"), tripFilter, UI.hgrow(), openButton, removeButton);

        UI.addColumns(table,
                UI.nodeColumn("Position", e -> UI.badge("#" + e.position(), e.position() == 1 ? "warning" : "neutral"), 90),
                UI.textColumn("Student", e -> e.booking().getStudent().getFullName(), 170),
                UI.textColumn("Student ID", e -> e.booking().getStudent().getStudentId(), 100),
                UI.textColumn("Governorate", e -> e.booking().getTrip().getGovernorate().getName(), 100),
                UI.textColumn("Trip", e -> e.booking().getTrip().getType().label() + " · " + e.booking().getTrip().timeText(), 150),
                UI.nodeColumn("Status", e -> UI.statusBadge(e.booking().getStatus()), 100),
                UI.textColumn("Reservation", e -> "#" + e.booking().getReservation().getId(), 90));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> updateButtons());
        table.setRowFactory(tv -> {
            TableRow<WaitingListService.WaitingEntry> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    nav.openReservation(row.getItem().booking().getReservation());
                }
            });
            return row;
        });

        getChildren().addAll(header("Waiting list", "First in, first out. A cancelled seat goes to the student at position #1."),
                summary, toolbar, table);
        updateButtons();
    }

    @Override
    public void refresh() {
        Object previous = tripFilter.getValue();
        List<Object> options = new ArrayList<>();
        options.add(ALL);
        options.addAll(ctx.trips.all());
        tripFilter.setItems(FXCollections.observableArrayList(options));
        Object keep = ALL;
        if (previous instanceof Trip) {
            Trip again = ctx.store.getTrip(((Trip) previous).getId());
            if (again != null) {
                keep = again;
            }
        }
        tripFilter.setValue(keep);
        reload();
    }

    private void reload() {
        Object filter = tripFilter.getValue();
        List<WaitingListService.WaitingEntry> entries = filter instanceof Trip
                ? ctx.waitingList.entriesFor((Trip) filter)
                : ctx.waitingList.allEntries();
        table.setItems(FXCollections.observableArrayList(entries));
        table.refresh();

        summary.getChildren().clear();
        if (filter instanceof Trip) {
            Trip t = (Trip) filter;
            summary.getChildren().addAll(
                    stat("Trip", t.timeText() + " · " + t.getType().label()),
                    stat("Seats", String.valueOf(t.getCapacity())),
                    stat("Confirmed", String.valueOf(t.confirmedCount())),
                    stat("Waiting", String.valueOf(t.waitingCount())));
        } else {
            int tripsWithQueue = 0;
            for (Trip t : ctx.trips.all()) {
                if (t.waitingCount() > 0) {
                    tripsWithQueue++;
                }
            }
            summary.getChildren().addAll(
                    stat("Waiting students", String.valueOf(ctx.waitingList.totalWaiting())),
                    stat("Trips with a queue", String.valueOf(tripsWithQueue)),
                    stat("Trips in total", String.valueOf(ctx.stats.totalTrips())));
        }
        updateButtons();
    }

    private VBox stat(String label, String value) {
        VBox card = UI.card(UI.label(label, "caption"), UI.label(value, "kpi-value"));
        card.setSpacing(4);
        card.setPrefWidth(200);
        return card;
    }

    private void updateButtons() {
        boolean selected = table.getSelectionModel().getSelectedItem() != null;
        openButton.setDisable(!selected);
        removeButton.setDisable(!selected);
    }

    private void open() {
        WaitingListService.WaitingEntry entry = table.getSelectionModel().getSelectedItem();
        if (entry != null) {
            nav.openReservation(entry.booking().getReservation());
        }
    }

    private void remove() {
        WaitingListService.WaitingEntry entry = table.getSelectionModel().getSelectedItem();
        if (entry == null) {
            return;
        }
        boolean yes = AlertUtils.confirm(owner(), "Remove from waiting list",
                "Remove " + entry.booking().getStudent().getFullName() + " from the " + entry.booking().getTrip().fullLabel()
                        + " waiting list? Everyone behind moves up one place.",
                "Remove", true);
        if (!yes) {
            return;
        }
        try {
            ReservationService.OperationResult result = ctx.reservations.cancelLeg(
                    entry.booking().getReservation().getId(), entry.booking().getLeg());
            Messages.report("Removed from the waiting list", result);
            nav.refreshUndo();
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
            refresh();
        }
    }
}
