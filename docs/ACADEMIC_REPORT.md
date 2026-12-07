# Academic Report - Data Structures and Algorithms in the University Bus Reservation System

## 1. Project summary

The university runs buses with fixed departure and return times for each governorate. Students reserve a seat for a **departure** trip and a **return** trip. Every trip has its own bus and capacity. When a trip is full the student joins that trip's **waiting list**; when a confirmed reservation is cancelled the **first** waiting student receives the released seat automatically. The administrator manages students, governorates, buses, trips, reservations and waiting lists from a JavaFX dashboard.

The goal of the project is to show that the classic data structures are not exercises on paper: each one solves a concrete problem of this system.

| Data structure | Problem it solves here | File |
|---|---|---|
| Queue (FIFO) | Fair waiting list, one per trip | `datastructures/MyQueue.java` |
| Stack (LIFO) | Undo of reservation operations | `datastructures/MyStack.java` |
| Linked list | Reservation history, in-order results | `datastructures/MyLinkedList.java` |
| Array | Seats of a bus, no double booking | `datastructures/SeatArray.java` |
| Binary search tree | Fast search by Student ID / Reservation ID | `datastructures/MyBST.java` |

**No `java.util` collection implements any of them.** `java.util.List/ArrayList` appear only at the boundary with JavaFX tables (UI feeding) and in unit tests, never in the reservation logic.

## 2. Architecture

```
JavaFX screens (gui/)         <- no business logic, only calls services
        |
Services (services/)          ReservationService, WaitingListService, UndoManager, StatsService
        |
Managers (managers/)          StudentManager, TripManager, ... + DataStore (the in-memory structures)
        |
Database (database/)          JDBC + SQLite, transactions
```

**Two copies of the data, kept identical on purpose.**

* **SQLite** is the permanent copy (survives closing the application, enforces keys and unique indexes).
* **The data structures** are the working copy used by all the logic. `DataStore.loadAll()` builds them from SQLite at start-up.

Every reservation operation (`ReservationService.execute`) does the same four steps:

1. capture a snapshot for Undo,
2. change the data structures **and** SQLite inside **one SQL transaction**,
3. push the snapshot on the Undo stack,
4. if anything fails: roll the transaction back and call `DataStore.loadAll()`, so the memory can never disagree with the database.

## 3. Database design

```
governorates(id PK, name UNIQUE)
buses(id PK, bus_number UNIQUE, capacity, status)
students(student_id PK, full_name, phone, governorate_id FK, faculty, department)
trips(id PK, governorate_id FK, bus_id FK, trip_type, trip_time, capacity,
      UNIQUE(governorate_id, trip_type, trip_time),  UNIQUE INDEX (bus_id, trip_time))
reservations(id PK, student_id FK, governorate_id FK, created_at)
trip_reservations(id PK, reservation_id FK ON DELETE CASCADE, student_id FK, trip_id FK,
                  leg, status, seat_no, queue_seq, updated_at)
admins(username PK, full_name, salt, password_hash)
```

`trip_reservations` is the table that makes departure and return independent: a reservation owns **one row per leg**, and each row has its own `status` (CONFIRMED / WAITING / CANCELLED), `seat_no` and `queue_seq` (arrival number in the waiting queue).

Rules enforced by the database itself (the application checks them first to give friendly messages, the database is the safety net):

```sql
CREATE UNIQUE INDEX ux_active_student_trip ON trip_reservations(student_id, trip_id) WHERE status <> 'CANCELLED';
CREATE UNIQUE INDEX ux_trip_seat           ON trip_reservations(trip_id, seat_no)    WHERE status = 'CONFIRMED';
CREATE UNIQUE INDEX ux_leg_per_reservation ON trip_reservations(reservation_id, leg);
```

* A student cannot hold two active bookings on the same trip.
* Two confirmed students can never share a seat on a trip.
* A reservation has at most one departure and one return leg.

Cancelled legs stay in the table as history, so deleting a student or a trip never silently destroys an active reservation: those deletions are refused while active bookings exist.

