package edu.busreservation.gui;

import edu.busreservation.gui.components.UI;
import edu.busreservation.services.AppContext;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Common frame of every screen: access to the services, navigation and a page header. */
public abstract class BaseView extends VBox {

    protected final AppContext ctx;
    protected final Navigator nav;

    protected BaseView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        getStyleClass().add("page");
        setSpacing(24);
    }

    /** Re-reads the data and redraws. Called every time the screen is shown. */
    public abstract void refresh();

    /** Title and subtitle on the left, action buttons on the right. */
    protected HBox header(String title, String subtitle, Node... actions) {
        VBox titles = new VBox(4, UI.label(title, "h1"), UI.label(subtitle, "caption"));
        HBox header = new HBox(8, titles, UI.hgrow());
        header.getChildren().addAll(actions);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    protected Window owner() {
        return getScene() == null ? null : getScene().getWindow();
    }
}
