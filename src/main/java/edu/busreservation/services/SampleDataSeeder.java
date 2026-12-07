package edu.busreservation.services;

import edu.busreservation.models.Bus;
import edu.busreservation.models.BusStatus;
import edu.busreservation.models.Governorate;
import edu.busreservation.models.Student;
import edu.busreservation.models.Trip;
import edu.busreservation.models.TripType;
import edu.busreservation.utils.TimeUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Demo data: the three schedules from the project brief plus students and
 * reservations. The reservations go through ReservationService, so the demo
 * state (full trips, waiting queues) is produced by the real Queue/Array logic.
 * <p>
 * What the demo contains on purpose:
 * <ul>
 *   <li>Tanta 6:30 AM departure has 10 seats and 13 students: 10 confirmed, 3 waiting.</li>
 *   <li>Tanta 4:00 PM return has 6 seats and 8 students: 6 confirmed, 2 waiting. Students 7 and 8
 *       are confirmed on the 6:30 AM departure but waiting on the return - the legs are independent.</li>
 * </ul>
 */
public final class SampleDataSeeder {

    private static final String[][] TANTA = {
            {"Ahmed Mostafa Hassan", "Engineering", "Computer Engineering"},
            {"Mariam Khaled Salem", "Engineering", "Electrical Engineering"},
            {"Omar Tarek Abdelrahman", "Science", "Computer Science"},
            {"Nour Hesham Fathy", "Commerce", "Accounting"},
            {"Youssef Adel Mahmoud", "Engineering", "Mechanical Engineering"},
            {"Salma Ibrahim El-Sayed", "Pharmacy", "Clinical Pharmacy"},
            {"Mahmoud Samir Zaki", "Engineering", "Civil Engineering"},
            {"Hana Waleed Ragab", "Science", "Mathematics"},
            {"Karim Ashraf Moustafa", "Commerce", "Business Administration"},
            {"Dina Sherif Awad", "Arts", "English Language"},
            {"Mostafa Gamal Eid", "Engineering", "Computer Engineering"},
            {"Farah Medhat Lotfy", "Science", "Chemistry"},
            {"Abdullah Reda Khalil", "Engineering", "Electrical Engineering"},
            {"Rana Ayman Hegazy", "Medicine", "General Medicine"}
    };

    private static final String[][] MANSOURA = {
            {"Mohamed Essam Nabil", "Engineering", "Computer Engineering"},
            {"Aya Mahmoud Fouad", "Medicine", "General Medicine"},
            {"Hassan Yasser Darwish", "Science", "Physics"},
            {"Laila Osama Hamed", "Commerce", "Marketing"},
            {"Ali Hossam Abbas", "Engineering", "Mechanical Engineering"},
            {"Nada Tamer Sabry", "Pharmacy", "Pharmaceutics"},
            {"Zeyad Magdy Anwar", "Engineering", "Civil Engineering"},
            {"Jana Emad Saad", "Arts", "Psychology"},
            {"Tamer Nasser Gad", "Science", "Computer Science"},
            {"Habiba Wael Shaker", "Commerce", "Accounting"},
            {"Seif Alaa Montasser", "Engineering", "Electrical Engineering"},
            {"Malak Hany Soliman", "Science", "Biology"},
            {"Adham Khaled Rashed", "Engineering", "Computer Engineering"},
            {"Yara Mohsen Farag", "Medicine", "General Medicine"}
    };

    private static final String[][] BALTIM = {
            {"Ibrahim Salah Gaber", "Engineering", "Civil Engineering"},
            {"Mennatallah Said Okasha", "Science", "Chemistry"},
            {"Khaled Fawzy Nagy", "Commerce", "Business Administration"},
            {"Shahd Rabie Ismail", "Arts", "History"},
            {"Bassem Lotfy Younis", "Engineering", "Mechanical Engineering"},
            {"Heba Ramadan Atta", "Pharmacy", "Clinical Pharmacy"},
            {"Marwan Fathy Zahran", "Science", "Mathematics"},
            {"Reem Diaa Mansour", "Commerce", "Accounting"}
    };

    private SampleDataSeeder() {
    }

