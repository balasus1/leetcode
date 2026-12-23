package interview_prep_mastery._03_linked_lists;

import java.util.*;

/**
 * ============================================================================
 * MODULE 03: LINKED LISTS - SINGLY LINKED LIST CHALLENGES (1 to 10)
 * ============================================================================
 */
public class SinglyLinkedListChallenges {

    // Node Definition
    public static class Node {
        public int data;
        public Node next;

        public Node(int data) {
            this.data = data;
            this.next = null;
        }
    }

    public static class SinglyLinkedList {
        public Node head;

        public SinglyLinkedList() {
            this.head = null;
        }

        // Challenge 1: Insertion at End
        /**
         * Probing Questions / Assumptions:
         * - What if list is empty? (New node becomes head)
         *
         * Approach:
         * - Traverse to the tail node (where curr.next == null) and attach the new node.
         *
         * Time Complexity: O(n) without tail pointer, O(1) with tail pointer
         * Space Complexity: O(1)
         */
        public void insertAtEnd(int value) {
            // Step 1: Allocate new node and handle empty-list case
            Node newNode = new Node(value);
            if (head == null) {
                head = newNode;
                return;
            }
            // Step 2: Walk to the last node
            Node curr = head;
            while (curr.next != null) {
                curr = curr.next;
            }
            // Step 3: Link last node to newNode
            curr.next = newNode;
        }

        /**
         * Approach:
         * - Point newNode.next to current head and update head reference.
         *
         * Time Complexity: O(1)
         * Space Complexity: O(1)
         */
        public void insertAtHead(int value) {
            // Step 1: Create new node pointing to existing head
            Node newNode = new Node(value);
            newNode.next = head;
            // Step 2: Reassign head to newNode
            head = newNode;
        }

        // Challenge 2: Search in Singly Linked List
        /**
         * Approach:
         * - Linear traversal from head comparing each node's data against target value.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public boolean searchNode(int value) {
            // Step 1: Start from head and scan nodes sequentially
            Node curr = head;
            while (curr != null) {
                // Step 2: Return true immediately upon match
                if (curr.data == value) return true;
                curr = curr.next;
            }
            // Step 3: Value not found
            return false;
        }

        // Challenge 3: Deletion by Value
        /**
         * Probing Questions / Assumptions:
         * - What if head contains the target value? (Update head to head.next)
         * - What if value does not exist? (No-op, return false)
         *
         * Approach:
         * - Track prev and curr pointers to bypass the first matching node.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public boolean deleteByValue(int value) {
            // Step 1: Handle empty list and head-match edge case
            if (head == null) return false;
            if (head.data == value) {
                head = head.next;
                return true;
            }
            // Step 2: Traverse with prev/curr to locate target node
            Node prev = head;
            Node curr = head.next;
            while (curr != null) {
                // Step 3: Unlink curr by routing prev.next past it
                if (curr.data == value) {
                    prev.next = curr.next;
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            return false;
        }

        // Challenge 4: Find Length of Linked List
        /**
         * Approach:
         * - Iterative traversal counting nodes until null.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1) iterative
         */
        public int length() {
            // Step 1: Initialize counter and walk from head to null
            int count = 0;
            Node curr = head;
            while (curr != null) {
                count++;
                curr = curr.next;
            }
            // Step 2: Return total node count
            return count;
        }

        // Challenge 5: Reverse a Linked List (In-Place)
        /**
         * Approach:
         * - 3-pointer iterative reversal (prev, curr, nextNode) flipping next links in-place.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public void reverse() {
            // Step 1: Initialize prev = null and curr = head
            Node prev = null;
            Node curr = head;
            // Step 2: Save nextNode, reverse curr.next to prev, and advance both pointers
            while (curr != null) {
                Node nextNode = curr.next;
                curr.next = prev;
                prev = curr;
                curr = nextNode;
            }
            // Step 3: Update head to the new front (prev)
            head = prev;
        }

        // Challenge 6: Detect Loop in a Linked List (Floyd's Cycle Algorithm)
        /**
         * Approach:
         * - Floyd's Tortoise and Hare: slow moves 1 step, fast moves 2 steps; they meet iff a cycle exists.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public boolean detectLoop() {
            // Step 1: Start both slow and fast pointers at head
            Node slow = head;
            Node fast = head;
            // Step 2: Advance slow by 1 and fast by 2; meeting implies a cycle
            while (fast != null && fast.next != null) {
                slow = slow.next;
                fast = fast.next.next;
                if (slow == fast) return true;
            }
            // Step 3: Fast reached null, so list is acyclic
            return false;
        }

        // Challenge 7: Find Middle Node of a Linked List
        /**
         * Approach:
         * - Fast & slow pointers: when fast reaches the end, slow is at the middle node.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public Node findMiddle() {
            // Step 1: Guard against empty list
            if (head == null) return null;
            Node slow = head;
            Node fast = head;
            // Step 2: Move slow 1 step and fast 2 steps until fast reaches tail/null
            while (fast != null && fast.next != null) {
                slow = slow.next;
                fast = fast.next.next;
            }
            // Step 3: Slow points to the middle node
            return slow;
        }

        // Challenge 8: Remove Duplicates from a Linked List
        /**
         * Approach:
         * - HashSet tracking seen values in an unsorted list, unlinking duplicate nodes in-place.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(n)
         */
        public void removeDuplicates() {
            // Step 1: Guard against empty list and initialize seen set
            if (head == null) return;
            Set<Integer> seen = new HashSet<>();
            Node curr = head;
            Node prev = null;
            // Step 2: Unlink node if already seen; otherwise record it and advance prev
            while (curr != null) {
                if (seen.contains(curr.data)) {
                    prev.next = curr.next;
                } else {
                    seen.add(curr.data);
                    prev = curr;
                }
                curr = curr.next;
            }
        }

