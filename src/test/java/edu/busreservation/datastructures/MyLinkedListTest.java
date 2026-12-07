package edu.busreservation.datastructures;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyLinkedListTest {

    private MyLinkedList<String> listOf(String... items) {
        MyLinkedList<String> list = new MyLinkedList<>();
        for (String item : items) {
            list.insert(item);
        }
        return list;
    }

    @Test
    void insertAppendsAtTheEnd() {
        MyLinkedList<String> list = listOf("a", "b", "c");
        assertEquals(List.of("a", "b", "c"), list.toList());
        assertEquals(3, list.size());
    }

    @Test
    void insertFirstAddsAtTheFront() {
        MyLinkedList<String> list = listOf("b");
        list.insertFirst("a");
        assertEquals(List.of("a", "b"), list.toList());
    }

    @Test
    void deleteWorksForHeadMiddleAndTail() {
        MyLinkedList<String> list = listOf("a", "b", "c", "d");
        assertTrue(list.delete("a"));
        assertTrue(list.delete("c"));
        assertTrue(list.delete("d"));
        assertFalse(list.delete("zzz"));
        assertEquals(List.of("b"), list.toList());
        list.insert("e"); // the tail pointer must still be valid
        assertEquals(List.of("b", "e"), list.toList());
    }

    @Test
    void searchFindsTheFirstMatch() {
        MyLinkedList<String> list = listOf("apple", "banana", "avocado");
        assertEquals("apple", list.search(s -> s.startsWith("a")));
        assertNull(list.search(s -> s.startsWith("z")));
        assertTrue(list.contains("banana"));
    }

    @Test
    void getReturnsTheItemAtAnIndex() {
        MyLinkedList<String> list = listOf("a", "b", "c");
        assertEquals("c", list.get(2));
        assertThrows(IndexOutOfBoundsException.class, () -> list.get(3));
    }

    @Test
    void displayShowsTheChain() {
        assertEquals("HEAD -> null", new MyLinkedList<String>().display());
        assertEquals("HEAD -> a -> b -> null", listOf("a", "b").display());
    }
}