---

## 4. Queue (FIFO)

### Definition
A queue is a linear collection where items enter at the **rear** and leave from the **front**: *First In, First Out*.

### Why it was selected
Fairness. A waiting list must serve students in the order in which they arrived. A queue gives that guarantee by construction, with no sorting and no comparison of timestamps.

### Role in the application
Every `Trip` owns its own `MyQueue<Booking> waiting`. Trips never share a queue, so a full 6:30 AM bus does not affect the 9:00 AM bus.

### Implementation (`MyQueue.java`)
A singly linked list with a `head` (front) and a `tail` (rear) pointer.

```java
public void enqueue(T item) {
    Node<T> node = new Node<>(item);
    if (tail == null) { head = node; tail = node; }
    else              { tail.next = node; tail = node; }
    size++;
}

public T dequeue() {
    if (head == null) return null;
    T value = head.data;
    head = head.next;
    if (head == null) tail = null;      // the queue became empty
    size--;
    return value;
}
```

### Operations and complexity

| Operation | What it does | Time |
|---|---|---|
| `enqueue(x)` | add at the rear | O(1) |
| `dequeue()` | remove and return the front | O(1) |
| `peek()` | look at the front | O(1) |
| `isEmpty()` / `size()` | state | O(1) |
| `display()` | text picture `FRONT -> a -> b <- REAR` | O(n) |
| `remove(x)` | remove from the middle (a waiting student cancels) | O(n) |
| `positionOf(x)` | 1-based place in line | O(n) |

`remove` and `positionOf` are extra operations beyond the textbook queue. They are needed because a waiting student may cancel from the middle of the line; the others keep their relative order.

### Practical example
Capacity 20. Students 1-20 are **Confirmed**. Student 21 `enqueue`s (position 1), student 22 (position 2). Student 7 cancels → his seat is released → `dequeue()` returns student 21 → student 21 becomes **Confirmed** in **seat 7** and student 22 moves to position 1.

```java
// WaitingListService.promoteNext
Booking next = trip.getWaiting().dequeue();        // FIFO: first in line
trip.getSeats().assign(seatNo, next);              // the seat that was just released
next.setStatus(BookingStatus.CONFIRMED);           // Waiting -> Confirmed
```

On restart the queue is rebuilt by reading the waiting rows ordered by `queue_seq` and calling `enqueue` in that order, so the FIFO order survives closing the application.

---

## 5. Stack (LIFO)

### Definition
A stack is a linear collection where items are added and removed at the **same end** (the top): *Last In, First Out*.

### Why it was selected
Undo means "reverse the most recent thing". The most recent operation must be the first one undone, which is exactly LIFO.

### Role in the application
`UndoManager` holds a `MyStack<UndoRecord>`. Before every reservation operation (add, cancel, cancel one leg, edit) a snapshot record is pushed. The **Undo** button (sidebar, or Ctrl/Cmd+Z) pops the newest record and restores it.

### Implementation (`MyStack.java`)
Linked nodes; each node points to the one below it.

```java
public void push(T item) { top = new Node<>(item, top); size++; }

public T pop() {
    if (top == null) return null;
    T value = top.data;
    top = top.below;
    size--;
    return value;
}
```

### Operations and complexity

| Operation | Time |
|---|---|
| `push`, `pop`, `peek`, `isEmpty`, `size` | O(1) |
| `display()` (`TOP | c | b | a |`) | O(n) |

### Undo really restores the state
Each `UndoRecord` is a *memento*: a copy of every reservation row and every leg row (status, seat, queue arrival number) taken just before the operation. Undo rewrites the reservation tables from that copy inside one transaction and then rebuilds the in-memory structures from SQLite. Therefore:

* a cancelled reservation comes back with its original seat;
* the student who had been promoted goes back to the **same position** in the waiting list;
* a created reservation disappears and its seat is free again;
* an edited reservation returns to its previous trips and seats.

Unit test `undoingACancellationRestoresTheSeatAndTheQueue` proves this on a real database.

