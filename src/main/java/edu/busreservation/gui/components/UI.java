package edu.busreservation.gui.components;

import edu.busreservation.models.BookingStatus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.TripType;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.Arrays;
import java.util.function.Function;

/** Small factory methods so every screen builds the same looking controls. */
public final class UI {

    private UI() {
    }

    // ---------------------------------------------------------------- text

    public static Label label(String text, String... styleClasses) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        return label;
    }

    public static Label wrapped(String text, String... styleClasses) {
        Label label = label(text, styleClasses);
        label.setWrapText(true);
        return label;
    }

    // ---------------------------------------------------------------- buttons

    /** variant: primary, secondary, danger, danger-solid or ghost. */
    public static Button button(String text, String icon, String variant) {
        Button button = new Button(text);
        button.getStyleClass().addAll("btn", "btn-" + variant);
        if (icon != null) {
            button.setGraphic(Icons.of(icon, 15));
            button.setGraphicTextGap(8);
        }
        button.setFocusTraversable(false);
        return button;
    }

    public static Button iconButton(String icon, String tooltip) {
        Button button = new Button();
        button.getStyleClass().add("icon-btn");
        button.setGraphic(Icons.of(icon, 16));
        button.setFocusTraversable(false);
        if (tooltip != null) {
            button.setTooltip(new Tooltip(tooltip));
        }
        return button;
    }

    // ---------------------------------------------------------------- layout

    public static VBox card(Node... children) {
        VBox box = new VBox(16, children);
        box.getStyleClass().add("card");
        return box;
    }

    public static HBox hbox(double spacing, Node... children) {
        HBox box = new HBox(spacing, children);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    public static VBox vbox(double spacing, Node... children) {
        return new VBox(spacing, children);
    }

    /** An empty node that pushes its siblings apart inside an HBox. */
    public static Region hgrow() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /** An empty node that pushes its siblings apart inside a VBox. */
    public static Region vgrow() {
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    public static Region divider() {
        Region line = new Region();
        line.getStyleClass().add("divider");
        return line;
    }

    // ---------------------------------------------------------------- badges

    /** kind: success, warning, danger, neutral or primary. */
    public static Label badge(String text, String kind) {
        Label label = new Label(text);
        label.getStyleClass().addAll("badge", "badge-" + kind);
        Region dot = new Region();
        dot.getStyleClass().add("badge-dot");
        dot.setMinSize(6, 6);
        dot.setPrefSize(6, 6);
        dot.setMaxSize(6, 6);
        label.setGraphic(dot);
        return label;
    }

    public static Label statusBadge(BookingStatus status) {
        switch (status) {
            case CONFIRMED:
                return badge(status.label(), "success");
            case WAITING:
                return badge(status.label(), "warning");
            default:
                return badge(status.label(), "neutral");
        }
    }

    public static Label busStatusBadge(BusStatus status) {
        return badge(status.label(), status == BusStatus.AVAILABLE ? "success" : "warning");
    }

    public static Label typeBadge(TripType type) {
        return badge(type.label(), type == TripType.DEPARTURE ? "primary" : "neutral");
    }

    // ---------------------------------------------------------------- search

    /** Wraps a text field with a magnifier icon. The returned box is what you add to the layout. */
    public static HBox searchBox(TextField field, String prompt) {
        field.setPromptText(prompt);
        HBox box = new HBox(0, Icons.of("fth-search", 15), field);
        box.getStyleClass().add("search-box");
        box.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(field, Priority.ALWAYS);
        return box;
    }

    // ---------------------------------------------------------------- meters

    /** A horizontal meter filled to the given fraction (0 to 1). kind: "" (blue), warning or danger. */
    public static Pane meter(double fraction, String kind) {
        double clamped = Math.max(0, Math.min(1, fraction));
        Region fill = new Region();
        fill.getStyleClass().add("meter-fill");
        if (kind != null && !kind.isEmpty()) {
            fill.getStyleClass().add("meter-fill-" + kind);
        }
        StackPane track = new StackPane(fill);
        track.getStyleClass().add("meter-track");
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        fill.prefWidthProperty().bind(track.widthProperty().multiply(clamped));
        fill.maxWidthProperty().bind(track.widthProperty().multiply(clamped));
        return track;
    }

    // ---------------------------------------------------------------- combo boxes

    /** Tells a ComboBox how to print its items. */
    public static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<T>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : toText.apply(value);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        };
    }

    // ---------------------------------------------------------------- tables

    public static <S> TableView<S> table(String emptyMessage) {
        TableView<S> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(label(emptyMessage, "muted"));
        table.setMinHeight(240);
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    public static <S> TableColumn<S, String> textColumn(String title, Function<S, String> value, double width) {
        TableColumn<S, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    /** A column whose cells show a node (badge, button...) built from the row item. */
    public static <S> TableColumn<S, S> nodeColumn(String title, Function<S, Node> factory, double width) {
        TableColumn<S, S> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<S>(cell.getValue()));
        column.setCellFactory(col -> new TableCell<S, S>() {
            @Override
            protected void updateItem(S item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    setGraphic(factory.apply(item));
                }
            }
        });
        column.setSortable(false);
        column.setPrefWidth(width);
        return column;
    }

    @SafeVarargs
    public static <S> void addColumns(TableView<S> table, TableColumn<S, ?>... columns) {
        table.getColumns().addAll(Arrays.asList(columns));
    }
}
