package edu.busreservation.gui;

import edu.busreservation.gui.components.SeatMapPane;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Booking;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.WaitingListService;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Visual seat map of any trip: the bus drawn as a grid, with a side panel that
 * explains the selected seat and shows the trip's waiting queue.
 */
public class SeatSelectionView extends BaseView {

    private final ComboBox<Governorate> governorateBox = new ComboBox<>();
    private final ComboBox<Trip> tripBox = new ComboBox<>();
    private final StackPane mapHolder = new StackPane();
    private final VBox sidePanel = new VBox(16);
    private boolean updating;

    public SeatSelectionView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        governorateBox.setPromptText("Governorate");
        governorateBox.setPrefWidth(200);
        tripBox.setPromptText("Trip");
        tripBox.setPrefWidth(280);
        tripBox.setConverter(UI.converter(Trip::shortLabel));

        governorateBox.valueProperty().addListener((obs, o, n) -> {
            if (!updating) {
                loadTrips(n, null);
            }
        });
        tripBox.valueProperty().addListener((obs, o, n) -> {
            if (!updating) {
                showTrip(n, 0);
            }
        });

        HBox pickers = UI.hbox(8, UI.label("Trip", "field-label"), governorateBox, tripBox);

        sidePanel.setPrefWidth(340);
        sidePanel.setMinWidth(320);
        sidePanel.setMaxWidth(360);
        HBox content = new HBox(24, mapHolder, sidePanel);
        content.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(mapHolder, Priority.ALWAYS);
        mapHolder.setAlignment(Pos.TOP_CENTER);

        getChildren().addAll(header("Seat map", "Every seat of a bus, live from the seat array", pickers), content);
    }

    /** Selects a trip from elsewhere in the app (dashboard, details...). */
    public void select(Trip trip) {
        updating = true;
        governorateBox.setItems(FXCollections.observableArrayList(ctx.governorates.all()));
        governorateBox.setValue(ctx.store.getGovernorate(trip.getGovernorate().getId()));
        updating = false;
        loadTrips(governorateBox.getValue(), trip);
    }

    @Override
    public void refresh() {
        Trip current = tripBox.getValue();
        updating = true;
        governorateBox.setItems(FXCollections.observableArrayList(ctx.governorates.all()));
        Governorate gov = current == null ? null : ctx.store.getGovernorate(current.getGovernorate().getId());
        if (gov == null && !governorateBox.getItems().isEmpty()) {
            gov = governorateBox.getItems().get(0);
        }
        governorateBox.setValue(gov);
        updating = false;
        loadTrips(gov, current == null ? null : ctx.store.getTrip(current.getId()));
    }

    private void loadTrips(Governorate gov, Trip preferred) {
        updating = true;
        List<Trip> trips = new java.util.ArrayList<>();
        if (gov != null) {
            trips.addAll(ctx.trips.find(gov, TripType.DEPARTURE));
            trips.addAll(ctx.trips.find(gov, TripType.RETURN));
        }
        tripBox.setItems(FXCollections.observableArrayList(trips));
        Trip chosen = preferred != null ? preferred : (trips.isEmpty() ? null : trips.get(0));
        tripBox.setValue(chosen);
        updating = false;
        showTrip(chosen, 0);
    }

    private void showTrip(Trip trip, int selectedSeat) {
        mapHolder.getChildren().clear();
        sidePanel.getChildren().clear();
        if (trip == null) {
            mapHolder.getChildren().add(UI.card(UI.label("No trips yet", "h2"),
                    UI.wrapped("Create a trip first, then its seats will appear here.", "muted")));
            return;
        }
        VBox seatInfo = new VBox(8);
        SeatMapPane map = new SeatMapPane(trip, true, selectedSeat, seat -> describeSeat(trip, seat, seatInfo));
        mapHolder.getChildren().add(map);

        // ---- summary
        int confirmed = trip.confirmedCount();
        VBox summary = UI.card(
                UI.hbox(8, UI.label(trip.timeText(), "kpi-value"), UI.hgrow(), UI.typeBadge(trip.getType())),
                UI.label(trip.getGovernorate().getName() + " · Bus " + trip.getBus().getBusNumber(), "caption"),
                UI.meter(trip.getCapacity() == 0 ? 0 : (double) confirmed / trip.getCapacity(), trip.isFull() ? "warning" : ""),
                statRow("Seats", String.valueOf(trip.getCapacity())),
                statRow("Reserved", String.valueOf(confirmed)),
                statRow("Available", String.valueOf(trip.availableSeats())),
                statRow("Waiting", String.valueOf(trip.waitingCount())),
                UI.divider(),
                SeatMapPane.legend(false));
        summary.setSpacing(12);

        // ---- seat inspector
        seatInfo.getChildren().add(UI.label("Click a seat to see who has it.", "muted"));
        VBox inspector = UI.card(UI.label("Seat details", "h2"), seatInfo);
        inspector.setSpacing(12);

        sidePanel.getChildren().addAll(summary, inspector, queueCard(trip));
    }

    private HBox statRow(String label, String value) {
        return UI.hbox(8, UI.label(label, "muted"), UI.hgrow(), UI.label(value, "strong"));
    }

    private void describeSeat(Trip trip, int seat, VBox target) {
        target.getChildren().clear();
        Booking b = trip.getSeats().get(seat);
        target.getChildren().add(UI.label("Seat " + seat, "kpi-value"));
        if (b == null) {
            target.getChildren().add(UI.badge("Available", "success"));
            target.getChildren().add(UI.wrapped("Nobody holds this seat. The next confirmed student, or the first one on the waiting list, can take it.", "caption"));
            return;
        }
        target.getChildren().add(UI.badge("Reserved", "neutral"));
        target.getChildren().add(UI.label(b.getStudent().getFullName(), "strong"));
        target.getChildren().add(UI.label("ID " + b.getStudent().getStudentId() + " · " + b.getStudent().getPhone(), "caption"));
        Button open = UI.button("Open reservation #" + b.getReservation().getId(), "fth-eye", "secondary");
        open.setOnAction(e -> nav.openReservation(b.getReservation()));
        target.getChildren().add(open);
    }

    private VBox queueCard(Trip trip) {
        VBox card = UI.card(UI.hbox(8, UI.label("Waiting queue", "h2"), UI.hgrow(),
                UI.label(trip.waitingCount() + " waiting", "caption")));
        card.setSpacing(8);
        List<WaitingListService.WaitingEntry> entries = ctx.waitingList.entriesFor(trip);
        if (entries.isEmpty()) {
            card.getChildren().add(UI.label("Nobody is waiting for this trip.", "muted"));
            return card;
        }
        VBox rows = new VBox();
        int shown = Math.min(5, entries.size());
        for (int i = 0; i < shown; i++) {
            WaitingListService.WaitingEntry entry = entries.get(i);
            Label position = UI.label("#" + entry.position(), "strong");
            position.setMinWidth(32);
            HBox row = new HBox(8, position, UI.label(entry.booking().getStudent().getFullName(), "strong"));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add(i == shown - 1 ? "board-row-last" : "board-row");
            rows.getChildren().add(row);
        }
        card.getChildren().add(rows);
        if (entries.size() > shown) {
            card.getChildren().add(UI.label("and " + (entries.size() - shown) + " more", "caption"));
        }
        return card;
    }
}
