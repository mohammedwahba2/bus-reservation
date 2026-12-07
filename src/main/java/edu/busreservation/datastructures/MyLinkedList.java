package edu.busreservation.datastructures;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

/**
 * A singly linked list with a tail pointer, built by hand.
 * <p>
 * Role in the application: every student owns a MyLinkedList with the history of
 * their reservations, and the DataStore keeps one global list with every
 * reservation in the order it was created. The BST in-order traversal also
 * returns its result as a MyLinkedList.
 * <p>
 * insert (append) O(1), insertFirst O(1), delete O(n), search O(n), display O(n).
 *
 * @param <T> element type
 */
public class MyLinkedList<T> implements Iterable<T> {

    private static class Node<T> {
        private final T data;
        private Node<T> next;

        private Node(T data) {
            this.data = data;
        }
    }

    private Node<T> head;
    private Node<T> tail;
    private int size;

    /** Appends an item at the end. O(1). */
    public void insert(T item) {
        Node<T> node = new Node<>(item);
        if (head == null) {
            head = node;
            tail = node;
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    /** Adds an item at the front. O(1). */
    public void insertFirst(T item) {
        Node<T> node = new Node<>(item);
        node.next = head;
        head = node;
        if (tail == null) {
            tail = node;
        }
        size++;
    }

    /** Deletes the first node that equals the item. Returns true when something was removed. O(n). */
    public boolean delete(T item) {
        Node<T> previous = null;
        Node<T> current = head;
        while (current != null) {
            if (current.data == item || (current.data != null && current.data.equals(item))) {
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

    /** Returns the first item that satisfies the condition, or null. O(n). */
    public T search(Predicate<T> condition) {
        for (Node<T> n = head; n != null; n = n.next) {
            if (condition.test(n.data)) {
                return n.data;
            }
        }
        return null;
    }

    public boolean contains(T item) {
        return search(x -> x == item || (x != null && x.equals(item))) != null;
    }

    /** Returns the item at a 0-based index. O(n). */
    public T get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + ", size " + size);
        }
        Node<T> n = head;
        for (int i = 0; i < index; i++) {
            n = n.next;
        }
        return n.data;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void clear() {
        head = null;
        tail = null;
        size = 0;
    }

    /** Text picture of the list, e.g. "HEAD -> A -> B -> null". O(n). */
    public String display() {
        StringBuilder sb = new StringBuilder("HEAD");
        for (Node<T> n = head; n != null; n = n.next) {
            sb.append(" -> ").append(n.data);
        }
        return sb.append(" -> null").toString();
    }

    /** Copies the items into a java.util.List. Only meant for feeding JavaFX tables. O(n). */
    public List<T> toList() {
        List<T> copy = new ArrayList<>(size);
        for (Node<T> n = head; n != null; n = n.next) {
            copy.add(n.data);
        }
        return copy;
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
