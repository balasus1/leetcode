package interview_prep_mastery._03_linked_lists;

import java.util.*;

/**
 * ============================================================================
 * MODULE 03: LINKED LISTS - DOUBLY LINKED LIST & PALINDROME (CHALLENGE 11)
 * ============================================================================
 */
public class DoublyLinkedListChallenges {

    // Doubly Linked List Node Definition
    public static class DoublyNode {
        public int data;
        public DoublyNode prev;
        public DoublyNode next;

        public DoublyNode(int data) {
            this.data = data;
            this.prev = null;
            this.next = null;
        }
    }

    public static class DoublyLinkedList {
        public DoublyNode head;
        public DoublyNode tail;
        public int size;

        public DoublyLinkedList() {
            this.head = null;
            this.tail = null;
            this.size = 0;
        }

        /**
         * Approach:
         * - Link newNode before head and update head (and tail if list was empty).
         *
         * Time Complexity: O(1)
         * Space Complexity: O(1)
         */
        public void insertAtHead(int data) {
            // Step 1: Allocate new node
            DoublyNode newNode = new DoublyNode(data);
            // Step 2: Handle empty list vs non-empty list pointer updates
            if (head == null) {
                head = tail = newNode;
            } else {
                newNode.next = head;
                head.prev = newNode;
                head = newNode;
            }
            // Step 3: Increment size
            size++;
        }

        /**
         * Approach:
         * - Link newNode after tail and update tail (and head if list was empty).
         *
         * Time Complexity: O(1)
         * Space Complexity: O(1)
         */
        public void insertAtTail(int data) {
            // Step 1: Allocate new node
            DoublyNode newNode = new DoublyNode(data);
            // Step 2: Handle empty list vs non-empty tail attachment
            if (tail == null) {
                head = tail = newNode;
            } else {
                tail.next = newNode;
                newNode.prev = tail;
                tail = newNode;
            }
            // Step 3: Increment size
            size++;
        }

        /**
         * Approach:
         * - Find first node matching data, then relink its prev and next neighbors (handling head/tail edges).
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1)
         */
        public boolean deleteByValue(int data) {
            // Step 1: Guard against empty list and search for target node
            if (head == null) return false;
            DoublyNode curr = head;
            while (curr != null && curr.data != data) {
                curr = curr.next;
            }
            if (curr == null) return false; // Not found

            // Step 2: Unlink curr from head, tail, or middle
            if (curr == head) {
                head = head.next;
                if (head != null) head.prev = null;
                else tail = null;
            } else if (curr == tail) {
                tail = tail.prev;
                if (tail != null) tail.next = null;
                else head = null;
            } else {
                curr.prev.next = curr.next;
                curr.next.prev = curr.prev;
            }
            // Step 3: Decrement size and confirm deletion
            size--;
            return true;
        }

        // Challenge 11: Find if Doubly Linked-List is a Palindrome
        /**
         * Probing Questions / Assumptions:
         * - Can we leverage the tail pointer to avoid O(n) extra space?
         * - Yes! Two pointers moving towards the center (head moves forward, tail moves backward).
         *
         * Approach:
         * - Opposite-end two-pointer traversal comparing head-to-center and tail-to-center nodes.
         *
         * Time Complexity: O(n)
         * Space Complexity: O(1) in-place auxiliary
         */
        public boolean isPalindrome() {
            // Step 1: Empty or single-node list is trivially a palindrome
            if (head == null || head == tail) return true;
            DoublyNode left = head;
            DoublyNode right = tail;
            // Step 2: Advance left forward and right backward until they meet or cross
            while (left != null && right != null && left != right && left.prev != right) {
                if (left.data != right.data) {
                    return false;
                }
                left = left.next;
                right = right.prev;
            }
            // Step 3: All mirrored pairs matched
            return true;
        }

        public List<Integer> toForwardList() {
            List<Integer> list = new ArrayList<>();
            DoublyNode curr = head;
            while (curr != null) {
                list.add(curr.data);
                curr = curr.next;
            }
            return list;
        }

        public List<Integer> toBackwardList() {
            List<Integer> list = new ArrayList<>();
            DoublyNode curr = tail;
            while (curr != null) {
                list.add(curr.data);
                curr = curr.prev;
            }
            return list;
        }
    }

    // ------------------------------------------------------------------------
    // Test Suite for Doubly Linked List Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING DOUBLY LINKED LIST TEST SUITE ");
        System.out.println("=================================================");

        DoublyLinkedList dll = new DoublyLinkedList();
        dll.insertAtTail(1);
        dll.insertAtTail(2);
        dll.insertAtTail(3);
        dll.insertAtTail(2);
        dll.insertAtTail(1);

        assert dll.toForwardList().equals(Arrays.asList(1, 2, 3, 2, 1));
        assert dll.toBackwardList().equals(Arrays.asList(1, 2, 3, 2, 1));

        // Challenge 11: Palindrome Check
        assert dll.isPalindrome() : "Expected odd-length palindrome to be true";

        dll.insertAtTail(9);
        assert !dll.isPalindrome() : "Expected non-palindrome to be false";

        dll.deleteByValue(9);
        assert dll.isPalindrome();

        // Even length palindrome test
        DoublyLinkedList evenDll = new DoublyLinkedList();
        evenDll.insertAtTail(10);
        evenDll.insertAtTail(20);
        evenDll.insertAtTail(20);
        evenDll.insertAtTail(10);
        assert evenDll.isPalindrome() : "Expected even-length palindrome to be true";

        System.out.println(" DOUBLY LINKED LIST & PALINDROME CHALLENGE 11 PASSED!");
        System.out.println("=================================================");
    }
}
