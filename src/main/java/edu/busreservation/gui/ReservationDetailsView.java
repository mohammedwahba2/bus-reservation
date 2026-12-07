package edu.busreservation.gui;

import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.ReservationService;
import edu.busreservation.utils.AlertUtils;
import edu.busreservation.utils.TimeUtils;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * One reservation in full: the departure leg and the return leg side by side, each
 * with its own status and seat, and the student on the right.
 */
public class ReservationDetailsView extends BaseView {

    private int reservationId = -1;

    public ReservationDetailsView(AppContext ctx, Navigator nav) {
        super(ctx, nav);
    }

    public void show(Reservation reservation) {
        this.reservationId = reservation.getId();
        refresh();
    }

    @Override
    public void refresh() {
        Reservation r = ctx.store.getReservation(reservationId);
        if (r == null) {
            nav.show(Route.RESERVATIONS);
            return;
        }

        Button back = UI.button("Reservations", "fth-arrow-left", "ghost");
        back.setOnAction(e -> nav.show(Route.RESERVATIONS));

        Button edit = UI.button("Edit", "fth-edit-2", "secondary");
        edit.setDisable(!r.isActive());
        edit.setOnAction(e -> nav.openReservationForm(r));
        Button cancelAll = UI.button("Cancel reservation", "fth-x-circle", "danger");
        cancelAll.setDisable(!r.isActive());
        cancelAll.setOnAction(e -> cancelAll(r));

        HBox top = new HBox(8, back, UI.hgrow(), edit, cancelAll);
        top.setAlignment(Pos.CENTER_LEFT);

        HBox titleRow = UI.hbox(12,
                new VBox(4, UI.label("Reservation #" + r.getId(), "h1"),
                        UI.label("Created " + TimeUtils.stamp(r.getCreatedAt()) + " · " + r.getGovernorate().getName(), "caption")),
                UI.statusBadge(r.overallStatus()));

        VBox departure = legCard(r, TripType.DEPARTURE);
        VBox returnCard = legCard(r, TripType.RETURN);
        HBox.setHgrow(departure, Priority.ALWAYS);
        HBox.setHgrow(returnCard, Priority.ALWAYS);
        HBox legs = new HBox(16, departure, returnCard);
        VBox left = new VBox(16, legs,
                UI.wrapped("The two legs are independent: a student can be confirmed on the way out and waiting on the way back. "
                        + "Cancelling one leg never changes the other.", "caption"));
        HBox.setHgrow(left, Priority.ALWAYS);

        VBox student = studentCard(r.getStudent());
        student.setPrefWidth(320);
        student.setMinWidth(300);
        student.setMaxWidth(340);

        HBox body = new HBox(24, left, student);
        getChildren().setAll(top, titleRow, body);
    }

    private VBox legCard(Reservation r, TripType type) {
        Booking b = r.getBooking(type);
        VBox card = UI.card();
        card.setSpacing(12);
        card.getChildren().add(UI.hbox(8, UI.label(type.label().toUpperCase(), "eyebrow"), UI.hgrow(),
                b == null ? UI.badge("Not booked", "neutral") : UI.statusBadge(b.getStatus())));

        if (b == null) {
            card.getChildren().add(UI.label("No " + type.label().toLowerCase() + " trip on this reservation.", "muted"));
            return card;
        }

        card.getChildren().add(UI.label(b.getTrip().timeText(), "kpi-value"));
        card.getChildren().add(UI.label(b.getTrip().getGovernorate().getName() + " · Bus " + b.getTrip().getBus().getBusNumber(), "caption"));
        card.getChildren().add(UI.divider());

        switch (b.getStatus()) {
            case CONFIRMED:
                card.getChildren().add(UI.label("Seat", "caption"));
                card.getChildren().add(UI.label(String.valueOf(b.getSeatNo()), "kpi-value"));
                break;
            case WAITING:
                int position = b.queuePosition();
                card.getChildren().add(UI.label("Waiting list position", "caption"));
                card.getChildren().add(UI.label("#" + position, "kpi-value"));
                card.getChildren().add(UI.wrapped(position == 1
                        ? "Next in line: this student gets the first seat that is released."
                        : (position - 1) + " student(s) are ahead in the queue.", "caption"));
                break;
            default:
                card.getChildren().add(UI.label("This leg was cancelled. Its seat was released.", "muted"));
                break;
        }

        HBox actions = new HBox(8);
        Button seats = UI.button("View seats", "fth-grid", "secondary");
        seats.setOnAction(e -> nav.openSeatMap(b.getTrip()));
        actions.getChildren().add(seats);
        if (b.isActive()) {
            Button cancel = UI.button("Cancel " + type.label().toLowerCase(), "fth-x", "danger");
            cancel.setOnAction(e -> cancelLeg(r, type));
            actions.getChildren().add(cancel);
        }
        card.getChildren().add(actions);
        return card;
    }

    private VBox studentCard(Student s) {
        Label initials = UI.label(s.initials(), "strong");
        StackPane avatar = new StackPane(initials);
        avatar.getStyleClass().add("avatar");
        VBox card = UI.card(
                UI.hbox(12, avatar, new VBox(2, UI.label(s.getFullName(), "h2"), UI.label(s.getStudentId(), "caption"))),
                UI.divider(),
                info("Phone", s.getPhone()),
                info("Home governorate", s.getGovernorate().getName()),
                info("Faculty", s.getFaculty()),
                info("Department", s.getDepartment()),
                info("Reservations", String.valueOf(s.getHistory().size())));
        card.setSpacing(12);
        return card;
    }

    private VBox info(String label, String value) {
        return new VBox(2, UI.label(label, "caption"), UI.label(value, "strong"));
    }

    private void cancelLeg(Reservation r, TripType type) {
        boolean yes = AlertUtils.confirm(owner(), "Cancel " + type.label().toLowerCase() + " trip",
                "Cancel only the " + type.label().toLowerCase() + " leg of reservation #" + r.getId()
                        + "? The other leg stays as it is. The freed seat goes to the first student waiting.",
                "Cancel " + type.label().toLowerCase(), true);
        if (!yes) {
            return;
        }
        try {
            ReservationService.OperationResult result = ctx.reservations.cancelLeg(r.getId(), type);
            Messages.report(type.label() + " leg cancelled", result);
            nav.refreshUndo();
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
            refresh();
        }
    }

    private void cancelAll(Reservation r) {
        boolean yes = AlertUtils.confirm(owner(), "Cancel reservation #" + r.getId(),
                "Cancel every active leg of this reservation? You can still use Undo afterwards.",
                "Cancel reservation", true);
        if (!yes) {
            return;
        }
        try {
            ReservationService.OperationResult result = ctx.reservations.cancelReservation(r.getId());
            Messages.report("Reservation #" + r.getId() + " cancelled", result);
            nav.refreshUndo();
            refresh();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
            refresh();
        }
    }
}
