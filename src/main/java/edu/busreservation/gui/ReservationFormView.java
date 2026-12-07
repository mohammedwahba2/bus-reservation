package edu.busreservation.gui;

import edu.busreservation.gui.components.SeatPickerDialog;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Booking;
import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.ReservationService;
import edu.busreservation.utils.AlertUtils;
import edu.busreservation.utils.AppException;
import edu.busreservation.utils.TimeUtils;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Create or edit a reservation on one page: student, governorate, a departure
 * trip, a return trip, optional seat choice and a live summary that says what
 * will happen to each leg (confirmed with a seat, or waiting list). The two legs
 * are chosen and handled independently.
 */
public class ReservationFormView extends BaseView {

    private Reservation editing;
    private boolean updating;

    private final TextField idField = new TextField();
    private final ComboBox<Student> studentBox = new ComboBox<>();
    private final Label studentNote = UI.label("", "caption");
    private final ComboBox<Governorate> governorateBox = new ComboBox<>();
    private final LegPicker departure = new LegPicker(TripType.DEPARTURE);
    private final LegPicker returnLeg = new LegPicker(TripType.RETURN);
    private final VBox summary = UI.card();
    private final VBox formColumn = new VBox(16);
    private final Label title = UI.label("New reservation", "h1");
    private final Label subtitle = UI.label("", "caption");

    public ReservationFormView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        studentBox.setConverter(UI.converter(Student::toString));
        studentBox.setPromptText("Browse students");
        studentBox.setPrefWidth(320);
        governorateBox.setPromptText("Select governorate");
        governorateBox.setPrefWidth(320);
        idField.setPromptText("Type a Student ID");
        idField.setPrefWidth(200);

        idField.textProperty().addListener((obs, oldText, newText) -> {
            if (updating) {
                return;
            }
            Student found = ctx.store.getStudent(newText);
            if (found != null) {
                updating = true;
                studentBox.setValue(found);
                updating = false;
                studentNote.setText(found.getFullName() + " · found by ID with the BST in "
                        + ctx.store.studentIndex().getLastComparisons() + " comparison(s)");
                setStudent(found);
            } else {
                updating = true;
                studentBox.setValue(null);
                updating = false;
                studentNote.setText(newText == null || newText.isBlank() ? "" : "No student has this ID");
                updateSummary();
            }
        });
        studentBox.valueProperty().addListener((obs, o, n) -> {
            if (!updating && n != null) {
                updating = true;
                idField.setText(n.getStudentId());
                updating = false;
                studentNote.setText(n.getFaculty() + " · " + n.getDepartment());
                setStudent(n);
            }
        });
        governorateBox.valueProperty().addListener((obs, o, n) -> {
            if (!updating) {
                reloadTrips(n);
            }
        });

        VBox studentCard = UI.card(stepTitle("1", "Student and governorate"),
                UI.hbox(12, field("Student ID", idField), field("Or pick from the list", studentBox)),
                studentNote,
                field("Governorate", governorateBox));
        studentCard.setSpacing(12);

        formColumn.getChildren().addAll(studentCard, departure.card(), returnLeg.card());
        HBox.setHgrow(formColumn, Priority.ALWAYS);
        summary.setPrefWidth(340);
        summary.setMinWidth(320);
        summary.setMaxWidth(360);

        HBox content = new HBox(24, formColumn, summary);
        content.setAlignment(Pos.TOP_LEFT);

