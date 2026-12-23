package interview_prep_mastery._09_hash_tables;

import java.util.*;

/**
 * ============================================================================
 * MODULE 09: HASH TABLES - CHALLENGES 1 TO 10
 * ============================================================================
 */
public class HashTableChallenges {

    // ------------------------------------------------------------------------
    // Challenge 1: Find whether an array is a subset of another array
    // ------------------------------------------------------------------------
    /**
     * Checks whether all elements of arr2 are present in arr1.
     *
     * <p>Approach: Insert all elements of arr1 into a HashSet for O(1) average
     * membership lookups, then verify every element of arr2 exists in the set.
     *
     * <p>Time Complexity: O(n + m) where n = arr1.length, m = arr2.length
     * <p>Space Complexity: O(n) for storing arr1 elements in the HashSet
     */
    public static boolean isSubset(int[] arr1, int[] arr2) {
        // Step 1: Handle base cases where arr2 is empty or arr1 is null
        if (arr2 == null || arr2.length == 0) return true;
        if (arr1 == null) return false;
        // Step 2: Populate HashSet with all elements from arr1
        Set<Integer> set = new HashSet<>();
        for (int x : arr1) set.add(x);
        // Step 3: Verify each element in arr2 exists in the HashSet
        for (int x : arr2) {
            if (!set.contains(x)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------------
    // Challenge 2: Check if the given arrays are disjoint
    // ------------------------------------------------------------------------
    /**
     * Checks whether two arrays share zero common elements.
     *
     * <p>Approach: Store all elements of arr1 in a HashSet, then scan arr2
     * and return false immediately if any element is already in the set.
     *
     * <p>Time Complexity: O(n + m) where n = arr1.length, m = arr2.length
     * <p>Space Complexity: O(n) for the HashSet of arr1 elements
     */
    public static boolean isDisjoint(int[] arr1, int[] arr2) {
        // Step 1: Null arrays have no common elements
        if (arr1 == null || arr2 == null) return true;
        // Step 2: Insert all elements of arr1 into a HashSet
        Set<Integer> set = new HashSet<>();
        for (int x : arr1) set.add(x);
        // Step 3: Check if any element of arr2 collides with the set
        for (int x : arr2) {
            if (set.contains(x)) return false; // Common element found
        }
        return true;
    }

    // ------------------------------------------------------------------------
    // Challenge 3: Find Symmetric Pairs in an Array
    // ------------------------------------------------------------------------
    /**
     * Finds all symmetric pairs (a, b) and (b, a) in a 2D array of pairs.
     *
     * <p>Approach: Use a HashMap mapping first -> second. For each pair (first, second),
     * check if second already maps to first; if so, record the symmetric pair, otherwise
     * store first -> second.
     *
     * <p>Time Complexity: O(n) where n = pairs.length
     * <p>Space Complexity: O(n) for the HashMap
     */
    public static List<int[]> findSymmetricPairs(int[][] pairs) {
        // Step 1: Initialize result list and guard against empty input
        List<int[]> result = new ArrayList<>();
        if (pairs == null || pairs.length == 0) return result;
        Map<Integer, Integer> map = new HashMap<>();

        // Step 2: Scan pairs; if reverse mapping exists, record symmetric pair, else store
        for (int[] pair : pairs) {
            int first = pair[0];
            int second = pair[1];
            if (map.containsKey(second) && map.get(second) == first) {
                result.add(new int[]{second, first});
            } else {
                map.put(first, second);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 4: Trace the Complete Path of a Journey
    // ------------------------------------------------------------------------
    /**
     * Reconstructs the complete itinerary from a map of (Departure -> Destination) tickets.
     *
     * <p>Approach: Build a reverse map (Destination -> Departure) to find the unique
     * starting city (a departure city that never appears as a destination), then
     * follow the forward ticket chain until reaching the final destination.
     *
     * <p>Time Complexity: O(n) where n = number of tickets
     * <p>Space Complexity: O(n) for the reverse map and output journey list
     */
    public static List<String> traceJourney(Map<String, String> tickets) {
        // Step 1: Initialize result and handle empty ticket map
        List<String> journey = new ArrayList<>();
        if (tickets == null || tickets.isEmpty()) return journey;

        // Step 2: Build reverse mapping (Destination -> Departure) to identify in-degree 0 city
        Map<String, String> reverseMap = new HashMap<>();
        for (Map.Entry<String, String> entry : tickets.entrySet()) {
            reverseMap.put(entry.getValue(), entry.getKey());
        }

        // Step 3: Find the unique start city not present in reverseMap keys
        String start = null;
        for (String departure : tickets.keySet()) {
            if (!reverseMap.containsKey(departure)) {
                start = departure;
                break;
            }
        }

        if (start == null) return journey; // Cyclic or invalid

        // Step 4: Walk the forward ticket chain from start to end
        String curr = start;
        while (curr != null) {
            journey.add(curr);
            curr = tickets.get(curr);
        }
        return journey;
    }

    // ------------------------------------------------------------------------
    // Challenge 5: Find two pairs in an Array such that a+b = c+d
    // ------------------------------------------------------------------------
    public static class Pair {
        int first, second;
        public Pair(int first, int second) {
            this.first = first;
            this.second = second;
        }
    }

    /**
     * Finds two pairs (a, b) and (c, d) in an array with distinct indices such that a + b = c + d.
     *
     * <p>Approach: Enumerate all O(n^2) index pairs (i, j) and store the first seen pair
     * for each sum in a HashMap. When a sum repeats, verify all four indices are distinct.
     *
     * <p>Time Complexity: O(n^2)
     * <p>Space Complexity: O(n^2) for storing pairwise sums in the HashMap
     */
    public static List<int[]> findEqualSumPairs(int[] arr) {
        // Step 1: Guard against arrays with fewer than 4 elements
        List<int[]> result = new ArrayList<>();
        if (arr == null || arr.length < 4) return result;
        Map<Integer, Pair> sumMap = new HashMap<>();

        // Step 2: Iterate over all unique index pairs (i, j)
        for (int i = 0; i < arr.length; i++) {
            for (int j = i + 1; j < arr.length; j++) {
                int sum = arr[i] + arr[j];
                // Step 3: Check if this sum was seen before with completely disjoint indices
                if (sumMap.containsKey(sum)) {
                    Pair prev = sumMap.get(sum);
                    // Ensure distinct indices
                    if (prev.first != i && prev.first != j && prev.second != i && prev.second != j) {
                        result.add(new int[]{arr[prev.first], arr[prev.second]});
                        result.add(new int[]{arr[i], arr[j]});
                        return result;
                    }
                } else {
                    sumMap.put(sum, new Pair(i, j));
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 6: Find If a Subarray with a Sum Equal to 0 Exists
    // ------------------------------------------------------------------------
    /**
     * Determines whether any contiguous subarray sums to zero.
     *
     * <p>Approach: Track running prefix sums in a HashSet. If an element is 0,
     * the running sum becomes 0, or the current prefix sum has been seen before,
     * the subarray between those two positions sums to 0.
     *
     * <p>Time Complexity: O(n)
     * <p>Space Complexity: O(n) for storing prefix sums
     */
    public static boolean findZeroSumSubarray(int[] arr) {
        // Step 1: Handle empty/null array and initialize prefix-sum set
        if (arr == null || arr.length == 0) return false;
        Set<Integer> prefixSums = new HashSet<>();
        int currentSum = 0;

        // Step 2: Accumulate prefix sums and check for 0 or repeated prefix sum
        for (int x : arr) {
            currentSum += x;
            if (x == 0 || currentSum == 0 || prefixSums.contains(currentSum)) {
                return true;
            }
            // Step 3: Record current prefix sum for future subarray detection
            prefixSums.add(currentSum);
        }
        return false;
    }

    // ------------------------------------------------------------------------
    // Challenge 7: First Non-Repeating Integer in an Array (Hashing)
    // ------------------------------------------------------------------------
    /**
     * Returns the first integer in the array that appears exactly once, or -1 if none exists.
     *
     * <p>Approach: Count frequencies in a LinkedHashMap to preserve insertion order,
     * then return the first key whose frequency equals 1.
     *
     * <p>Time Complexity: O(n)
     * <p>Space Complexity: O(n) for the frequency map
     */
    public static int firstUnique(int[] arr) {
        // Step 1: Handle empty/null input
        if (arr == null || arr.length == 0) return -1;
        // Step 2: Build insertion-ordered frequency map
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (int x : arr) {
            counts.put(x, counts.getOrDefault(x, 0) + 1);
        }
        // Step 3: Return the first entry with frequency 1
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (entry.getValue() == 1) return entry.getKey();
        }
        return -1;
    }

    // ------------------------------------------------------------------------
    // Challenge 8: Remove Duplicates from Linked List using Hashing
    // ------------------------------------------------------------------------
    public static class Node {
        int val;
        Node next;
        Node(int val) { this.val = val; }
    }

    /**
     * Removes duplicate values from an unsorted singly linked list in-place.
     *
     * <p>Approach: Traverse the list while maintaining a HashSet of seen node values
     * and a prev pointer; unlink any node whose value is already in the set.
     *
     * <p>Time Complexity: O(n)
     * <p>Space Complexity: O(n) for the HashSet of unique values
     */
    public static Node removeDuplicates(Node head) {
        // Step 1: Handle empty list and initialize seen set + pointers
        if (head == null) return null;
        Set<Integer> seen = new HashSet<>();
        Node curr = head;
        Node prev = null;

        // Step 2: Traverse list; unlink duplicates or record new values
        while (curr != null) {
            if (seen.contains(curr.val)) {
                prev.next = curr.next;
            } else {
                seen.add(curr.val);
                prev = curr;
            }
            curr = curr.next;
        }
        return head;
    }

    // ------------------------------------------------------------------------
    // Challenge 9: Union & Intersection of Lists using Hashing
    // ------------------------------------------------------------------------
    /**
     * Computes the union of two lists while preserving first-seen order without duplicates.
     *
     * <p>Approach: Insert all elements of l1 and l2 into a LinkedHashSet, then
     * materialize the result as an ArrayList.
     *
     * <p>Time Complexity: O(n + m)
     * <p>Space Complexity: O(n + m)
     */
    public static List<Integer> unionLists(List<Integer> l1, List<Integer> l2) {
        // Step 1: Insert all elements of l1 into an order-preserving LinkedHashSet
        Set<Integer> set = new LinkedHashSet<>(l1);
        // Step 2: Add all elements of l2 (duplicates are automatically ignored)
        set.addAll(l2);
        // Step 3: Convert back to List
        return new ArrayList<>(set);
    }

    /**
     * Computes the intersection of two lists without duplicates.
     *
     * <p>Approach: Store l1 in a HashSet for O(1) lookups, then scan l2 and
     * collect matching elements into a LinkedHashSet.
     *
     * <p>Time Complexity: O(n + m)
     * <p>Space Complexity: O(n + min(n, m))
     */
    public static List<Integer> intersectLists(List<Integer> l1, List<Integer> l2) {
        // Step 1: Build lookup HashSet from l1
        Set<Integer> set1 = new HashSet<>(l1);
        Set<Integer> result = new LinkedHashSet<>();
        // Step 2: Scan l2 and retain elements present in set1
        for (int x : l2) {
            if (set1.contains(x)) result.add(x);
        }
        // Step 3: Convert deduplicated intersection set to List
        return new ArrayList<>(result);
    }

    // ------------------------------------------------------------------------
    // Challenge 10: Find Two Numbers that Add up to "n" (Hashing)
    // ------------------------------------------------------------------------
    /**
     * Finds two numbers in arr that sum to target.
     *
     * <p>Approach: Single-pass HashMap complement lookup. For each element arr[i],
     * check if (target - arr[i]) was already seen; if not, store arr[i] -> i.
     *
     * <p>Time Complexity: O(n)
     * <p>Space Complexity: O(n)
     */
    public static int[] twoSumHashing(int[] arr, int target) {
        // Step 1: Guard against arrays with fewer than 2 elements
        if (arr == null || arr.length < 2) return new int[0];
        Map<Integer, Integer> map = new HashMap<>();
        // Step 2: Check complement for each element; store value -> index if not found
        for (int i = 0; i < arr.length; i++) {
            int complement = target - arr[i];
            if (map.containsKey(complement)) {
                return new int[]{complement, arr[i]};
            }
            map.put(arr[i], i);
        }
        return new int[0];
    }

    // ------------------------------------------------------------------------
    // Test Suite for Hash Table Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING HASH TABLE CHALLENGES TEST SUITE ");
        System.out.println("=================================================");

        // 1. Subset
        assert isSubset(new int[]{9, 4, 7, 1, -2, 6, 5}, new int[]{7, 1, -2});
        assert !isSubset(new int[]{9, 4, 7, 1}, new int[]{7, 8});

        // 2. Disjoint
        assert isDisjoint(new int[]{1, 2, 3, 4}, new int[]{5, 6, 7});
        assert !isDisjoint(new int[]{1, 2, 3, 4}, new int[]{4, 5, 6});

        // 3. Symmetric Pairs
        int[][] pairs = {{1, 2}, {3, 4}, {5, 9}, {4, 3}, {9, 5}};
        List<int[]> sym = findSymmetricPairs(pairs);
        assert sym.size() == 2;

        // 4. Trace Journey
        Map<String, String> tickets = new HashMap<>();
        tickets.put("Boston", "Texas");
        tickets.put("NewYork", "Boston");
        tickets.put("Texas", "Missouri");
        assert traceJourney(tickets).equals(Arrays.asList("NewYork", "Boston", "Texas", "Missouri"));

        // 5. a+b = c+d
        List<int[]> eqPairs = findEqualSumPairs(new int[]{3, 4, 7, 1, 2, 9, 8});
        assert !eqPairs.isEmpty();
        assert (eqPairs.get(0)[0] + eqPairs.get(0)[1]) == (eqPairs.get(1)[0] + eqPairs.get(1)[1]);

        // 6. Zero Sum Subarray
        assert findZeroSumSubarray(new int[]{6, 4, -7, 3, 12, 9});
        assert !findZeroSumSubarray(new int[]{1, 2, 3, 4});

        // 7. First Unique
        assert firstUnique(new int[]{9, 2, 3, 2, 6, 6}) == 9;

        // 8. Remove Dups LL
        Node h = new Node(1); h.next = new Node(2); h.next.next = new Node(2); h.next.next.next = new Node(3);
        removeDuplicates(h);
        assert h.next.next.val == 3 && h.next.next.next == null;

        // 9. Union & Intersection
        assert unionLists(Arrays.asList(1, 2, 3), Arrays.asList(3, 4, 5)).equals(Arrays.asList(1, 2, 3, 4, 5));
        assert intersectLists(Arrays.asList(1, 2, 3), Arrays.asList(2, 3, 4)).equals(Arrays.asList(2, 3));

        // 10. Two sum
        int[] ts = twoSumHashing(new int[]{2, 7, 11, 15}, 9);
        assert ts[0] + ts[1] == 9;

        System.out.println(" HASH TABLE CHALLENGES 1-10 ALL PASSED!");
        System.out.println("=================================================");
    }
}
