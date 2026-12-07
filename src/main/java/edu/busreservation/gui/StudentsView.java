package edu.busreservation.gui;

import edu.busreservation.gui.components.FormDialog;
import edu.busreservation.gui.components.UI;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Student;
import edu.busreservation.services.AppContext;
import edu.busreservation.utils.AlertUtils;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

import java.util.List;

/** Student management with an instant Student ID lookup that is answered by the BST. */
public class StudentsView extends BaseView {

    private final TableView<Student> table = UI.table("No students match your search.");
    private final TextField searchField = new TextField();
    private final Label searchNote = UI.label("", "caption");
    private final Button editButton = UI.button("Edit", "fth-edit-2", "secondary");
    private final Button deleteButton = UI.button("Delete", "fth-trash-2", "danger");

    public StudentsView(AppContext ctx, Navigator nav) {
        super(ctx, nav);

        Button addButton = UI.button("Add student", "fth-user-plus", "primary");
        addButton.setOnAction(e -> openForm(null));
        editButton.setOnAction(e -> openForm(table.getSelectionModel().getSelectedItem()));
        deleteButton.setOnAction(e -> delete());

        searchField.textProperty().addListener((obs, oldValue, newValue) -> reload());
        HBox search = UI.searchBox(searchField, "Search by Student ID, name or phone");
        search.setPrefWidth(380);

        HBox toolbar = UI.hbox(8, search, searchNote, UI.hgrow(), editButton, deleteButton);

        UI.addColumns(table,
                UI.textColumn("Student ID", Student::getStudentId, 110),
                UI.textColumn("Full name", Student::getFullName, 200),
                UI.textColumn("Phone", Student::getPhone, 120),
                UI.textColumn("Governorate", s -> s.getGovernorate().getName(), 110),
                UI.textColumn("Faculty", Student::getFaculty, 110),
                UI.textColumn("Department", Student::getDepartment, 170),
                UI.textColumn("Reservations", s -> String.valueOf(ctx.students.reservationCount(s)), 100));
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> updateButtons());
        table.setRowFactory(tv -> {
            javafx.scene.control.TableRow<Student> row = new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    openForm(row.getItem());
                }
            });
            return row;
        });

        getChildren().addAll(header("Students", "Everyone who can reserve a seat", addButton), toolbar, table);
        updateButtons();
    }

    @Override
    public void refresh() {
        reload();
    }

    private void reload() {
        String query = searchField.getText();
        List<Student> result = ctx.students.search(query);
        table.setItems(FXCollections.observableArrayList(result));
        if (query != null && !query.isBlank() && ctx.store.getStudent(query) != null) {
            searchNote.setText("Found by ID with the BST in " + ctx.store.studentIndex().getLastComparisons()
                    + " comparison(s) · " + ctx.store.studentIndex().size() + " students indexed");
        } else if (query != null && !query.isBlank()) {
            searchNote.setText(result.size() + " match(es)");
        } else {
            searchNote.setText(ctx.store.studentIndex().size() + " students · tree height "
                    + ctx.store.studentIndex().height());
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean selected = table.getSelectionModel().getSelectedItem() != null;
        editButton.setDisable(!selected);
        deleteButton.setDisable(!selected);
    }

    private void openForm(Student existing) {
        TextField id = new TextField();
        TextField name = new TextField();
        TextField phone = new TextField();
        TextField faculty = new TextField();
        TextField department = new TextField();
        ComboBox<Governorate> governorate = new ComboBox<>(FXCollections.observableArrayList(ctx.governorates.all()));
        governorate.setPromptText("Select");
        id.setPromptText("e.g. 20240101");
        phone.setPromptText("e.g. 01012345678");

        if (existing != null) {
            id.setText(existing.getStudentId());
            id.setDisable(true);
            name.setText(existing.getFullName());
            phone.setText(existing.getPhone());
            faculty.setText(existing.getFaculty());
            department.setText(existing.getDepartment());
            governorate.setValue(existing.getGovernorate());
        }

        FormDialog dialog = new FormDialog(owner(), existing == null ? "Add student" : "Edit student",
                existing == null ? "The Student ID must be unique." : "The Student ID cannot be changed.")
                .field("Student ID", id)
                .field("Governorate", governorate)
                .wideField("Full name", name)
                .field("Phone number", phone)
                .field("Faculty", faculty)
                .wideField("Department", department)
                .primaryText(existing == null ? "Add student" : "Save changes");
        dialog.onSubmit(() -> {
            if (existing == null) {
                ctx.students.add(id.getText(), name.getText(), phone.getText(), governorate.getValue(),
                        faculty.getText(), department.getText());
            } else {
                ctx.students.update(existing, name.getText(), phone.getText(), governorate.getValue(),
                        faculty.getText(), department.getText());
            }
        });
        if (dialog.showAndWait()) {
            AlertUtils.success(existing == null ? "Student added" : "Student updated");
            nav.refreshUndo();
            reload();
        }
    }

    private void delete() {
        Student student = table.getSelectionModel().getSelectedItem();
        if (student == null) {
            return;
        }
        boolean yes = AlertUtils.confirm(owner(), "Delete student",
                "Delete " + student.getFullName() + " (" + student.getStudentId() + ")? Their cancelled reservation history is deleted too. This cannot be undone.",
                "Delete", true);
        if (!yes) {
            return;
        }
        try {
            ctx.students.delete(student);
            AlertUtils.success("Student deleted");
            nav.refreshUndo();
            reload();
        } catch (RuntimeException e) {
            AlertUtils.failure(e);
        }
    }
}
