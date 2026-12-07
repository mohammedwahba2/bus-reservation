package edu.busreservation.gui;

import edu.busreservation.gui.components.Icons;
import edu.busreservation.gui.components.Toast;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Trip;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;

/**
 * The main window: a fixed sidebar and one content area that swaps screens in
 * place (no extra windows). It also owns the global Undo button, which pops the
 * Undo stack through ReservationService.
 */
public class AppShell extends StackPane implements Navigator {

    private final AppContext ctx;
    private final Runnable onSignOut;

    private final Map<Route, ToggleButton> navButtons = new EnumMap<>(Route.class);
    private final Map<Route, BaseView> views = new EnumMap<>(Route.class);
    private final ToggleGroup navGroup = new ToggleGroup();
    private final StackPane contentHolder = new StackPane();
    private final ScrollPane scroll = new ScrollPane(contentHolder);
    private final Button undoButton = UI.button("Undo last action", "fth-rotate-ccw", "secondary");
    private final Label undoNote = UI.label("", "caption");

    private final ReservationFormView formView;
    private final ReservationDetailsView detailsView;
    private final SeatSelectionView seatView;
    private BaseView current;

    public AppShell(AppContext ctx, String adminName, Runnable onSignOut) {
        this.ctx = ctx;
        this.onSignOut = onSignOut;

        views.put(Route.DASHBOARD, new DashboardView(ctx, this));
        views.put(Route.STUDENTS, new StudentsView(ctx, this));
        views.put(Route.GOVERNORATES, new GovernoratesView(ctx, this));
        views.put(Route.BUSES, new BusesView(ctx, this));
        views.put(Route.TRIPS, new TripsView(ctx, this));
        views.put(Route.RESERVATIONS, new ReservationsView(ctx, this));
        views.put(Route.WAITING, new WaitingListView(ctx, this));
        seatView = new SeatSelectionView(ctx, this);
        views.put(Route.SEATS, seatView);
        formView = new ReservationFormView(ctx, this);
        detailsView = new ReservationDetailsView(ctx, this);

        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        contentHolder.setAlignment(Pos.TOP_CENTER);

        BorderPane layout = new BorderPane();
        layout.setLeft(buildSidebar(adminName));
        layout.setCenter(scroll);
        getChildren().add(layout);
        Toast.install(this);

        undoButton.setOnAction(e -> undo());
        undoButton.setMaxWidth(Double.MAX_VALUE);

        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN), this::undo);
            }
        });
    }

    /** Shows the first screen. Called once after the shell is attached to the window. */
    public void start() {
        show(Route.DASHBOARD);
    }

    // ================================================================ sidebar

    private VBox buildSidebar(String adminName) {
        StackPane mark = new StackPane(Icons.of("fth-truck", 18));
        mark.getStyleClass().add("brand-mark");
        HBox brand = UI.hbox(12, mark, new VBox(1, UI.label("Bus Reservation", "h2"), UI.label("University transport", "caption")));
        brand.setPadding(new Insets(24, 16, 16, 16));

        VBox nav = new VBox(2);
        nav.setPadding(new Insets(0, 12, 0, 12));
        nav.getChildren().add(navItem(Route.DASHBOARD));
        nav.getChildren().add(UI.label("OPERATIONS", "nav-section"));
        nav.getChildren().addAll(navItem(Route.RESERVATIONS), navItem(Route.WAITING), navItem(Route.SEATS));
        nav.getChildren().add(UI.label("SETUP", "nav-section"));
        nav.getChildren().addAll(navItem(Route.STUDENTS), navItem(Route.GOVERNORATES), navItem(Route.BUSES), navItem(Route.TRIPS));

        Label initials = UI.label(adminName.isEmpty() ? "A" : adminName.substring(0, 1).toUpperCase(), "strong");
        StackPane avatar = new StackPane(initials);
        avatar.getStyleClass().add("avatar");
        Button signOut = UI.iconButton("fth-log-out", "Sign out");
        signOut.setOnAction(e -> onSignOut.run());
        HBox user = UI.hbox(12, avatar, new VBox(1, UI.label(adminName, "strong"), UI.label("Administrator", "caption")),
                UI.hgrow(), signOut);

        VBox footer = new VBox(12, undoButton, undoNote, user);
        footer.getStyleClass().add("nav-footer");
        footer.setPadding(new Insets(16));
        refreshUndo();

        VBox sidebar = new VBox(brand, nav, UI.vgrow(), footer);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(264);
        sidebar.setMinWidth(264);
        sidebar.setMaxWidth(264);
        return sidebar;
    }

    private ToggleButton navItem(Route route) {
        ToggleButton button = new ToggleButton(route.title(), Icons.of(route.icon(), 16));
        button.getStyleClass().add("nav-item");
        button.setToggleGroup(navGroup);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setFocusTraversable(false);
        button.setOnAction(e -> show(route));
        navButtons.put(route, button);
        return button;
    }

    // ================================================================ Navigator

    @Override
    public void show(Route route) {
        display(views.get(route), route, true);
    }

    @Override
    public void openReservation(Reservation reservation) {
        detailsView.show(reservation);
        display(detailsView, Route.RESERVATIONS, false);
    }

    @Override
    public void openReservationForm(Reservation editing) {
        formView.start(editing);
        display(formView, Route.RESERVATIONS, false);
    }

    @Override
    public void openSeatMap(Trip trip) {
        seatView.select(trip);
        display(seatView, Route.SEATS, false);
    }

    @Override
    public void refreshUndo() {
        boolean can = ctx.reservations.canUndo();
        undoButton.setDisable(!can);
        undoNote.setText(can ? "Next: " + ctx.reservations.nextUndoDescription() : "Nothing to undo yet");
        undoNote.setWrapText(true);
        undoButton.setTooltip(new Tooltip(can ? "Undo: " + ctx.reservations.nextUndoDescription() + "  (Ctrl/Cmd+Z)"
                : "Reservation changes you make can be undone here"));
    }

    private void display(BaseView view, Route highlight, boolean refresh) {
        navButtons.get(highlight).setSelected(true);
        current = view;
        view.setMaxWidth(1440);
        contentHolder.getChildren().setAll(view);
        scroll.setVvalue(0);
        if (refresh) {
            view.refresh();
        }
        refreshUndo();
    }

    // ================================================================ undo

    private void undo() {
        try {
            String what = ctx.reservations.undoLast();
            AlertUtils.success("Undone: " + what);
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
        refreshUndo();
        if (current != null) {
            current.refresh();
        }
    }
}
