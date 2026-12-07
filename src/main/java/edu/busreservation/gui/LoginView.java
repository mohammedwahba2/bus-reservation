package edu.busreservation.gui;

import edu.busreservation.gui.components.Icons;
import edu.busreservation.gui.components.Toast;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Trip;
import edu.busreservation.services.AppContext;
import edu.busreservation.services.AuthService;
import edu.busreservation.utils.AppException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.List;
import java.util.function.Consumer;

/**
 * Administrator sign-in. The left side is a live departure board, the one thing
 * that is only true of this product: it shows the real next buses from the database.
 */
public class LoginView extends StackPane {

    public LoginView(AppContext ctx, Consumer<String> onSuccess) {
        // ---- left: departure board
        VBox art = new VBox(24);
        art.getStyleClass().add("login-art");
        art.setPrefWidth(520);
        art.setMinWidth(420);
        art.setMaxWidth(560);

        StackPane mark = new StackPane(Icons.of("fth-truck", 20));
        mark.getStyleClass().add("brand-mark");
        HBox brand = UI.hbox(12, mark, new VBox(2, UI.label("University Bus", "h2"), UI.label("Reservation & Scheduling", "caption")));

        VBox board = new VBox();
        List<Trip> next = ctx.stats.upcomingDepartures(LocalTime.now(), 5);
        for (int i = 0; i < next.size(); i++) {
            Trip t = next.get(i);
            HBox row = new HBox(16, UI.label(t.timeText(), "board-time"), UI.label(t.getGovernorate().getName(), "strong"),
                    UI.hgrow(), UI.label(t.isFull() ? "FULL" : t.availableSeats() + " seats", "caption"));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add(i == next.size() - 1 ? "board-row-last" : "board-row");
            board.getChildren().add(row);
        }
        if (next.isEmpty()) {
            board.getChildren().add(UI.label("Schedules will appear here.", "caption"));
        }
        Label boardTitle = UI.label("NEXT DEPARTURES", "eyebrow");
        boardTitle.setStyle("-fx-text-fill: #9AA7C4;");
        VBox.setVgrow(board, Priority.NEVER);

        Label tagline = UI.wrapped("Every student gets a seat, or a place in line.", "h1");
        tagline.setStyle("-fx-font-size: 28px;");
        art.getChildren().addAll(brand, UI.vgrow(), tagline,
                UI.wrapped("Departure and return trips are booked independently, and the first student in the queue "
                        + "gets any seat that is released.", "caption"),
                boardTitle, board);

        // ---- right: form
        TextField username = new TextField(AuthService.DEFAULT_USERNAME);
        PasswordField password = new PasswordField();
        username.setPromptText("Username");
        password.setPromptText("Password");
        Label error = UI.wrapped("", "dialog-error");
        error.setVisible(false);
        error.setManaged(false);
        error.setStyle("-fx-text-fill: #B42318; -fx-font-weight: 600;");

        Button signIn = UI.button("Sign in", "fth-lock", "primary");
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setDefaultButton(true);
        Runnable attempt = () -> {
            try {
                String name = ctx.auth.authenticate(username.getText(), password.getText());
                onSuccess.accept(name);
            } catch (AppException e) {
                error.setText(e.getMessage());
                error.setVisible(true);
                error.setManaged(true);
                password.clear();
                password.requestFocus();
            }
        };
        signIn.setOnAction(e -> attempt.run());

        VBox form = new VBox(16,
                UI.label("Administrator sign in", "h1"),
                UI.label("Use your transport office account.", "caption"),
                new VBox(6, UI.label("Username", "field-label"), username),
                new VBox(6, UI.label("Password", "field-label"), password),
                error,
                signIn,
                hint());
        form.setMaxWidth(360);
        form.setAlignment(Pos.CENTER_LEFT);

        StackPane formSide = new StackPane(form);
        formSide.getStyleClass().add("login-form");
        formSide.setPadding(new Insets(48));
        HBox.setHgrow(formSide, Priority.ALWAYS);

        HBox split = new HBox(art, formSide);
        getChildren().add(split);
        Toast.install(this);
    }

    private HBox hint() {
        Label text = UI.label("Demo account: " + AuthService.DEFAULT_USERNAME + " / " + AuthService.DEFAULT_PASSWORD, "caption");
        HBox box = new HBox(text);
        box.getStyleClass().add("hint-box");
        return box;
    }
}
