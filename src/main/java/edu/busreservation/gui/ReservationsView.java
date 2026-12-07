package edu.busreservation.gui;

import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Reservation;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.ReservationService;
import edu.busreservation.utils.AlertUtils;
import edu.busreservation.utils.TimeUtils;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;

/**
 * All reservations. One smart search box: a number is looked up as a Reservation ID
 * (BST), then as a Student ID (BST + the student's linked list of reservations);
 * other text matches student names.
 */
public class ReservationsView extends BaseView {

    private static final String ALL = "All statuses";

    private final TableView<Reservation> table = UI.table("No reservations match your search.");
    private final TextField searchField = new TextField();
    private final ComboBox<Object> statusFilter = new ComboBox<>();
    private final Label count = UI.label("", "caption");
    private final Button viewButton = UI.button("Details", "fth-eye", "secondary");
    private final Button editButton = UI.button("Edit", "fth-edit-2", "secondary");
    private final Button cancelButton = UI.button("Cancel reservation", "fth-x-circle", "danger");

    public ReservationsView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        Button addButton = UI.button("New reservation", "fth-plus", "primary");
        addButton.setOnAction(e -> nav.openReservationForm(null));
        viewButton.setOnAction(e -> open());
        editButton.setOnAction(e -> edit());
        cancelButton.setOnAction(e -> cancel());

        statusFilter.setConverter(UI.converter(o -> o instanceof BookingStatus ? ((BookingStatus) o).label() : o.toString()));
        statusFilter.setItems(FXCollections.observableArrayList(ALL, BookingStatus.CONFIRMED,
                BookingStatus.WAITING, BookingStatus.CANCELLED));
        statusFilter.setValue(ALL);
        statusFilter.setPrefWidth(160);
        statusFilter.valueProperty().addListener((obs, o, n) -> reload());
        searchField.textProperty().addListener((obs, o, n) -> reload());
        HBox search = UI.searchBox(searchField, "Reservation ID, Student ID or name");
        search.setPrefWidth(340);

        HBox toolbar = UI.hbox(8, search, statusFilter, count, UI.hgrow(), viewButton, editButton, cancelButton);

        UI.addColumns(table,
                UI.textColumn("ID", r -> "#" + r.getId(), 60),
                UI.textColumn("Student", r -> r.getStudent().getFullName(), 170),
                UI.textColumn("Student ID", r -> r.getStudent().getStudentId(), 100),
                UI.textColumn("Governorate", r -> r.getGovernorate().getName(), 100),
                UI.nodeColumn("Departure", r -> legCell(r.getDeparture()), 190),
                UI.nodeColumn("Return", r -> legCell(r.getReturnLeg()), 190),
                UI.nodeColumn("Status", r -> UI.statusBadge(r.overallStatus()), 110));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> updateButtons());
        table.setRowFactory(tv -> {
            TableRow<Reservation> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    nav.openReservation(row.getItem());
                }
            });
            return row;
        });

        getChildren().addAll(header("Reservations", "Each reservation has an independent departure and return leg", addButton),
                toolbar, table);
        updateButtons();
    }

    @Override
    public void refresh() {
        reload();
    }

    /** Time, status badge and the seat or queue position of one leg. */
    private Node legCell(Booking b) {
        if (b == null) {
            return UI.label("—", "muted");
        }
        String detail;
        if (b.getStatus() == BookingStatus.CONFIRMED) {
            detail = "seat " + b.getSeatNo();
        } else if (b.getStatus() == BookingStatus.WAITING) {
            detail = "#" + b.queuePosition() + " in line";
        } else {
            detail = "";
        }
        HBox box = new HBox(8, UI.label(TimeUtils.display(b.getTrip().getTime()), "strong"),
                UI.statusBadge(b.getStatus()));
        if (!detail.isEmpty()) {
            box.getChildren().add(UI.label(detail, "caption"));
        }
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void reload() {
        List<Reservation> found = new ArrayList<>(ctx.reservationDao.search(searchField.getText()));
        Object filter = statusFilter.getValue();
        if (filter instanceof BookingStatus) {
            List<Reservation> filtered = new ArrayList<>();
            for (Reservation r : found) {
                if (r.overallStatus() == filter) {
                    filtered.add(r);
                }
            }
            found = filtered;
        }
        found.sort((a, b) -> Integer.compare(b.getId(), a.getId())); // newest first
        table.setItems(FXCollections.observableArrayList(found));
        table.refresh();
        count.setText(found.size() + " reservation(s)");
        updateButtons();
    }

    private void updateButtons() {
        Reservation selected = table.getSelectionModel().getSelectedItem();
        viewButton.setDisable(selected == null);
        editButton.setDisable(selected == null || !selected.isActive());
        cancelButton.setDisable(selected == null || !selected.isActive());
    }

    private void open() {
        Reservation r = table.getSelectionModel().getSelectedItem();
        if (r != null) {
            nav.openReservation(r);
        }
    }

    private void edit() {
        Reservation r = table.getSelectionModel().getSelectedItem();
        if (r != null) {
            nav.openReservationForm(r);
        }
    }

    private void cancel() {
        Reservation r = table.getSelectionModel().getSelectedItem();
        if (r == null) {
            return;
        }
        boolean yes = AlertUtils.confirm(owner(), "Cancel reservation #" + r.getId(),
                "Cancel both legs of " + r.getStudent().getFullName() + "'s reservation? Freed seats go to the first student on each waiting list. You can still use Undo.",
                "Cancel reservation", true);
        if (!yes) {
            return;
        }
        try {
            ReservationService.OperationResult result = ctx.reservations.cancelReservation(r.getId());
            Messages.report("Reservation #" + r.getId() + " cancelled", result);
            nav.refreshUndo();
            reload();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
            reload();
        }
    }
}
