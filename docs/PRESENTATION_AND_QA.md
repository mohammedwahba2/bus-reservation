# Presentation and instructor Q&A

## Part 1 - Talk outline (10 to 12 minutes, 10 slides)

**Slide 1 - Title.** University Bus Reservation & Scheduling System. One sentence: *a desktop app where every Data Structure has a job.*

**Slide 2 - The problem.** Buses have fixed times per governorate. Seats are limited. Students need a departure and a return. Full bus → waiting list, and the right student must get a cancelled seat.

**Slide 3 - Architecture.** Four layers (screens → services → managers → database). Two copies of the data: SQLite is permanent, the hand-made data structures are the working copy; every operation changes both inside one transaction.

**Slide 4 - Data structures at a glance.** The table from the report: Queue → waiting list, Stack → undo, Array → seats, BST → search by ID, Linked list → histories. Stress: *none of them is a `java.util` collection.*

**Slide 5 - Queue (live demo).** Waiting list screen for Tanta 6:30 AM (3 waiting). Cancel a confirmed seat → toast "X moved from the waiting list to seat N". Show the queue moved up. Code: `enqueue` / `dequeue` (5 lines each).

**Slide 6 - Array.** Seat map. Click a reserved seat (tooltip + inspector). Explain `assign` refuses an occupied cell, O(1) access by seat number. Show the same rule repeated as a unique index in SQLite.

**Slide 7 - Independent legs.** Open a student who is Confirmed on the departure and Waiting on the return. One reservation, two rows (`trip_reservations`), two statuses, two seats.

**Slide 8 - Stack = Undo.** Cancel a reservation (promotion happens), press Undo: seat and queue position return. Explain the snapshot (memento) and why it is LIFO.

**Slide 9 - BST.** Students screen: type an ID → "found with the BST in 3 comparisons". Show the deletion cases (leaf / one child / two children) and the balanced bulk load. Mention limits (not self-balancing).

**Slide 10 - Quality.** Validation rules, transactions, 80 JUnit tests, design system. Future work: AVL tree, calendar dates, passengers' own login, notifications.

### Demo checklist (before presenting)
* Delete `data/bus_reservation.db` for fresh demo data, run `mvn javafx:run`, sign in `admin / admin123`.
* Have these ready: Tanta 6:30 AM departure (full, 3 waiting), Tanta 4:00 PM return (full, 2 waiting), student `20240107` (departure confirmed, return waiting).
* Practise the cancel → promote → Undo sequence twice.

---

## Part 2 - Questions an instructor may ask, with answers

### General

**1. Why did you use these five structures?**
Because each matches one need: FIFO fairness (queue), reversing the last action (stack), O(1) access to a numbered seat (array), fast lookup by unique id (BST), growing per-student history (linked list). Removing any of them would remove a feature.

**2. Which parts are written by you and which come from Java?**
All five structures are my own classes in `datastructures/`. I use Java only for the language itself (arrays, generics, `Iterable`), JDBC/SQLite for storage, JavaFX for the interface, and `java.util.List` only to hand data to JavaFX tables.

**3. Why keep data in memory and in SQLite?**
SQLite gives persistence and constraints. The structures give the algorithmic behaviour the course is about (FIFO, O(1) seats, O(log n) search). `DataStore.loadAll()` rebuilds the structures from SQLite at start-up; each operation updates both in one transaction; on error everything is rolled back and reloaded.

### Queue

**4. Why a linked queue and not an array queue?**
Waiting lists have no fixed size, and enqueue/dequeue are O(1) with a tail pointer. An array queue needs resizing or a circular buffer.

**5. What happens when a student in the middle of the queue cancels?**
`MyQueue.remove(x)` unlinks that node (O(n)); everyone else keeps their relative order, so FIFO is preserved.

**6. How do you keep the order after closing the application?**
Each waiting leg stores `queue_seq`, an increasing arrival number. On start-up the waiting rows are read `ORDER BY queue_seq` and enqueued in that order.

**7. Is the queue per trip or global?**
Per trip: `Trip.waiting`. A student waiting for Tanta 6:30 never blocks Mansoura 7:00.

**8. Who gets the freed seat?**
The student at the front of that trip's queue, in the **same seat number** that was released (`WaitingListService.promoteNext`).

### Stack / Undo

**9. How does Undo restore the previous state and not just show a message?**
Before each operation a snapshot of all reservation rows (status, seat, queue number) is pushed. Undo pops it, rewrites the tables in one transaction and rebuilds the structures. Test `undoingACancellationRestoresTheSeatAndTheQueue` proves the seat and the promoted student's queue position come back.

