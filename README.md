# University Bus Reservation & Scheduling System

A desktop application that manages university bus transport: students reserve a **departure** trip and a **return** trip for their governorate; when a bus is full they join a **waiting list**; when a confirmed student cancels, the **first student in the queue automatically gets the freed seat**.

Built for a Data Structures course. Every required data structure is **written by hand** (no `ArrayList`, `LinkedList`, `Stack`, `Queue`, `TreeMap`... inside the business logic) and is used by the real application.

| | |
|---|---|
| Language | Java 17 |
| UI | JavaFX 21 + JavaFX CSS, Ikonli (Feather icons), JavaFX charts |
| Storage | SQLite through JDBC (`data/bus_reservation.db`, created on first run) |
| Build | Maven |
| Tests | JUnit 5 (data structures + reservation rules on a real in-memory SQLite) |

---

## 1. Requirements

* **JDK 17 or newer** (`java -version`)
* **Maven 3.8+** (`mvn -version`)
* Internet access the first time, so Maven can download the dependencies.

## 2. Run it

```bash
cd bus-reservation
mvn javafx:run
```

Sign in with **`admin` / `admin123`** (the demo account, shown on the sign-in screen).

The first start creates the database and fills it with demo data: the Mansoura, Baltim and Tanta schedules from the brief, 36 students and their reservations. Two trips are intentionally full so the waiting list is visible straight away.

To reset the demo data, close the app and delete `data/bus_reservation.db`.

### Run from an IDE

Open the folder as a Maven project and run `edu.busreservation.Launcher` (use `Launcher`, not `Main`, if the IDE complains about "JavaFX runtime components are missing").

## 3. Test it

```bash
mvn test
```

You should see all tests pass (data structures, FIFO promotion, independent legs, Undo, validation, persistence, referential integrity).

## 4. A 5 minute demo script

1. **Dashboard** - occupancy, charts, next departures.
2. **Waiting list** - pick *Tanta · Departure · 6:30 AM*: 10 seats, 3 students waiting (#1, #2, #3).
3. **Reservations** - search `20240101` (a Student ID: answered by the BST). Open a reservation: note the *separate* departure and return legs.
4. Open a Tanta reservation whose departure is **confirmed** while the return is **waiting** (Tanta students 7 and 8 on the 4:00 PM return). This is the "legs are independent" rule.
5. **Cancel** a confirmed Tanta 6:30 AM departure. A toast announces who was promoted; open the **Waiting list** again: the queue moved up and the first student now holds the freed seat.
6. Press **Undo last action** (sidebar, or Ctrl/Cmd+Z): the seat and the queue go back exactly as they were, including the promotion.
7. **New reservation** - type a Student ID, pick a departure and a return, press *Choose seat* to use the visual seat picker, confirm.
8. **Seat map** - click a reserved seat to see who sits there.
9. **Governorates** - add a city, add a departure time, then edit a trip's seat count: waiting students are promoted into the new seats.

## 5. Screens

| Screen | What it does |
|---|---|
| Sign in | Administrator login (salted SHA-256 hash). Left side is a live departure board. |
| Dashboard | Occupancy hero number, students / buses / trips / waiting, demand chart, next departures, fullest trips. |
| Reservations | Search by Reservation ID, Student ID or name; filter by status; details, edit, cancel. |
| New / Edit reservation | Student, governorate, departure, return, seat picker and a live summary of what will happen to each leg. |
| Reservation details | Both legs side by side with seat or queue position; cancel one leg or both. |
| Waiting list | FIFO queue per trip with position, student, governorate, trip time and status. |
| Seat map | Bus drawn as a grid. Available / reserved / selected seats, seat inspector, queue. |
| Students | CRUD, instant ID lookup through the BST. |
| Governorates | CRUD, and the departure / return schedule of each one. |
| Buses | CRUD, capacity, maintenance status, assigned trips. |
| Trip schedule | CRUD with filters. Each trip has its own bus and seat count. |

## 6. Project structure

```
src/main/java/edu/busreservation/
├── Main.java, Launcher.java
├── database/        DatabaseConnection (JDBC helpers, transactions), DatabaseInitializer (schema)
├── models/          Student, Governorate, Bus, Trip, Reservation, Booking + enums
├── datastructures/  MyQueue, MyStack, MyLinkedList, MyBST, SeatArray   <- hand-made
├── managers/        DataStore (in-memory structures), Student/Governorate/Bus/Trip/ReservationManager
├── services/        ReservationService (rules + Undo), WaitingListService, UndoManager/UndoRecord,
│                    AuthService, StatsService, SampleDataSeeder, AppContext (wiring)
├── gui/             one class per screen + AppShell (sidebar), components/ (dialogs, seat map, toast)
└── utils/           ValidationUtils, TimeUtils, AlertUtils, AppException
src/main/resources/styles/main.css      the whole design system
src/test/java/...                        JUnit tests
docs/                                    academic report, design system, presentation + Q&A
```

## 7. Documentation

* [`docs/ACADEMIC_REPORT.md`](docs/ACADEMIC_REPORT.md) - every data structure: definition, why, role, code, operations, Big-O, example; architecture; database; algorithms.
* [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) - colours, type, spacing, components, screens.
* [`docs/PRESENTATION_AND_QA.md`](docs/PRESENTATION_AND_QA.md) - slide-by-slide talk and likely instructor questions with answers.

## 8. Rules the system enforces

* Student ID is unique (database key + BST rejects duplicates) and must be 6-12 digits.
* A student cannot hold two active bookings on the same trip (checked in code and by a partial unique index).
* A seat belongs to one student per trip (the `SeatArray` refuses occupied seats, and a partial unique index repeats the rule in SQLite).
* A trip never exceeds its capacity; a trip cannot have more seats than its bus; a bus cannot run two trips at the same time.
* The return trip must be later than the departure trip.
* Waiting lists are FIFO; the freed seat goes to the first student in line; the status changes Waiting → Confirmed.
* Departure and return legs are independent: each is confirmed, queued or cancelled on its own.
* Students, buses, trips and governorates that still have active reservations cannot be deleted.
* Every reservation operation runs in one SQL transaction; on failure everything is rolled back and the memory is reloaded from SQLite.
* Required fields are validated and every failure shows a clear message; every success shows a toast.

## 9. Known limits (be honest about them in the viva)

* The BST is not self-balancing. It is bulk-loaded from the middle so it starts balanced, but inserting thousands of ever-increasing ids one by one would make it deeper (an AVL tree would fix this).
* Trips are a daily recurring timetable (no calendar dates).
* Undo covers reservation operations (create, cancel, cancel one leg, edit). Student, bus, trip and governorate changes clear the Undo history because old snapshots could no longer match.
* One administrator account is seeded; there is no user management screen.
