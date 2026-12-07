package edu.busreservation;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.gui.AppShell;
import edu.busreservation.gui.LoginView;
import edu.busreservation.gui.Theme;
import edu.busreservation.services.AppContext;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Entry point. Opens (or creates) the SQLite file in ./data, loads everything into
 * the in-memory data structures, then shows the sign-in screen.
 * <p>
 * First run: the database is empty, so the demo data is created automatically.
 * To start again from scratch, close the app and delete data/bus_reservation.db.
 */
public class Main extends Application {

    private static final String DATABASE_FILE = "data/bus_reservation.db";

    private DatabaseConnection db;
    private AppContext ctx;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        db = DatabaseConnection.openFile(DATABASE_FILE);
        ctx = AppContext.open(db, true);

        scene = new Scene(buildLogin(), 1360, 860);
        scene.getStylesheets().add(Theme.stylesheet());

        stage.setTitle("University Bus Reservation & Scheduling");
        stage.setMinWidth(1180);
        stage.setMinHeight(740);
        stage.setScene(scene);
        stage.show();
    }

    private Parent buildLogin() {
        return new LoginView(ctx, this::showShell);
    }

    private void showShell(String adminName) {
        AppShell shell = new AppShell(ctx, adminName, () -> scene.setRoot(buildLogin()));
        scene.setRoot(shell);
        shell.start();
    }

    @Override
    public void stop() {
        if (db != null) {
            db.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
