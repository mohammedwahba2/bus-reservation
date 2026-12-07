package edu.busreservation.datastructures;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyBSTTest {

    private MyBST<Integer, String> sample() {
        MyBST<Integer, String> tree = new MyBST<>();
        int[] keys = {50, 30, 70, 20, 40, 60, 80};
        for (int key : keys) {
            tree.insert(key, "v" + key);
        }
        return tree;
    }

    @Test
    void searchFindsInsertedKeys() {
        MyBST<Integer, String> tree = sample();
        assertEquals("v40", tree.search(40));
        assertNull(tree.search(99));
        assertEquals(7, tree.size());
    }

    @Test
    void duplicateKeysAreRejected() {
        MyBST<Integer, String> tree = sample();
        assertFalse(tree.insert(50, "again"));
        assertEquals("v50", tree.search(50));
        assertEquals(7, tree.size());
    }

    @Test
    void inorderTraversalIsSorted() {
        MyBST<Integer, String> tree = sample();
        assertEquals(List.of("v20", "v30", "v40", "v50", "v60", "v70", "v80"), tree.inorderTraversal().toList());
        assertEquals(List.of(20, 30, 40, 50, 60, 70, 80), tree.inorderKeys().toList());
    }

    @Test
    void deleteALeaf() {
        MyBST<Integer, String> tree = sample();
        assertTrue(tree.delete(20));
        assertNull(tree.search(20));
        assertEquals(List.of(30, 40, 50, 60, 70, 80), tree.inorderKeys().toList());
    }

    @Test
    void deleteANodeWithOneChild() {
        MyBST<Integer, String> tree = sample();
        tree.delete(20); // 30 now only has the right child 40
        assertTrue(tree.delete(30));
        assertEquals(List.of(40, 50, 60, 70, 80), tree.inorderKeys().toList());
        assertEquals("v40", tree.search(40));
    }

    @Test
    void deleteANodeWithTwoChildren() {
        MyBST<Integer, String> tree = sample();
        assertTrue(tree.delete(70));
        assertNull(tree.search(70));
        assertEquals(List.of(20, 30, 40, 50, 60, 80), tree.inorderKeys().toList());
        assertEquals("v80", tree.search(80));
        assertEquals("v60", tree.search(60));
    }

    @Test
    void deleteTheRoot() {
        MyBST<Integer, String> tree = sample();
        assertTrue(tree.delete(50));
        assertEquals(List.of(20, 30, 40, 60, 70, 80), tree.inorderKeys().toList());
        assertEquals(6, tree.size());
    }

    @Test
    void deleteMissingKeyChangesNothing() {
        MyBST<Integer, String> tree = sample();
        assertFalse(tree.delete(1234));
        assertEquals(7, tree.size());
    }

    @Test
    void deletingEverythingLeavesAnEmptyTree() {
        MyBST<Integer, String> tree = sample();
        for (int key : new int[]{50, 20, 80, 30, 70, 40, 60}) {
            assertTrue(tree.delete(key));
        }
        assertTrue(tree.isEmpty());
        assertEquals(0, tree.height());
        assertTrue(tree.inorderTraversal().isEmpty());
    }

    @Test
    void searchCountsComparisons() {
        MyBST<Integer, String> tree = sample();
        tree.search(50);
        assertEquals(1, tree.getLastComparisons());
        tree.search(40);
        assertEquals(3, tree.getLastComparisons());
    }

    @Test
    void worksWithStringKeys() {
        MyBST<String, Integer> tree = new MyBST<>();
        tree.insert("20240102", 2);
        tree.insert("20240101", 1);
        tree.insert("20240103", 3);
        assertEquals(2, tree.search("20240102"));
        assertEquals(List.of(1, 2, 3), tree.inorderTraversal().toList());
    }

    @Test
    void heightOfBalancedAndDegenerateTrees() {
        assertEquals(3, sample().height());
        MyBST<Integer, Integer> chain = new MyBST<>();
        for (int i = 1; i <= 100; i++) {
            chain.insert(i, i);
        }
        assertEquals(100, chain.height());
        assertEquals(100, chain.size());
    }
}