        Button back = UI.button("Reservations", "fth-arrow-left", "ghost");
        back.setOnAction(e -> nav.show(Route.RESERVATIONS));
        VBox heading = new VBox(4, title, subtitle);
        HBox top = new HBox(12, back, heading);
        top.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(top, content);
    }

    // ================================================================ entry points

    /** Prepares the form: a blank one for a new reservation, or filled in for an edit. */
    public void start(Reservation toEdit) {
        this.editing = toEdit;
        updating = true;
        studentBox.setItems(FXCollections.observableArrayList(ctx.store.students().toList()));
        governorateBox.setItems(FXCollections.observableArrayList(ctx.governorates.all()));
        idField.clear();
        studentBox.setValue(null);
        governorateBox.setValue(null);
        studentNote.setText("");
        departure.reset();
        returnLeg.reset();

        boolean isEdit = toEdit != null;
        idField.setDisable(isEdit);
        studentBox.setDisable(isEdit);
        governorateBox.setDisable(isEdit);
        if (isEdit) {
            title.setText("Edit reservation #" + toEdit.getId());
            subtitle.setText("Change a trip or seat, or remove a leg. Legs you leave unchanged keep their seat.");
            idField.setText(toEdit.getStudent().getStudentId());
            studentBox.setValue(ctx.store.getStudent(toEdit.getStudent().getStudentId()));
            governorateBox.setValue(ctx.store.getGovernorate(toEdit.getGovernorate().getId()));
            studentNote.setText(toEdit.getStudent().getFullName());
        } else {
            title.setText("New reservation");
            subtitle.setText("Departure and return are booked independently: one can be confirmed while the other waits.");
        }
        updating = false;

        Governorate gov = governorateBox.getValue();
        reloadTrips(gov);
        if (isEdit) {
            Booking dep = toEdit.getDeparture();
            Booking ret = toEdit.getReturnLeg();
            if (dep != null && dep.isActive()) {
                departure.select(dep.getTrip(), dep.getStatus() == BookingStatus.CONFIRMED ? dep.getSeatNo() : 0);
            }
            if (ret != null && ret.isActive()) {
                returnLeg.select(ret.getTrip(), ret.getStatus() == BookingStatus.CONFIRMED ? ret.getSeatNo() : 0);
            }
            departure.hadActiveLeg = dep != null && dep.isActive();
            returnLeg.hadActiveLeg = ret != null && ret.isActive();
            returnLeg.setAfter(departure.selected == null ? null : departure.selected.getTime());
        }
        updateSummary();
    }

    @Override
    public void refresh() {
        // After an Undo the objects are rebuilt, so look the reservation up again.
        Reservation again = editing == null ? null : ctx.store.getReservation(editing.getId());
        if (editing != null && again == null) {
            nav.show(Route.RESERVATIONS);
            return;
        }
        start(again);
    }

    // ================================================================ behaviour

    private void setStudent(Student student) {
        updating = true;
        governorateBox.setValue(student.getGovernorate());
        updating = false;
        reloadTrips(student.getGovernorate());
    }

    private void reloadTrips(Governorate gov) {
        departure.reset();
        returnLeg.reset();
        departure.load(gov);
        returnLeg.load(gov);
        updateSummary();
    }

    /** Called when the departure choice changes: return trips that leave too early are greyed out. */
    private void departureChanged() {
        returnLeg.setAfter(departure.selected == null ? null : departure.selected.getTime());
        updateSummary();
    }

    private static VBox field(String label, javafx.scene.Node control) {
        VBox box = new VBox(6, UI.label(label, "field-label"), control);
        return box;
    }

    private static HBox stepTitle(String number, String text) {
        Label badge = UI.label(number, "strong");
        badge.setMinSize(24, 24);
        badge.setAlignment(Pos.CENTER);
        badge.getStyleClass().addAll("badge", "badge-primary");
        return UI.hbox(12, badge, UI.label(text, "h2"));
    }

    private void updateSummary() {
        summary.getChildren().clear();
        Student student = studentBox.getValue();
        Governorate gov = governorateBox.getValue();

        summary.getChildren().add(UI.label("Summary", "h2"));
        summary.getChildren().add(summaryLine("Student", student == null ? "Not selected" : student.getFullName()
                + " (" + student.getStudentId() + ")"));
        summary.getChildren().add(summaryLine("Governorate", gov == null ? "Not selected" : gov.getName()));
        summary.getChildren().add(UI.divider());
        summary.getChildren().add(legSummary("Departure", departure));
        summary.getChildren().add(legSummary("Return", returnLeg));
        summary.getChildren().add(UI.divider());

        Button confirm = UI.button(editing == null ? "Confirm reservation" : "Save changes", "fth-check", "primary");
        confirm.setMaxWidth(Double.MAX_VALUE);
        confirm.setOnAction(e -> submit());
        Button cancel = UI.button("Cancel", null, "secondary");
        cancel.setMaxWidth(Double.MAX_VALUE);
        cancel.setOnAction(e -> nav.show(Route.RESERVATIONS));
        summary.getChildren().addAll(confirm, cancel);
    }

    private VBox summaryLine(String label, String value) {
        Label v = UI.wrapped(value, "strong");
        return new VBox(2, UI.label(label, "caption"), v);
    }

    private VBox legSummary(String label, LegPicker leg) {
        VBox box = new VBox(4, UI.label(label, "caption"));
        if (leg.selected == null) {
            box.getChildren().add(UI.label(editing != null && leg.hadActiveLeg ? "Will be cancelled" : "No trip selected", "muted"));
            return box;
        }
        Trip trip = leg.selected;
        box.getChildren().add(UI.label(trip.timeText() + " · Bus " + trip.getBus().getBusNumber(), "strong"));
        box.getChildren().add(UI.wrapped(leg.outcomeText(), "caption"));
        return box;
    }

    private void submit() {
        try {
            Student student = studentBox.getValue();
            Governorate gov = governorateBox.getValue();
            if (editing == null) {
                if (student == null) {
                    throw new AppException("Select a student first");
                }
                if (gov == null) {
                    throw new AppException("Select a governorate");
                }
            }
            ReservationService.LegRequest dep = departure.request();
            ReservationService.LegRequest ret = returnLeg.request();
            ReservationService.OperationResult result;
            if (editing == null) {
                result = ctx.reservations.createReservation(student.getStudentId(), gov.getId(), dep, ret);
                Messages.report("Reservation #" + result.getReservation().getId() + " created: " + describe(result.getReservation()), result);
            } else {
                result = ctx.reservations.editReservation(editing.getId(), dep, ret);
                Messages.report("Reservation #" + editing.getId() + " updated", result);
            }
            nav.refreshUndo();
            nav.openReservation(result.getReservation());
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
    }

    /** "departure confirmed, return waiting" style summary for the success message. */
    private String describe(Reservation r) {
        List<String> parts = new ArrayList<>();
        if (r.getDeparture() != null) {
            parts.add("departure " + r.getDeparture().getStatus().label().toLowerCase());
        }
        if (r.getReturnLeg() != null) {
            parts.add("return " + r.getReturnLeg().getStatus().label().toLowerCase());
        }
        return String.join(", ", parts);
    }

    // ================================================================ one leg (departure or return)

    private class LegPicker {

        private final TripType type;
        private final VBox cardBox = new VBox(12);
        private final FlowPane options = new FlowPane(12, 12);
        private final HBox seatRow = new HBox(12);
        private final Label seatLabel = UI.label("", "caption");
        private final List<Trip> optionTrips = new ArrayList<>();
        private final List<VBox> optionCards = new ArrayList<>();
        private VBox noneCard;

        private Trip selected;
        private int seat;
        private boolean hadActiveLeg;
        private LocalTime after;

        LegPicker(TripType type) {
            this.type = type;
            String name = type == TripType.DEPARTURE ? "Departure trip" : "Return trip";
            String step = type == TripType.DEPARTURE ? "2" : "3";
            Button chooseSeat = UI.button("Choose seat", "fth-grid", "secondary");
            chooseSeat.setOnAction(e -> chooseSeat());
            seatRow.getChildren().addAll(seatLabel, UI.hgrow(), chooseSeat);
            seatRow.setAlignment(Pos.CENTER_LEFT);
            seatRow.setVisible(false);
            seatRow.setManaged(false);
            options.setPrefWrapLength(600);
            cardBox.getStyleClass().add("card");
            cardBox.getChildren().addAll(stepTitle(step, name), options, seatRow);
        }

        VBox card() {
            return cardBox;
        }

        void reset() {
            selected = null;
            seat = 0;
            after = null;
            hadActiveLeg = false;
            optionTrips.clear();
            optionCards.clear();
            options.getChildren().clear();
            seatRow.setVisible(false);
            seatRow.setManaged(false);
        }

        /** Shows every trip of this direction for the governorate. */
        void load(Governorate gov) {
            options.getChildren().clear();
            optionTrips.clear();
            optionCards.clear();
            if (gov == null) {
                options.getChildren().add(UI.label("Pick a student or governorate to see its trips.", "muted"));
                return;
            }
            List<Trip> trips = ctx.trips.find(gov, type);
            noneCard = optionCard(null);
            options.getChildren().add(noneCard);
            for (Trip trip : trips) {
                VBox card = optionCard(trip);
                optionTrips.add(trip);
                optionCards.add(card);
                options.getChildren().add(card);
            }
            if (trips.isEmpty()) {
                options.getChildren().add(UI.label("No " + type.label().toLowerCase() + " trips are scheduled for " + gov.getName() + ".", "muted"));
            }
            restyle();
        }

        private VBox optionCard(Trip trip) {
            VBox card;
            if (trip == null) {
                card = new VBox(4, UI.label("None", "strong"),
                        UI.label("No " + type.label().toLowerCase() + " trip", "caption"));
            } else {
                Label state = trip.isFull()
                        ? UI.badge("Full · " + trip.waitingCount() + " waiting", "warning")
                        : UI.badge(trip.availableSeats() + " seats left", "success");
                card = new VBox(6, UI.label(trip.timeText(), "trip-option-time"),
                        UI.label("Bus " + trip.getBus().getBusNumber(), "caption"), state);
            }
            card.getStyleClass().add("trip-option");
            card.setOnMouseClicked(e -> {
                if (trip != null && isTooEarly(trip)) {
                    AlertUtils.warning("The return trip must be later than the departure trip");
                    return;
                }
                select(trip, 0);
                if (type == TripType.DEPARTURE) {
                    departureChanged();
                } else {
                    updateSummary();
                }
            });
            return card;
        }

        private boolean isTooEarly(Trip trip) {
            return type == TripType.RETURN && after != null && !trip.getTime().isAfter(after);
        }

        void select(Trip trip, int seatNo) {
            this.selected = trip;
            this.seat = seatNo;
            restyle();
        }

        /** Greys out return trips that do not leave after the chosen departure. */
        void setAfter(LocalTime time) {
            this.after = time;
            if (selected != null && isTooEarly(selected)) {
                selected = null;
                seat = 0;
            }
            restyle();
        }

        private void restyle() {
            if (noneCard != null) {
                noneCard.getStyleClass().remove("trip-option-selected");
                if (selected == null) {
                    noneCard.getStyleClass().add("trip-option-selected");
                }
            }
            for (int i = 0; i < optionTrips.size(); i++) {
                VBox card = optionCards.get(i);
                Trip trip = optionTrips.get(i);
                card.getStyleClass().removeAll("trip-option-selected", "trip-option-disabled");
                if (trip == selected) {
                    card.getStyleClass().add("trip-option-selected");
                }
                if (isTooEarly(trip)) {
                    card.getStyleClass().add("trip-option-disabled");
                }
            }
            boolean canPickSeat = selected != null && !selected.isFull() || isCurrentConfirmedSeat();
            seatRow.setVisible(canPickSeat);
            seatRow.setManaged(canPickSeat);
            seatLabel.setText(seat > 0 ? "Seat " + seat + " chosen" : "Seat will be assigned automatically");
        }

        /** In an edit, a trip the student already sits on stays pickable even when it is now full. */
        private boolean isCurrentConfirmedSeat() {
            if (editing == null || selected == null) {
                return false;
            }
            Booking current = editing.getBooking(type);
            return current != null && current.getStatus() == BookingStatus.CONFIRMED && current.getTrip() == selected;
        }

        private void chooseSeat() {
            if (selected == null) {
                return;
            }
            Integer picked = SeatPickerDialog.pick(owner(), selected, seat);
            if (picked != null) {
                seat = picked;
                restyle();
                updateSummary();
            }
        }

        ReservationService.LegRequest request() {
            return selected == null ? null : new ReservationService.LegRequest(selected.getId(), seat);
        }

        /** What will happen to the student on this leg. */
        String outcomeText() {
            if (selected == null) {
                return "";
            }
            Booking current = editing == null ? null : editing.getBooking(type);
            boolean unchanged = current != null && current.isActive() && current.getTrip() == selected;
            if (unchanged) {
                if (current.getStatus() == BookingStatus.WAITING) {
                    return "Stays on the waiting list (position " + current.queuePosition() + ")";
                }
                return seat > 0 && seat != current.getSeatNo()
                        ? "Moves from seat " + current.getSeatNo() + " to seat " + seat
                        : "Stays confirmed in seat " + current.getSeatNo();
            }
            if (selected.isFull()) {
                return "Trip is full: joins the waiting list at position " + (selected.waitingCount() + 1)
                        + ". The other leg is not affected.";
            }
            return seat > 0 ? "Confirmed in seat " + seat : "Confirmed, seat assigned automatically ("
                    + selected.availableSeats() + " free)";
        }
    }
}
