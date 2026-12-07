package edu.busreservation.datastructures;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyQueueTest {

    @Test
    void servesItemsInFirstInFirstOutOrder() {
        MyQueue<String> queue = new MyQueue<>();
        queue.enqueue("first");
        queue.enqueue("second");
        queue.enqueue("third");

        assertEquals("first", queue.dequeue());
        assertEquals("second", queue.dequeue());
        assertEquals("third", queue.dequeue());
        assertTrue(queue.isEmpty());
    }

    @Test
    void peekDoesNotRemove() {
        MyQueue<Integer> queue = new MyQueue<>();
        queue.enqueue(7);
        assertEquals(7, queue.peek());
        assertEquals(1, queue.size());
    }

    @Test
    void emptyQueueReturnsNull() {
        MyQueue<Integer> queue = new MyQueue<>();
        assertNull(queue.dequeue());
        assertNull(queue.peek());
        assertTrue(queue.isEmpty());
    }

    @Test
    void removingFromTheMiddleKeepsTheOrderOfTheOthers() {
        MyQueue<String> queue = new MyQueue<>();
        queue.enqueue("a");
        queue.enqueue("b");
        queue.enqueue("c");
        queue.enqueue("d");

        assertTrue(queue.remove("b"));
        assertFalse(queue.remove("zzz"));
        assertEquals(3, queue.size());
        assertEquals("a", queue.dequeue());
        assertEquals("c", queue.dequeue());
        assertEquals("d", queue.dequeue());
    }

    @Test
    void removingTheLastItemKeepsTheTailValid() {
        MyQueue<String> queue = new MyQueue<>();
        queue.enqueue("a");
        queue.enqueue("b");
        queue.remove("b");
        queue.enqueue("c");
        assertEquals("a", queue.dequeue());
        assertEquals("c", queue.dequeue());
    }

    @Test
    void positionIsOneBased() {
        MyQueue<String> queue = new MyQueue<>();
        queue.enqueue("a");
        queue.enqueue("b");
        assertEquals(1, queue.positionOf("a"));
        assertEquals(2, queue.positionOf("b"));
        assertEquals(-1, queue.positionOf("x"));
    }

    @Test
    void displayShowsFrontToRear() {
        MyQueue<String> queue = new MyQueue<>();
        assertEquals("FRONT [empty] REAR", queue.display());
        queue.enqueue("a");
        queue.enqueue("b");
        assertEquals("FRONT -> a -> b <- REAR", queue.display());
    }

    @Test
    void rejectsNull() {
        assertThrows(IllegalArgumentException.class, () -> new MyQueue<String>().enqueue(null));
    }
}
