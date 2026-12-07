package edu.busreservation.gui.components;

import edu.busreservation.gui.Theme;
import edu.busreservation.utils.AppException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * The one modal dialog used everywhere (forms, confirmations, the seat picker).
 * The submit handler throws an AppException to keep the dialog open and show the
 * message inside it; when it returns normally the dialog closes with success.
 */
public class FormDialog {

    private final Stage stage = new Stage();
    private final Window owner;
    private final VBox card = new VBox(16);
    private final GridPane grid = new GridPane();
    private final Label errorLabel = new Label();
    private final HBox errorBox = new HBox(errorLabel);
    private final Button primary;
    private final Button cancel;
    private Runnable submitHandler = () -> { };
    private boolean confirmed;
    private int column;
    private int row;

    public FormDialog(Window owner, String title, String subtitle) {
        this.owner = owner;

        VBox heading = new VBox(4, UI.label(title, "h2"));
        if (subtitle != null && !subtitle.isEmpty()) {
            heading.getChildren().add(UI.wrapped(subtitle, "caption"));
        }

        grid.setHgap(16);
        grid.setVgap(16);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(50);
        left.setHgrow(Priority.ALWAYS);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(50);
        right.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(left, right);

        errorLabel.setWrapText(true);
        errorBox.getStyleClass().add("dialog-error");
        errorBox.setVisible(false);
        errorBox.setManaged(false);

        cancel = UI.button("Cancel", null, "secondary");
        primary = UI.button("Save", null, "primary");
        cancel.setCancelButton(true);
        primary.setDefaultButton(true);
        cancel.setOnAction(e -> stage.close());
        primary.setOnAction(e -> submit());

        HBox buttons = new HBox(8, UI.hgrow(), cancel, primary);
        buttons.setAlignment(Pos.CENTER_RIGHT);

        card.getStyleClass().add("dialog-card");
        card.setPrefWidth(540);
        card.getChildren().addAll(heading, grid, errorBox, buttons);

        StackPane backdrop = new StackPane(card);
        backdrop.getStyleClass().add("dialog-backdrop");
        backdrop.setPadding(new Insets(28));

        Scene scene = new Scene(backdrop);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Theme.stylesheet());

        stage.initStyle(StageStyle.TRANSPARENT);
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }
        stage.setScene(scene);
    }

    /** A labelled field that takes half of the row. */
    public FormDialog field(String label, Node control) {
        grid.add(labelled(label, control), column, row);
        column++;
        if (column == 2) {
            column = 0;
            row++;
        }
        return this;
    }

    /** A labelled field that takes the whole row. */
    public FormDialog wideField(String label, Node control) {
        if (column != 0) {
            column = 0;
            row++;
        }
        grid.add(labelled(label, control), 0, row, 2, 1);
        row++;
        return this;
    }

    /** Any node (text, a seat map...) across the whole row. */
    public FormDialog content(Node node) {
        if (column != 0) {
            column = 0;
            row++;
        }
        grid.add(node, 0, row, 2, 1);
        row++;
        return this;
    }

    public FormDialog width(double width) {
        card.setPrefWidth(width);
        return this;
    }

    public FormDialog primaryText(String text) {
        primary.setText(text);
        return this;
    }

    public FormDialog danger() {
        primary.getStyleClass().remove("btn-primary");
        primary.getStyleClass().add("btn-danger-solid");
        return this;
    }

    public FormDialog onSubmit(Runnable handler) {
        this.submitHandler = handler;
        return this;
    }

    /** Closes the dialog as if the primary button had succeeded (used by extra buttons inside the content). */
    public void closeWithSuccess() {
        confirmed = true;
        stage.close();
    }

    public void showError(String message) {
        errorLabel.setText(message);
        errorBox.setVisible(true);
        errorBox.setManaged(true);
        stage.sizeToScene();
    }

    /** Shows the dialog and waits. Returns true when it was submitted successfully. */
    public boolean showAndWait() {
        stage.setOnShown(e -> {
            if (owner != null) {
                stage.setX(owner.getX() + (owner.getWidth() - stage.getWidth()) / 2);
                stage.setY(owner.getY() + (owner.getHeight() - stage.getHeight()) / 3);
            }
        });
        stage.showAndWait();
        return confirmed;
    }

    private void submit() {
        try {
            submitHandler.run();
            confirmed = true;
            stage.close();
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            showError("Something went wrong: " + e.getMessage());
        }
    }

    private static VBox labelled(String label, Node control) {
        VBox box = new VBox(6, UI.label(label, "field-label"), control);
        if (control instanceof javafx.scene.layout.Region) {
            ((javafx.scene.layout.Region) control).setMaxWidth(Double.MAX_VALUE);
        }
        return box;
    }
}
