package edu.busreservation.services;

import edu.busreservation.datastructures.MyStack;

/**
 * Holds the Undo history in a hand-made stack (LIFO): the last operation done is
 * the first one undone.
 */
public class UndoManager {

    private final MyStack<UndoRecord> stack = new MyStack<>();

    public void push(UndoRecord record) {
        stack.push(record);
    }

    public UndoRecord pop() {
        return stack.pop();
    }

    public UndoRecord peek() {
        return stack.peek();
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    public int size() {
        return stack.size();
    }

    /** Forgets the history. Called when students, buses or trips change in a way old snapshots cannot follow. */
    public void clear() {
        stack.clear();
    }

    public String display() {
        return stack.display();
    }
}
