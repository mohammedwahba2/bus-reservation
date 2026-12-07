package edu.busreservation.datastructures;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A LIFO stack built by hand on top of linked nodes.
 * <p>
 * Role in the application: the Undo feature. Every reservation operation pushes a
 * snapshot record; Undo pops the newest one and restores it.
 * <p>
 * push / pop / peek / isEmpty are all O(1).
 *
 * @param <T> element type
 */
public class MyStack<T> implements Iterable<T> {

    private static class Node<T> {
        private final T data;
        private final Node<T> below;

        private Node(T data, Node<T> below) {
            this.data = data;
            this.below = below;
        }
    }

    private Node<T> top;
    private int size;

    /** Places an item on top. O(1). */
    public void push(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Stack does not accept null");
        }
        top = new Node<>(item, top);
        size++;
    }

    /** Removes and returns the top item, or null when empty. O(1). */
    public T pop() {
        if (top == null) {
            return null;
        }
        T value = top.data;
        top = top.below;
        size--;
        return value;
    }

    /** Returns the top item without removing it, or null when empty. O(1). */
    public T peek() {
        return top == null ? null : top.data;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void clear() {
        top = null;
        size = 0;
    }

    /** Text picture from the top downwards, e.g. "TOP | C | B | A |". O(n). */
    public String display() {
        if (top == null) {
            return "TOP | [empty] |";
        }
        StringBuilder sb = new StringBuilder("TOP |");
        for (Node<T> n = top; n != null; n = n.below) {
            sb.append(' ').append(n.data).append(" |");
        }
        return sb.toString();
    }

    /** Iterates from the top of the stack downwards. */
    @Override
    public Iterator<T> iterator() {
        return new Iterator<>() {
            private Node<T> current = top;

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
                current = current.below;
                return value;
            }
        };
    }
}
