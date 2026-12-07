package edu.busreservation.managers;

import edu.busreservation.database.DatabaseConnection;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Reservation;
import edu.busreservation.models.Student;
import edu.busreservation.services.UndoManager;
import edu.busreservation.utils.AppException;
import edu.busreservation.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Student CRUD. Students are indexed in a BST by Student ID. */
public class StudentManager {

    private final DatabaseConnection db;
    private final DataStore store;
    private final UndoManager undo;

    public StudentManager(DatabaseConnection db, DataStore store, UndoManager undo) {
        this.db = db;
        this.store = store;
        this.undo = undo;
    }

    public Student add(String studentId, String fullName, String phone, Governorate governorate,
                       String faculty, String department) {
        String id = ValidationUtils.requireStudentId(studentId);
        String name = ValidationUtils.requireText("Full name", fullName, 80);
        String cleanPhone = ValidationUtils.requirePhone(phone);
        Governorate gov = ValidationUtils.requireSelection("a governorate", governorate);
        String fac = ValidationUtils.requireText("Faculty", faculty, 60);
        String dep = ValidationUtils.requireText("Department", department, 60);
        if (store.getStudent(id) != null) {
            throw new AppException("Student ID " + id + " already exists");
        }
        db.update("INSERT INTO students(student_id, full_name, phone, governorate_id, faculty, department) VALUES (?,?,?,?,?,?)",
                id, name, cleanPhone, gov.getId(), fac, dep);
        Student student = new Student(id, name, cleanPhone, gov, fac, dep);
        store.studentIndex().insert(id, student);
        return student;
    }

    /** The Student ID is the key of the BST, so it cannot be changed; everything else can. */
    public void update(Student student, String fullName, String phone, Governorate governorate,
                       String faculty, String department) {
        String name = ValidationUtils.requireText("Full name", fullName, 80);
        String cleanPhone = ValidationUtils.requirePhone(phone);
        Governorate gov = ValidationUtils.requireSelection("a governorate", governorate);
        String fac = ValidationUtils.requireText("Faculty", faculty, 60);
        String dep = ValidationUtils.requireText("Department", department, 60);
        db.update("UPDATE students SET full_name = ?, phone = ?, governorate_id = ?, faculty = ?, department = ? WHERE student_id = ?",
                name, cleanPhone, gov.getId(), fac, dep, student.getStudentId());
        student.setFullName(name);
        student.setPhone(cleanPhone);
        student.setGovernorate(gov);
        student.setFaculty(fac);
        student.setDepartment(dep);
    }

    /** Deletes a student who has no confirmed or waiting booking, together with their cancelled history. */
    public void delete(Student student) {
        if (student.hasActiveBooking()) {
            throw new AppException(student.getFullName() + " still has active reservations. Cancel them first.");
        }
        List<Reservation> history = student.getHistory().toList();
        db.runInTransaction(() -> {
            db.update("DELETE FROM reservations WHERE student_id = ?", student.getStudentId());
            db.update("DELETE FROM students WHERE student_id = ?", student.getStudentId());
        });
        for (Reservation r : history) {
            store.removeReservation(r);
        }
        store.studentIndex().delete(student.getStudentId());
        undo.clear();
    }

    public int reservationCount(Student student) {
        return student.getHistory().size();
    }

    /**
     * An exact Student ID is found with the BST in O(log n). Any other text filters
     * the in-order list by ID, name or phone.
     */
    public List<Student> search(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return store.students().toList();
        }
        Student exact = store.getStudent(q);
        List<Student> result = new ArrayList<>();
        if (exact != null) {
            result.add(exact);
            return result;
        }
        String lower = q.toLowerCase(Locale.ROOT);
        for (Student s : store.students()) {
            if (s.getStudentId().contains(lower) || s.getFullName().toLowerCase(Locale.ROOT).contains(lower)
                    || s.getPhone().contains(lower)) {
                result.add(s);
            }
        }
        return result;
    }
}