### Practical example
1. Add reservation A → `push(A)`. 2. Cancel reservation B → `push(B)`. 3. Edit reservation C → `push(C)`.
Undo pops **C** (the edit is reverted), the next Undo pops **B** (B is back), the next pops **A**.

Structural changes (deleting students, buses, trips, or editing a trip) clear the stack, because older snapshots could reference things that no longer exist.

---

## 6. Linked list

### Definition
A linked list is a chain of nodes; each node stores a value and a reference to the next node. Unlike an array it does not need contiguous memory or a fixed size.

### Why it was selected
Reservation histories grow one entry at a time and are mostly appended and traversed. A linked list appends in O(1) with a tail pointer and never has to resize or shift elements. It also serves as the common "sequence" result type of the other structures (the BST's in-order traversal returns a `MyLinkedList`).

### Role in the application
1. **Per student**: `Student.history` is a `MyLinkedList<Reservation>` with all of that student's reservations, oldest first. Used to search a student's reservations, to check for duplicate bookings and to decide whether a student may be deleted.
2. **Global**: `DataStore.reservationList` holds every reservation in creation order.
3. **Results**: `MyBST.inorderTraversal()` returns the sorted values as a list.

### Implementation (`MyLinkedList.java`)
Singly linked, with `head`, `tail` and `size`.

```java
public void insert(T item) {                 // append, O(1)
    Node<T> node = new Node<>(item);
    if (head == null) { head = node; tail = node; }
    else              { tail.next = node; tail = node; }
    size++;
}

public boolean delete(T item) {              // O(n)
    Node<T> previous = null, current = head;
    while (current != null) {
        if (current.data == item || (current.data != null && current.data.equals(item))) {
            if (previous == null) head = current.next; else previous.next = current.next;
            if (current == tail) tail = previous;
            size--;
            return true;
        }
        previous = current;
        current = current.next;
    }
    return false;
}

public T search(Predicate<T> condition) {    // O(n)
    for (Node<T> n = head; n != null; n = n.next)
        if (condition.test(n.data)) return n.data;
    return null;
}
```

### Operations and complexity

| Operation | Time |
|---|---|
| `insert(x)` (append) / `insertFirst(x)` | O(1) |
| `delete(x)` | O(n) |
| `search(condition)` / `contains(x)` / `get(i)` | O(n) |
| `display()` (`HEAD -> a -> b -> null`) | O(n) |

### Practical example
`ReservationManager.findByStudent("20240101")` first finds the student in the BST (O(log n)), then walks only **that student's** `history` list (a few nodes) instead of scanning every reservation in the system.

---

## 7. Array (seats)

### Definition
An array stores elements in contiguous memory and gives O(1) access by index.

### Why it was selected
A bus has a **fixed number of seats** and each seat has a **number**. Seat number → array index is direct access: checking or taking a seat is O(1), with no searching.

### Role in the application
`Trip.seats` is a `SeatArray<Booking>` sized to the trip's capacity. Cell `i-1` holds the booking sitting in seat `i`, or `null` when the seat is free. The seat map in the GUI draws this array.

### Implementation (`SeatArray.java`)

```java
private final Object[] seats;               // index 0 is seat 1

public void assign(int seatNo, T occupant) {
    check(seatNo);
    if (seats[seatNo - 1] != null)
        throw new IllegalStateException("Seat " + seatNo + " is already taken");
    seats[seatNo - 1] = occupant;
}

public T release(int seatNo) {
    T previous = (T) seats[seatNo - 1];
    seats[seatNo - 1] = null;
    return previous;
}

public int firstFree() {                    // lowest free seat, -1 when full
    for (int i = 0; i < seats.length; i++) if (seats[i] == null) return i + 1;
    return -1;
}
```

### Operations and complexity

| Operation | Time |
|---|---|
| `isFree`, `get`, `assign`, `release` | O(1) |
| `firstFree`, `occupiedCount`, `freeCount`, `highestOccupied` | O(n) |
| `resize` (capacity changes, occupants keep their seat) | O(n) |

### Practical example
Seat 5 is taken by Ahmed. Mona tries to choose seat 5 → `assign(5, mona)` throws → the operation is rejected and the screen says "Seat 5 is not available". The same rule is repeated in SQLite by the `ux_trip_seat` index. When Ahmed cancels, `release(5)` empties the cell and the seat can be given to the first waiting student.

---

## 8. Binary Search Tree (BST)

### Definition
A BST is a binary tree in which, for every node, all keys in the left subtree are smaller and all keys in the right subtree are larger. Searching discards half of the remaining tree at each step.

### Why it was selected
Students and reservations are looked up by a **unique ID** all the time (search boxes, creating a reservation, finding a student's history). A BST finds a key in O(log n) when balanced and, as a bonus, its in-order traversal yields the records **already sorted** by ID.

### Role in the application
`DataStore` keeps five BSTs:

| Tree | Key |
|---|---|
| `students` | Student ID (String) |
| `reservations` | Reservation ID |
| `trips` | Trip ID |
| `buses` | Bus ID |
| `governorates` | Governorate ID |

`insert` returning `false` for an existing key is also what rejects a duplicate id in memory. The Students screen shows how many comparisons the last lookup needed ("Found by ID with the BST in 3 comparison(s)").

The dashboard's "Next departures" also uses a BST: trips are inserted with the key *minute-of-day × 100000 + trip id*, and the in-order traversal returns them sorted by time with no sorting algorithm.

### Implementation (`MyBST.java`)
All operations are **iterative** (no recursion), so even a deep tree cannot overflow the call stack. The in-order traversal uses the hand-made `MyStack` instead of recursion.

```java
public V search(K key) {
    Node<K, V> current = root;
    while (current != null) {
        int cmp = key.compareTo(current.key);
        if (cmp == 0) return current.value;
        current = cmp < 0 ? current.left : current.right;
    }
    return null;
}

public MyLinkedList<V> inorderTraversal() {     // left, node, right
    MyLinkedList<V> result = new MyLinkedList<>();
    MyStack<Node<K, V>> pending = new MyStack<>();
    Node<K, V> current = root;
    while (current != null || !pending.isEmpty()) {
        while (current != null) { pending.push(current); current = current.left; }
        current = pending.pop();
        result.insert(current.value);
        current = current.right;
    }
    return result;
}
```

Deletion handles the three classic cases:

1. **Leaf** - detach it.
2. **One child** - the parent points to that child.
3. **Two children** - copy the **in-order successor** (smallest key of the right subtree) into the node, then remove the successor node (which has at most one child).

### Operations and complexity

| Operation | Balanced | Worst case |
|---|---|---|
| `insert`, `search`, `delete` | O(log n) | O(n) |
| `inorderTraversal` | O(n) | O(n) |
| `height` | O(n) | O(n) |

### Keeping it balanced
A plain BST degrades to a linked list if keys arrive sorted (ids are usually increasing!). `DataStore.loadAll()` therefore inserts the sorted database rows **starting from the middle element, then the middle of each half** (`bulkInsert` / `insertRange`), which builds a balanced tree. Unit test `heightOfBalancedAndDegenerateTrees` shows both cases (height 3 for 7 nodes, height 100 for 100 sorted inserts). The honest limit: ids created one by one while the app runs are inserted normally, so a very long session could skew the tree; a self-balancing AVL/red-black tree would remove that, and is noted as future work.

### Practical example
Search student `20240105`: the root is `20240108`; `…05 < …08` → go left; the node there is `20240104`; `…05 > …04` → go right; found. Three comparisons instead of scanning 36 records.

---

## 9. Algorithms

### 9.1 Create a reservation (`ReservationService.createReservation`)

```
validate student, governorate, at least one trip, trips match the governorate and direction,
        return later than departure, bus available, no duplicate booking          (no changes yet)
snapshot -> push on the Undo stack (only if the operation succeeds)
BEGIN TRANSACTION
    insert reservation row; register it in the BST, the global list, the student's list
    for each requested leg:
        if the trip has a free seat:   assign it in the SeatArray (chosen seat, or firstFree)  -> CONFIRMED
        else:                          enqueue in the trip's MyQueue                             -> WAITING
        insert the leg row
COMMIT      (any failure: ROLLBACK + reload the memory from SQLite)
```

Each leg is evaluated against its **own** trip, so one leg can be Confirmed while the other is Waiting.

### 9.2 Cancel a leg and promote (`cancelLegInternal`)

```
if leg is CONFIRMED:
    seat = leg.seat;  SeatArray.release(seat);  leg -> CANCELLED
    next = MyQueue.dequeue()            // first in line
    if next != null:  SeatArray.assign(seat, next);  next -> CONFIRMED (same seat)
else if leg is WAITING:
    MyQueue.remove(leg);  leg -> CANCELLED
```
Time: O(1) for the promotion (+ O(n) when a waiting student leaves from the middle).

### 9.3 Undo (`ReservationService.undoLast`)

```
record = Stack.pop()
BEGIN; DELETE all legs and reservations; INSERT the rows stored in record; COMMIT
DataStore.loadAll()        // rebuild BSTs, lists, SeatArrays and queues from SQLite
```
Time: O(R) where R is the number of reservations (every snapshot copies them). Fine for a university-sized data set; the trade-off is simplicity and certainty (the restore cannot be "almost right").

### 9.4 Edit a reservation
For each leg compare the wanted trip with the current one: *removed* → cancel (promote); *different trip* → cancel on the old trip (promote) then book on the new trip (seat or queue); *same trip, different seat* → release the old seat, assign the new one.

### 9.5 Capacity change
When the administrator increases a trip's capacity, `promoteWhileSeatsAvailable` dequeues waiting students into the new seats until the seats or the queue run out.

---

## 10. Validation and business rules

| Rule | Where it is enforced |
|---|---|
| Student ID unique, 6-12 digits | `ValidationUtils`, BST `insert`, `students.student_id` primary key |
| Required fields not empty | `ValidationUtils.requireText` |
| Same trip twice | `ReservationService.requireNoDuplicate` + partial unique index |
| Seat taken once | `SeatArray.assign` + `ux_trip_seat` |
| Capacity never exceeded | `SeatArray` size = trip capacity; promotion only into free seats |
| Trip seats ≤ bus capacity | `TripManager.validate`, `BusManager.update` |
| One bus, one trip at a time | `TripManager.validate` + `ux_trips_bus_time` |
| Return later than departure | `ReservationService.requireReturnAfterDeparture` |
| FIFO waiting list | `MyQueue` |
| Release seat on cancel, promote first waiting | `cancelLegInternal` |
| Departure and return independent | one `Booking` (one row) per leg |
| No destroying active data | deletes of students / buses / trips / governorates refused while referenced |
| Consistency under failure | one transaction per operation + reload on error |

## 11. Testing

`mvn test` runs 70+ JUnit 5 tests:

* **Data structures** (`MyQueueTest`, `MyStackTest`, `MyLinkedListTest`, `MyBSTTest`, `SeatArrayTest`): every operation, empty cases, deleting head / middle / tail, the three BST deletion cases, comparison counting, balanced vs degenerate height.
* **Reservation rules** (`ReservationServiceTest`) against a real in-memory SQLite database: capacity then waiting, FIFO promotion into the released seat, middle-of-queue cancellation, independent queues per trip, independent legs, duplicates, seat conflicts, return-after-departure, maintenance, rollback on failure, Undo of cancel / create / edit, edit moves a leg and promotes, state surviving a reload, referential integrity, trip growth promotes waiting students.

## 12. Conclusion

Each data structure was chosen because the problem needs its exact property: **queue** for fairness, **stack** for reversal, **array** for direct seat access and no double booking, **BST** for fast lookup by ID, **linked list** for growing histories. They are not decoration: removing any of them would remove a feature of the application.
