package edu.busreservation.models;

import edu.busreservation.datastructures.MyLinkedList;

public class Student {

    private final String studentId;
    private String fullName;
    private String phone;
    private Governorate governorate;
    private String faculty;
    private String department;

    /** Reservation history of this student, kept in a hand-made linked list (oldest first). */
    private final MyLinkedList<Reservation> history = new MyLinkedList<>();

    public Student(String studentId, String fullName, String phone, Governorate governorate,
                   String faculty, String department) {
        this.studentId = studentId;
        this.fullName = fullName;
        this.phone = phone;
        this.governorate = governorate;
        this.faculty = faculty;
        this.department = department;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Governorate getGovernorate() {
        return governorate;
    }

    public void setGovernorate(Governorate governorate) {
        this.governorate = governorate;
    }

    public String getFaculty() {
        return faculty;
    }

    public void setFaculty(String faculty) {
        this.faculty = faculty;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public MyLinkedList<Reservation> getHistory() {
        return history;
    }

    /** True when the student still holds at least one confirmed or waiting booking. */
    public boolean hasActiveBooking() {
        return history.search(Reservation::isActive) != null;
    }

    public String initials() {
        String[] parts = fullName.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase();
    }

    @Override
    public String toString() {
        return studentId + " · " + fullName;
    }
}
