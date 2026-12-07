package edu.busreservation.datastructures;

/**
 * A Binary Search Tree built by hand, mapping a unique key to a value.
 * <p>
 * Role in the application: indexes students (by Student ID) and reservations,
 * trips, buses and governorates (by numeric ID). Searching by ID is O(log n) on a
 * reasonably balanced tree instead of scanning every record.
 * <p>
 * insert / search / delete: O(h) where h is the height of the tree (O(log n) when
 * balanced, O(n) in the worst case of sorted insertions). Because of that, the
 * DataStore bulk-loads sorted data starting from the middle element so that the
 * tree starts balanced.
 * <p>
 * All operations are iterative (no recursion) so a deep tree can never overflow
 * the call stack.
 *
 * @param <K> key type (must be comparable)
 * @param <V> value type
 */
public class MyBST<K extends Comparable<K>, V> {

    private static class Node<K, V> {
        private K key;
        private V value;
        private Node<K, V> left;
        private Node<K, V> right;

        private Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private Node<K, V> root;
    private int size;
    private int lastComparisons;

    /**
     * Inserts a key/value pair. Returns false (and changes nothing) when the key
     * already exists, which is how duplicate IDs are rejected. O(h).
     */
    public boolean insert(K key, V value) {
        if (key == null) {
            throw new IllegalArgumentException("BST does not accept a null key");
        }
        if (root == null) {
            root = new Node<>(key, value);
            size++;
            return true;
        }
        Node<K, V> current = root;
        while (true) {
            int cmp = key.compareTo(current.key);
            if (cmp == 0) {
                return false;
            }
            if (cmp < 0) {
                if (current.left == null) {
                    current.left = new Node<>(key, value);
                    size++;
                    return true;
                }
                current = current.left;
            } else {
                if (current.right == null) {
                    current.right = new Node<>(key, value);
                    size++;
                    return true;
                }
                current = current.right;
            }
        }
    }

    /** Finds the value stored under a key, or null. Remembers how many comparisons it needed. O(h). */
    public V search(K key) {
        lastComparisons = 0;
        if (key == null) {
            return null;
        }
        Node<K, V> current = root;
        while (current != null) {
            lastComparisons++;
            int cmp = key.compareTo(current.key);
            if (cmp == 0) {
                return current.value;
            }
            current = cmp < 0 ? current.left : current.right;
        }
        return null;
    }

    public boolean contains(K key) {
        return search(key) != null;
    }

    /**
     * Deletes a key. Handles the three classic cases: leaf, one child, two children
     * (the node is replaced by its in-order successor, the smallest key of the right
     * subtree). Returns false when the key is not present. O(h).
     */
    public boolean delete(K key) {
        Node<K, V> parent = null;
        Node<K, V> current = root;
        while (current != null) {
            int cmp = key.compareTo(current.key);
            if (cmp == 0) {
                break;
            }
            parent = current;
            current = cmp < 0 ? current.left : current.right;
        }
        if (current == null) {
            return false;
        }

        if (current.left != null && current.right != null) {
            // Two children: copy the in-order successor here, then remove the successor node.
            Node<K, V> successorParent = current;
            Node<K, V> successor = current.right;
            while (successor.left != null) {
                successorParent = successor;
                successor = successor.left;
            }
            current.key = successor.key;
            current.value = successor.value;
            parent = successorParent;
            current = successor;
        }

        // Now current has at most one child.
        Node<K, V> child = current.left != null ? current.left : current.right;
        if (parent == null) {
            root = child;
        } else if (parent.left == current) {
            parent.left = child;
        } else {
            parent.right = child;
        }
        size--;
        return true;
    }

    /**
     * In-order traversal (left, node, right) which visits keys in ascending order.
     * Implemented with the hand-made MyStack instead of recursion. The result is a
     * MyLinkedList of the values. O(n).
     */
    public MyLinkedList<V> inorderTraversal() {
        MyLinkedList<V> result = new MyLinkedList<>();
        MyStack<Node<K, V>> pending = new MyStack<>();
        Node<K, V> current = root;
        while (current != null || !pending.isEmpty()) {
            while (current != null) {
                pending.push(current);
                current = current.left;
            }
            current = pending.pop();
            result.insert(current.value);
            current = current.right;
        }
        return result;
    }

    /** Keys in ascending order (same traversal as inorderTraversal). O(n). */
    public MyLinkedList<K> inorderKeys() {
        MyLinkedList<K> result = new MyLinkedList<>();
        MyStack<Node<K, V>> pending = new MyStack<>();
        Node<K, V> current = root;
        while (current != null || !pending.isEmpty()) {
            while (current != null) {
                pending.push(current);
                current = current.left;
            }
            current = pending.pop();
            result.insert(current.key);
            current = current.right;
        }
        return result;
    }

    /** Number of levels in the tree (0 for an empty tree). O(n). */
    public int height() {
        if (root == null) {
            return 0;
        }
        int levels = 0;
        MyQueue<Node<K, V>> level = new MyQueue<>();
        level.enqueue(root);
        while (!level.isEmpty()) {
            levels++;
            int count = level.size();
            for (int i = 0; i < count; i++) {
                Node<K, V> n = level.dequeue();
                if (n.left != null) {
                    level.enqueue(n.left);
                }
                if (n.right != null) {
                    level.enqueue(n.right);
                }
            }
        }
        return levels;
    }

    /** How many nodes the most recent search() visited. */
    public int getLastComparisons() {
        return lastComparisons;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        root = null;
        size = 0;
        lastComparisons = 0;
    }
}
