package edu.busreservation.datastructures;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A FIFO queue built by hand on top of a singly linked list of nodes.
 * <p>
 * Role in the application: every trip owns one MyQueue that holds the students
 * waiting for a seat. The student who joined first is always served first.
 * <p>
 * enqueue / dequeue / peek / isEmpty are O(1). remove(item) and positionOf(item)
 * are O(n) because they walk the list; they are only used when a waiting student
 * cancels from the middle of the line.
 *
 * @param <T> element type
 */
public class MyQueue<T> implements Iterable<T> {

    private static class Node<T> {
        private final T data;
        private Node<T> next;

        private Node(T data) {
            this.data = data;
        }
    }

    private Node<T> head; // front of the queue (next to leave)
    private Node<T> tail; // rear of the queue (last to arrive)
    private int size;

    /** Adds an item at the rear. O(1). */
    public void enqueue(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Queue does not accept null");
        }
        Node<T> node = new Node<>(item);
        if (tail == null) {
            head = node;
            tail = node;
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    /** Removes and returns the front item, or null when the queue is empty. O(1). */
    public T dequeue() {
        if (head == null) {
            return null;
        }
        T value = head.data;
        head = head.next;
        if (head == null) {
            tail = null;
        }
        size--;
        return value;
    }

    /** Returns the front item without removing it, or null when empty. O(1). */
    public T peek() {
        return head == null ? null : head.data;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    /**
     * Removes a specific item from anywhere in the queue while keeping the order
     * of everybody else. Used when a waiting student cancels. O(n).
     */
    public boolean remove(T item) {
        Node<T> previous = null;
        Node<T> current = head;
        while (current != null) {
            if (current.data == item || current.data.equals(item)) {
                if (previous == null) {
                    head = current.next;
                } else {
                    previous.next = current.next;
                }
                if (current == tail) {
                    tail = previous;
                }
                size--;
                return true;
            }
            previous = current;
            current = current.next;
        }
        return false;
    }

    /** 1-based position of the item counted from the front, or -1 when absent. O(n). */
    public int positionOf(T item) {
        int position = 1;
        for (Node<T> n = head; n != null; n = n.next, position++) {
            if (n.data == item || n.data.equals(item)) {
                return position;
            }
        }
        return -1;
    }

    public void clear() {
        head = null;
        tail = null;
        size = 0;
    }

    /** Text picture of the queue, e.g. "FRONT -> A -> B -> C <- REAR". O(n). */
    public String display() {
        if (head == null) {
            return "FRONT [empty] REAR";
        }
        StringBuilder sb = new StringBuilder("FRONT");
        for (Node<T> n = head; n != null; n = n.next) {
            sb.append(" -> ").append(n.data);
        }
        return sb.append(" <- REAR").toString();
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<>() {
            private Node<T> current = head;

            @Override
            public boolean hasNext() {
                return current != null;
            }

            @Override
            public T next() {
                if (current == null) {
                    throw new NoSuchElementException();
                }
                T value = current.data;
                current = current.next;
                return value;
            }
        };
    }
}
