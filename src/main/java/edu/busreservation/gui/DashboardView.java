package edu.busreservation.gui;

import edu.busreservation.gui.components.Icons;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Trip;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.StatsService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The home screen. One large number (seat occupancy) leads, four supporting
 * numbers sit beside it, then demand per governorate, the next departures and the
 * trips that are closest to being full.
 */
public class DashboardView extends BaseView {

    public DashboardView(AppContext ctx, Navigator nav) {
        super(ctx, nav);
    }

    @Override
    public void refresh() {
        StatsService stats = ctx.stats;
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH));

        // ---- row 1: hero + four supporting numbers
        int percent = (int) Math.round(stats.occupancy() * 100);
        VBox hero = UI.card(
                UI.label("SEAT OCCUPANCY", "eyebrow"),
                UI.label(percent + "%", "kpi-hero"),
                UI.meter(stats.occupancy(), stats.occupancy() > 0.9 ? "danger" : stats.occupancy() > 0.75 ? "warning" : ""),
                UI.label(stats.confirmedSeats() + " of " + stats.totalSeats() + " seats confirmed · "
                        + stats.availableSeats() + " still available", "caption"));
        hero.setSpacing(12);
        hero.setMinHeight(200);

        GridPane kpis = new GridPane();
        kpis.setHgap(16);
        kpis.setVgap(16);
        kpis.add(kpi("fth-users", "Registered students", stats.totalStudents(), "in " + ctx.store.governorateIndex().size() + " governorates"), 0, 0);
        kpis.add(kpi("fth-truck", "Buses", stats.totalBuses(), "in the fleet"), 1, 0);
        kpis.add(kpi("fth-clock", "Scheduled trips", stats.totalTrips(), "departures and returns"), 0, 1);
        kpis.add(kpi("fth-list", "Waiting students", stats.waitingStudents(), "queued for a seat"), 1, 1);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(50);
            cc.setHgrow(Priority.ALWAYS);
            kpis.getColumnConstraints().add(cc);
        }

        HBox row1 = new HBox(16, hero, kpis);
        HBox.setHgrow(hero, Priority.ALWAYS);
        HBox.setHgrow(kpis, Priority.ALWAYS);
        hero.setPrefWidth(340);
        hero.setMaxWidth(420);
        kpis.setPrefWidth(560);

        // ---- row 2: chart + next departures
        VBox chartCard = UI.card(UI.label("Demand by governorate", "h2"), buildChart());
        chartCard.setSpacing(8);
        VBox board = buildBoard();
        HBox row2 = new HBox(16, chartCard, board);
        HBox.setHgrow(chartCard, Priority.ALWAYS);
        chartCard.setPrefWidth(520);
        board.setPrefWidth(400);
        board.setMinWidth(340);

        // ---- row 3: fullest trips
        VBox fullest = buildFullestTrips();

        getChildren().setAll(header("Dashboard", today), row1, row2, fullest);
    }

    private VBox kpi(String icon, String title, int value, String note) {
        HBox top = UI.hbox(8, UI.label(title, "caption"), UI.hgrow(), Icons.of(icon, 16));
        VBox card = UI.card(top, UI.label(String.valueOf(value), "kpi-value"), UI.label(note, "caption"));
        card.setSpacing(4);
        card.setPadding(new Insets(16, 20, 16, 20));
        return card;
    }

    private BarChart<String, Number> buildChart() {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setMinorTickVisible(false);
        y.setForceZeroInRange(true);
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setAnimated(false);
        chart.setCategoryGap(28);
        chart.setBarGap(4);
        chart.setMinHeight(250);
        chart.setPrefHeight(260);

        XYChart.Series<String, Number> confirmed = new XYChart.Series<>();
        confirmed.setName("Confirmed seats");
        XYChart.Series<String, Number> waiting = new XYChart.Series<>();
        waiting.setName("Waiting students");
        for (StatsService.GovernorateLoad load : ctx.stats.loadByGovernorate()) {
            confirmed.getData().add(new XYChart.Data<String, Number>(load.name(), load.confirmed()));
            waiting.getData().add(new XYChart.Data<String, Number>(load.name(), load.waiting()));
        }
        chart.getData().add(confirmed);
        chart.getData().add(waiting);
        return chart;
    }

    /** Departure-board style list: the time is the biggest thing on every row. */
    private VBox buildBoard() {
        LocalTime now = LocalTime.now();
        boolean tomorrow = ctx.stats.noMoreDeparturesToday(now);
        VBox card = UI.card(
                UI.label("Next departures", "h2"),
                UI.label(tomorrow ? "No more departures today. Tomorrow's first buses:" : "Leaving after " + edu.busreservation.utils.TimeUtils.display(now), "caption"));
        card.setSpacing(8);

        List<Trip> upcoming = ctx.stats.upcomingDepartures(now, 5);
        if (upcoming.isEmpty()) {
            card.getChildren().add(UI.label("No departures are scheduled yet.", "muted"));
            return card;
        }
        VBox rows = new VBox();
        for (int i = 0; i < upcoming.size(); i++) {
            Trip trip = upcoming.get(i);
            Label time = UI.label(trip.timeText(), "board-time");
            VBox where = new VBox(2, UI.label(trip.getGovernorate().getName(), "strong"),
                    UI.label("Bus " + trip.getBus().getBusNumber(), "caption"));
            Label seats = trip.isFull()
                    ? UI.badge(trip.waitingCount() + " waiting", "warning")
                    : UI.badge(trip.availableSeats() + " seats left", "success");
            HBox row = new HBox(12, time, where, UI.hgrow(), seats);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("board-row");
            if (i == upcoming.size() - 1) {
                row.getStyleClass().remove("board-row");
                row.getStyleClass().add("board-row-last");
            }
            row.setCursor(Cursor.HAND);
            row.setOnMouseClicked(e -> nav.openSeatMap(trip));
            rows.getChildren().add(row);
        }
        card.getChildren().add(rows);
        return card;
    }

    private VBox buildFullestTrips() {
        List<Trip> trips = new ArrayList<>(ctx.trips.all());
        Comparator<Trip> byLoad = Comparator.comparingDouble(t -> (double) t.confirmedCount() / t.getCapacity());
        trips.sort(byLoad.reversed());

        VBox card = UI.card(UI.label("Fullest trips", "h2"), UI.label("Trips closest to capacity. Click one to see its seats.", "caption"));
        card.setSpacing(8);
        VBox rows = new VBox();
        int shown = Math.min(5, trips.size());
        for (int i = 0; i < shown; i++) {
            Trip trip = trips.get(i);
            double load = (double) trip.confirmedCount() / trip.getCapacity();
            Label name = UI.label(trip.fullLabel(), "strong");
            name.setMinWidth(260);
            VBox meter = new VBox(UI.meter(load, trip.isFull() ? "warning" : ""));
            meter.setAlignment(Pos.CENTER);
            HBox.setHgrow(meter, Priority.ALWAYS);
            Label count = UI.label(trip.confirmedCount() + " / " + trip.getCapacity(), "caption");
            count.setMinWidth(60);
            HBox row = new HBox(16, name, meter, count);
            if (trip.waitingCount() > 0) {
                row.getChildren().add(UI.badge(trip.waitingCount() + " waiting", "warning"));
            }
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add(i == shown - 1 ? "board-row-last" : "board-row");
            row.setCursor(Cursor.HAND);
            row.setOnMouseClicked(e -> nav.openSeatMap(trip));
            rows.getChildren().add(row);
        }
        if (shown == 0) {
            rows.getChildren().add(UI.label("No trips yet.", "muted"));
        }
        card.getChildren().add(rows);
        return card;
    }
}