        // Challenge 10: Return the Nth Node from End
        /**
         * Approach:
         * - Two pointers separated by an N-node gap; when fast hits null, slow is at Nth from end.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public Node getNthFromEnd(int n) {
            // Step 1: Validate inputs
            if (head == null || n <= 0) return null;
            Node fast = head;
            // Step 2: Advance fast n steps ahead
            for (int i = 0; i < n; i++) {
                if (fast == null) return null; // n is larger than list length
                fast = fast.next;
            }
            // Step 3: Move slow and fast in lockstep until fast reaches null
            Node slow = head;
            while (fast != null) {
                slow = slow.next;
                fast = fast.next;
            }
            return slow;
        }

        // Helper: Convert to List for easy assertion
        public List<Integer> toList() {
            List<Integer> list = new ArrayList<>();
            Node curr = head;
            while (curr != null) {
                list.add(curr.data);
                curr = curr.next;
            }
            return list;
        }
    }

    // Challenge 9: Union and Intersection of Two Linked Lists
    /**
     * Approach:
     * - Collect unique elements from both lists in a LinkedHashSet to preserve order, then build result list.
     *
     * Time Complexity: O(n + m)
     * Space Complexity: O(n + m)
     */
    public static SinglyLinkedList union(SinglyLinkedList list1, SinglyLinkedList list2) {
        SinglyLinkedList result = new SinglyLinkedList();
        Set<Integer> set = new LinkedHashSet<>();
        // Step 1: Add all nodes from list1
        Node curr = (list1 != null) ? list1.head : null;
        while (curr != null) {
            set.add(curr.data);
            curr = curr.next;
        }
        // Step 2: Add all nodes from list2
        curr = (list2 != null) ? list2.head : null;
        while (curr != null) {
            set.add(curr.data);
            curr = curr.next;
        }
        // Step 3: Materialize deduplicated union into result list
        for (int val : set) {
            result.insertAtEnd(val);
        }
        return result;
    }

    /**
     * Approach:
     * - Store list1 elements in a HashSet, then scan list2 to collect common elements without duplicates.
     *
     * Time Complexity: O(n + m)
     * Space Complexity: O(n + m)
     */
    public static SinglyLinkedList intersection(SinglyLinkedList list1, SinglyLinkedList list2) {
        SinglyLinkedList result = new SinglyLinkedList();
        if (list1 == null || list2 == null) return result;
        // Step 1: Index all values from list1 in a HashSet
        Set<Integer> set1 = new HashSet<>();
        Node curr = list1.head;
        while (curr != null) {
            set1.add(curr.data);
            curr = curr.next;
        }
        // Step 2: Scan list2 and record values present in set1
        Set<Integer> intersectSet = new LinkedHashSet<>();
        curr = list2.head;
        while (curr != null) {
            if (set1.contains(curr.data)) {
                intersectSet.add(curr.data);
            }
            curr = curr.next;
        }
        // Step 3: Build intersection list from intersectSet
        for (int val : intersectSet) {
            result.insertAtEnd(val);
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Test Suite for Singly Linked List Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING SINGLY LINKED LIST TEST SUITE ");
        System.out.println("=================================================");

        SinglyLinkedList list = new SinglyLinkedList();
        list.insertAtEnd(10);
        list.insertAtEnd(20);
        list.insertAtEnd(30);
        list.insertAtHead(5);

        // Verify structure: 5 -> 10 -> 20 -> 30
        assert list.toList().equals(Arrays.asList(5, 10, 20, 30));
        assert list.length() == 4;
        assert list.searchNode(20);
        assert !list.searchNode(99);

        // Delete node
        list.deleteByValue(10);
        assert list.toList().equals(Arrays.asList(5, 20, 30));

        // Middle node
        assert list.findMiddle().data == 20;

        // Reverse
        list.reverse();
        assert list.toList().equals(Arrays.asList(30, 20, 5));

        // Nth from end
        assert list.getNthFromEnd(2).data == 20;

        // Duplicates
        list.insertAtEnd(20);
        list.insertAtEnd(5);
        list.removeDuplicates();
        assert list.toList().equals(Arrays.asList(30, 20, 5));

        // Union & Intersection
        SinglyLinkedList l1 = new SinglyLinkedList();
        l1.insertAtEnd(15); l1.insertAtEnd(22); l1.insertAtEnd(8);
        SinglyLinkedList l2 = new SinglyLinkedList();
        l2.insertAtEnd(7); l2.insertAtEnd(14); l2.insertAtEnd(22);

        SinglyLinkedList unionList = union(l1, l2);
        assert unionList.toList().equals(Arrays.asList(15, 22, 8, 7, 14));

        SinglyLinkedList interList = intersection(l1, l2);
        assert interList.toList().equals(Collections.singletonList(22));

        // Loop detection
        assert !list.detectLoop();
        // Create intentional cycle
        list.head.next.next.next = list.head; // 30 -> 20 -> 5 -> 30
        assert list.detectLoop();

        System.out.println(" SINGLY LINKED LIST CHALLENGES 1-10 ALL PASSED!");
        System.out.println("=================================================");
    }
}