    public static void seed(AppContext ctx) {
        Governorate mansoura = ctx.governorates.add("Mansoura");
        Governorate baltim = ctx.governorates.add("Baltim");
        Governorate tanta = ctx.governorates.add("Tanta");

        Bus m1 = ctx.buses.add("BUS-101", 30, BusStatus.AVAILABLE);
        Bus m2 = ctx.buses.add("BUS-102", 24, BusStatus.AVAILABLE);
        Bus b1 = ctx.buses.add("BUS-201", 20, BusStatus.AVAILABLE);
        Bus b2 = ctx.buses.add("BUS-202", 16, BusStatus.AVAILABLE);
        Bus t1 = ctx.buses.add("BUS-301", 12, BusStatus.AVAILABLE);
        Bus t2 = ctx.buses.add("BUS-302", 16, BusStatus.AVAILABLE);

        // Mansoura: departures 7:00, 9:00, 11:00 - returns 12:00 to 4:00 PM
        trip(ctx, mansoura, m1, TripType.DEPARTURE, "7:00 AM", 24);
        trip(ctx, mansoura, m2, TripType.DEPARTURE, "9:00 AM", 24);
        trip(ctx, mansoura, m1, TripType.DEPARTURE, "11:00 AM", 24);
        trip(ctx, mansoura, m2, TripType.RETURN, "12:00 PM", 24);
        trip(ctx, mansoura, m1, TripType.RETURN, "1:00 PM", 24);
        trip(ctx, mansoura, m2, TripType.RETURN, "2:00 PM", 24);
        trip(ctx, mansoura, m1, TripType.RETURN, "3:00 PM", 24);
        trip(ctx, mansoura, m2, TripType.RETURN, "4:00 PM", 24);

        // Baltim: departures 8:00, 10:00 - returns 12:00 to 4:00 PM
        trip(ctx, baltim, b1, TripType.DEPARTURE, "8:00 AM", 20);
        trip(ctx, baltim, b2, TripType.DEPARTURE, "10:00 AM", 16);
        trip(ctx, baltim, b1, TripType.RETURN, "12:00 PM", 20);
        trip(ctx, baltim, b2, TripType.RETURN, "1:00 PM", 16);
        trip(ctx, baltim, b1, TripType.RETURN, "2:00 PM", 20);
        trip(ctx, baltim, b2, TripType.RETURN, "3:00 PM", 16);
        trip(ctx, baltim, b1, TripType.RETURN, "4:00 PM", 20);

        // Tanta: departures 6:30, 9:00 - returns 1:00 to 4:00 PM (small capacities on purpose, to show the waiting list)
        trip(ctx, tanta, t1, TripType.DEPARTURE, "6:30 AM", 10);
        trip(ctx, tanta, t2, TripType.DEPARTURE, "9:00 AM", 16);
        trip(ctx, tanta, t1, TripType.RETURN, "1:00 PM", 12);
        trip(ctx, tanta, t2, TripType.RETURN, "2:00 PM", 16);
        trip(ctx, tanta, t1, TripType.RETURN, "3:00 PM", 12);
        trip(ctx, tanta, t2, TripType.RETURN, "4:00 PM", 6);

        List<Student> tantaStudents = students(ctx, tanta, TANTA, 100);
        List<Student> mansouraStudents = students(ctx, mansoura, MANSOURA, 200);
        List<Student> baltimStudents = students(ctx, baltim, BALTIM, 300);

        // Tanta
        for (int i = 0; i <= 12; i++) {
            String back = i <= 7 ? "4:00 PM" : "2:00 PM";
            book(ctx, tantaStudents.get(i), tanta, "6:30 AM", back);
        }
        book(ctx, tantaStudents.get(13), tanta, "9:00 AM", "3:00 PM");

        // Mansoura
        for (int i = 0; i <= 8; i++) {
            book(ctx, mansouraStudents.get(i), mansoura, "7:00 AM", i <= 3 ? "12:00 PM" : "2:00 PM");
        }
        book(ctx, mansouraStudents.get(9), mansoura, "9:00 AM", "1:00 PM");
        book(ctx, mansouraStudents.get(10), mansoura, "9:00 AM", "1:00 PM");
        book(ctx, mansouraStudents.get(11), mansoura, "9:00 AM", null);
        book(ctx, mansouraStudents.get(12), mansoura, "11:00 AM", "4:00 PM");
        book(ctx, mansouraStudents.get(13), mansoura, "11:00 AM", "4:00 PM");

        // Baltim
        for (int i = 0; i <= 4; i++) {
            book(ctx, baltimStudents.get(i), baltim, "8:00 AM", "1:00 PM");
        }
        book(ctx, baltimStudents.get(5), baltim, "10:00 AM", "3:00 PM");
        book(ctx, baltimStudents.get(6), baltim, "10:00 AM", null);
        book(ctx, baltimStudents.get(7), baltim, null, "3:00 PM");

        // The demo history is not something the user should be able to undo.
        ctx.undo.clear();
    }

    private static void trip(AppContext ctx, Governorate gov, Bus bus, TripType type, String time, int capacity) {
        ctx.trips.add(gov, bus, type, TimeUtils.parseFlexible(time), capacity);
    }

    private static List<Student> students(AppContext ctx, Governorate gov, String[][] rows, int offset) {
        List<Student> created = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            int number = offset + i + 1;
            String id = "2024" + String.format("%04d", number);
            String phone = String.format("010%08d", 20000000 + number * 137);
            created.add(ctx.students.add(id, rows[i][0], phone, gov, rows[i][1], rows[i][2]));
        }
        return created;
    }

    private static void book(AppContext ctx, Student student, Governorate gov, String departure, String back) {
        ctx.reservations.createReservation(student.getStudentId(), gov.getId(),
                departure == null ? null : leg(ctx, gov, TripType.DEPARTURE, departure),
                back == null ? null : leg(ctx, gov, TripType.RETURN, back));
    }

    private static ReservationService.LegRequest leg(AppContext ctx, Governorate gov, TripType type, String time) {
        for (Trip t : ctx.trips.find(gov, type)) {
            if (t.getTime().equals(TimeUtils.parseFlexible(time))) {
                return new ReservationService.LegRequest(t.getId(), 0);
            }
        }
        throw new IllegalStateException("Demo trip not found: " + time);
    }
}
