package edu.busreservation.utils;

import edu.busreservation.gui.components.FormDialog;
import edu.busreservation.gui.components.Toast;
import edu.busreservation.gui.components.UI;
import javafx.stage.Window;

/** Confirmation dialogs and user notifications, so every screen reports results the same way. */
public final class AlertUtils {

    private AlertUtils() {
    }

    /** Asks the user to confirm an action. Returns true when they accept. */
    public static boolean confirm(Window owner, String title, String message, String confirmText, boolean dangerous) {
        FormDialog dialog = new FormDialog(owner, title, null)
                .width(440)
                .content(UI.wrapped(message, "muted"))
                .primaryText(confirmText);
        if (dangerous) {
            dialog.danger();
        }
        return dialog.onSubmit(() -> { }).showAndWait();
    }

    public static void success(String message) {
        Toast.success(message);
    }

    public static void error(String message) {
        Toast.error(message);
    }

    public static void warning(String message) {
        Toast.warning(message);
    }

    public static void info(String message) {
        Toast.info(message);
    }

    /** Shows the message of an exception: business errors as they are, anything else generically. */
    public static void failure(Throwable error) {
        if (error instanceof AppException) {
            Toast.error(error.getMessage());
        } else {
            Toast.error("Something went wrong: " + error.getMessage());
        }
    }
}
