package edu.busreservation.datastructures;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyStackTest {

    @Test
    void servesItemsInLastInFirstOutOrder() {
        MyStack<String> stack = new MyStack<>();
        stack.push("a");
        stack.push("b");
        stack.push("c");

        assertEquals("c", stack.pop());
        assertEquals("b", stack.pop());
        assertEquals("a", stack.pop());
        assertTrue(stack.isEmpty());
    }

    @Test
    void peekShowsTheTopWithoutRemovingIt() {
        MyStack<Integer> stack = new MyStack<>();
        stack.push(1);
        stack.push(2);
        assertEquals(2, stack.peek());
        assertEquals(2, stack.size());
    }

    @Test
    void emptyStackReturnsNull() {
        MyStack<String> stack = new MyStack<>();
        assertNull(stack.pop());
        assertNull(stack.peek());
    }

    @Test
    void displayStartsFromTheTop() {
        MyStack<String> stack = new MyStack<>();
        assertEquals("TOP | [empty] |", stack.display());
        stack.push("a");
        stack.push("b");
        assertEquals("TOP | b | a |", stack.display());
    }

    @Test
    void clearEmptiesTheStack() {
        MyStack<String> stack = new MyStack<>();
        stack.push("a");
        stack.clear();
        assertTrue(stack.isEmpty());
        assertEquals(0, stack.size());
    }
}