**10. Why snapshots and not "inverse operations"?**
A cancellation also triggers a promotion; the inverse of "cancel" would have to undo the promotion and put the student back at the right place in the queue. A snapshot restores everything exactly, with no special cases.

**11. What is the cost?**
O(R) per operation to copy R reservations, and O(R) to restore. Acceptable for a university-sized data set. For millions of rows I would store only the affected trips.

**12. Why is there no Redo?**
Not required; it would need a second stack (pop from undo, push to redo, clear redo on a new action).

### Linked list

**13. Where exactly is the linked list used?**
`Student.history` (a student's reservations), `DataStore.reservationList` (all reservations in order), and as the result of the BST in-order traversal.

**14. Why singly linked with a tail pointer?**
Appending is the common operation, and the tail pointer makes it O(1). I never need to walk backwards, so a doubly linked list would waste memory.

**15. Complexity of delete/search?**
O(n) because the list has no index or order.

### Array

**16. How do you prevent two students from getting the same seat?**
`SeatArray.assign` throws if the cell is not null. Beyond that, a partial unique index `(trip_id, seat_no) WHERE status='CONFIRMED'` repeats the rule in SQLite.

**17. Why an array and not a list?**
The number of seats is fixed per trip and seats are addressed by number. Array access is O(1) and a null cell is the natural "free" marker.

**18. What happens when the capacity of a trip changes?**
Growing: `resize` copies occupants to a bigger array, then waiting students are promoted into the new seats. Shrinking: refused if an occupied seat number is higher than the new capacity.

### BST

**19. Why a BST and not a hash map?**
A BST keeps keys ordered, so in-order traversal gives students sorted by ID for free (the table) and the same structure gave me the dashboard's "next departures" sorted by time. The course also asks for it. A hash map would be O(1) average but unordered.

**20. What is the worst case, and what did you do about it?**
A BST fed sorted keys becomes a chain, O(n). Start-up loading inserts from the middle outwards (`bulkInsert`), so the tree starts balanced. A self-balancing tree (AVL) is future work.

**21. Show the three deletion cases.**
Leaf: detach. One child: the parent points to the child. Two children: copy the in-order successor (leftmost node of the right subtree) into the node and delete the successor. Code is in `MyBST.delete`; every case has a test.

**22. Why iterative instead of recursive?**
No stack overflow on a degenerate tree, and the in-order traversal uses my own `MyStack`, which ties the structures together.

**23. How do you handle duplicate keys?**
`insert` returns `false` and changes nothing. The Student ID is also the primary key in SQLite.

### Reservations and rules

**24. How are departure and return independent?**
A reservation owns two `Booking` objects (two `trip_reservations` rows), each with its own trip, status, seat and queue number. Example: departure Confirmed, return Waiting. Cancelling one leg never touches the other.

**25. Can a student book the same trip twice?**
No: `requireNoDuplicate` checks the student's history list, and a partial unique index guarantees it even if the code had a bug.

**26. What if two operations happen at the same time?**
The application has one administrator window and a single connection; every operation is one SQL transaction executed on the UI thread, so operations are serialised. A multi-user version would need a server and row locking.

**27. What happens if the database fails halfway?**
The transaction rolls back and `DataStore.loadAll()` reloads memory from SQLite, so the structures cannot hold a state that the database does not have.

**28. Can I delete a bus/student/trip with reservations?**
No. The managers refuse while active bookings exist; cancelled history of a student is deleted with the student.

### Complexity and design

**29. Time complexity summary?**
Queue O(1) enqueue/dequeue. Stack O(1) push/pop. Array O(1) assign/release/get, O(n) to find the first free seat. BST O(log n) balanced. Linked list O(1) append, O(n) search/delete.

**30. What would you improve with more time?**
AVL tree; calendar dates per trip; student self-service portal; notifications when promoted; incremental (not full) Undo snapshots; role-based admin accounts.

**31. How is the password stored?**
Salted SHA-256 hash in the `admins` table; the plain password is never stored. (For production I would use bcrypt/Argon2.)

**32. How did you design the interface?**
A written design system (`docs/DESIGN_SYSTEM.md`): one accent colour, white cards with a 1 px border, a fixed sidebar, status badges, a departure-board style for times, and a bus-shaped seat map where reserved seats differ by fill and contrast, not only colour.
