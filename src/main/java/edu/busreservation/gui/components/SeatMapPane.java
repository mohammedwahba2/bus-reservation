package edu.busreservation.gui.components;

import edu.busreservation.models.Booking;
import edu.busreservation.models.Trip;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.IntConsumer;

/**
 * A bus drawn as a grid: two seats, an aisle, two seats per row, driver at the front.
 * <p>
 * Every seat is a button in one of four exclusive states:
 * free (outlined), taken (grey, not selectable in pick mode), chosen (filled blue)
 * and inspected (a taken seat that is being looked at). The seat buttons are kept in
 * an array indexed by seat number, mirroring the SeatArray of the trip.
 */
public class SeatMapPane extends VBox {

    private static final int SEAT_SIZE = 44;

    private final Trip trip;
    private final boolean inspect;
    private final IntConsumer onSeatClicked;
    private final Button[] seatButtons;
    private int selected;

    /**
     * @param inspect when true, taken seats can be clicked too (admin seat map); when false only
     *                free seats can be chosen (seat picker while booking)
     */
    public SeatMapPane(Trip trip, boolean inspect, int initiallySelected, IntConsumer onSeatClicked) {
        this.trip = trip;
        this.inspect = inspect;
        this.onSeatClicked = onSeatClicked;
        this.selected = initiallySelected;
        this.seatButtons = new Button[trip.getCapacity() + 1];
        build();
    }

    private void build() {
        getStyleClass().add("bus-shell");
        setSpacing(16);
        setAlignment(Pos.TOP_CENTER);
        setMaxWidth(Region.USE_PREF_SIZE);

        Label driver = UI.label("Driver", "caption");
        driver.setGraphic(Icons.of("fth-navigation", 15));
        driver.setGraphicTextGap(8);
        Label door = UI.label("Door", "caption");
        HBox front = new HBox(UI.hgrow());
        front.getChildren().add(0, driver);
        front.getChildren().add(door);
        front.getStyleClass().add("bus-front");
        front.setAlignment(Pos.CENTER_LEFT);

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 5; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setMinWidth(i == 2 ? 28 : SEAT_SIZE);
            cc.setPrefWidth(i == 2 ? 28 : SEAT_SIZE);
            cc.setHgrow(Priority.NEVER);
            grid.getColumnConstraints().add(cc);
        }

        int capacity = trip.getCapacity();
        for (int seat = 1; seat <= capacity; seat++) {
            int rowIndex = (seat - 1) / 4;
            int slot = (seat - 1) % 4;
            int columnIndex = slot < 2 ? slot : slot + 1; // column 2 is the aisle
            Button button = createSeat(seat);
            seatButtons[seat] = button;
            grid.add(button, columnIndex, rowIndex);
        }

        Region rear = new Region();
        rear.getStyleClass().add("bus-rear");

        getChildren().addAll(front, grid, rear);
        refresh();
    }

    private Button createSeat(int seat) {
        Button button = new Button(String.valueOf(seat));
        button.getStyleClass().add("seat");
        button.setMinSize(SEAT_SIZE, SEAT_SIZE);
        button.setPrefSize(SEAT_SIZE, SEAT_SIZE);
        button.setMaxSize(SEAT_SIZE, SEAT_SIZE);
        button.setFocusTraversable(false);
        button.setOnAction(e -> {
            boolean taken = trip.getSeats().get(seat) != null;
            if (taken && !inspect) {
                return;
            }
            selected = seat;
            refresh();
            if (onSeatClicked != null) {
                onSeatClicked.accept(seat);
            }
        });
        return button;
    }

    /** Re-reads the trip's seats and restyles every button. */
    public final void refresh() {
        for (int seat = 1; seat < seatButtons.length; seat++) {
            Button button = seatButtons[seat];
            Booking occupant = trip.getSeats().get(seat);
            button.getStyleClass().removeAll("seat-free", "seat-taken", "seat-chosen", "seat-inspected");
            if (occupant != null) {
                button.getStyleClass().add(seat == selected ? "seat-inspected" : "seat-taken");
                button.setTooltip(new Tooltip("Seat " + seat + " · " + occupant.getStudent().getFullName()));
            } else {
                button.getStyleClass().add(seat == selected ? "seat-chosen" : "seat-free");
                button.setTooltip(new Tooltip("Seat " + seat + " · available"));
            }
        }
    }

    public void setSelected(int seatNo) {
        this.selected = seatNo;
        refresh();
    }

    public int getSelected() {
        return selected;
    }

    /** The colour key shown under a seat map. */
    public static HBox legend(boolean showChosen) {
        HBox legend = new HBox(16);
        legend.setAlignment(Pos.CENTER_LEFT);
        legend.getChildren().add(legendItem("Available", "legend-free"));
        legend.getChildren().add(legendItem("Reserved", "legend-taken"));
        if (showChosen) {
            legend.getChildren().add(legendItem("Selected", "legend-chosen"));
        }
        return legend;
    }

    private static HBox legendItem(String text, String swatchClass) {
        Region swatch = new Region();
        swatch.getStyleClass().addAll("legend-swatch", swatchClass);
        HBox item = new HBox(8, swatch, UI.label(text, "caption"));
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }
}
