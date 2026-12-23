package interview_prep_mastery._02_arrays;

import java.util.*;

/**
 * ============================================================================
 * MODULE 02: ARRAYS - PART 1
 * Topics: 2D Arrays, Challenges 1 to 11
 * ============================================================================
 */
public class ArrayChallengesPart1 {

    // ------------------------------------------------------------------------
    // Topic: Two Dimensional Arrays (Matrix Operations)
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Is the matrix guaranteed to be rectangular (m x n) or could it be jagged?
     * - Can matrix be empty or null?
     *
     * Approach:
     * - Row-major traversal accumulating each row's elements into a result array.
     *
     * Time Complexity: O(R * C) to traverse and compute row sums
     * Space Complexity: O(1) auxiliary (excluding output array of size R)
     */
    public static int[] get2DMatrixRowSums(int[][] matrix) {
        // Step 1: Validate matrix is non-null and non-empty
        if (matrix == null || matrix.length == 0 || matrix[0].length == 0) return new int[0];
        int rows = matrix.length;
        int cols = matrix[0].length;
        int[] rowSums = new int[rows];
        // Step 2: Iterate over each row and sum all column values
        for (int r = 0; r < rows; r++) {
            int sum = 0;
            for (int c = 0; c < cols; c++) {
                sum += matrix[r][c];
            }
            // Step 3: Store computed sum for row r
            rowSums[r] = sum;
        }
        return rowSums;
    }

    // ------------------------------------------------------------------------
    // Challenge 1: Remove Even Integers from an Array
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Should the relative order of odd integers be preserved? (Yes)
     * - What if all numbers are even? (Returns empty array)
     *
     * Approach:
     * - Two-pass filter: count odd elements first to size the output array, then copy odds in order.
     *
     * Time Complexity: O(n) single-pass equivalent (two linear scans)
     * Space Complexity: O(n) for resulting array (or O(1) auxiliary excluding output)
     */
    public static int[] removeEven(int[] arr) {
        // Step 1: Handle null input
        if (arr == null) return new int[0];
        // Step 2: Count odd integers to allocate exact output size
        int oddCount = 0;
        for (int x : arr) {
            if (x % 2 != 0) oddCount++;
        }
        // Step 3: Populate result array with odd integers in original order
        int[] result = new int[oddCount];
        int idx = 0;
        for (int x : arr) {
            if (x % 2 != 0) {
                result[idx++] = x;
            }
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 2: Merge Two Sorted Arrays
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Are the inputs already sorted in ascending order? (Yes)
     * - Are duplicates allowed across or within arrays? (Yes)
     *
     * Approach:
     * - Two-pointer merge advancing the pointer with the smaller current element.
     *
     * Time Complexity: O(n + m) optimal two-pointer merge
     * Space Complexity: O(n + m) for merged array
     */
    public static int[] mergeSortedArrays(int[] arr1, int[] arr2) {
        // Step 1: Handle null inputs safely
        if (arr1 == null) return arr2 == null ? new int[0] : arr2;
        if (arr2 == null) return arr1;
        int n = arr1.length, m = arr2.length;
        int[] merged = new int[n + m];
        int i = 0, j = 0, k = 0;
        // Step 2: Compare elements at i and j, picking the smaller one
        while (i < n && j < m) {
            if (arr1[i] <= arr2[j]) {
                merged[k++] = arr1[i++];
            } else {
                merged[k++] = arr2[j++];
            }
        }
        // Step 3: Copy any remaining elements from arr1 or arr2
        while (i < n) merged[k++] = arr1[i++];
        while (j < m) merged[k++] = arr2[j++];
        return merged;
    }

    // ------------------------------------------------------------------------
    // Challenge 3: Find Two Numbers that Add up to "n" (Two Sum)
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Can an element be used twice? (No, distinct indices required)
     * - What if multiple pairs exist? (Return any valid pair)
     *
     * Approach:
     * - Single-pass HashSet lookup checking whether (target - num) has already been seen.
     *
     * Time Complexity: O(n) (Brute force is O(n^2))
     * Space Complexity: O(n) for HashSet
     */
    public static int[] findSum(int[] arr, int target) {
        // Step 1: Validate array has at least two elements
        if (arr == null || arr.length < 2) return new int[0];
        Set<Integer> seen = new HashSet<>();
        // Step 2: For each element, check if its complement exists in seen
        for (int num : arr) {
            int complement = target - num;
            if (seen.contains(complement)) {
                return new int[]{complement, num};
            }
            // Step 3: Record current element for future complements
            seen.add(num);
        }
        return new int[0];
    }

    // ------------------------------------------------------------------------
    // Challenge 4: Array of Products of All Elements Except Itself
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Can we use division? (Constraint: Must NOT use division operator!)
     * - How to handle 0s in the array? (Handled seamlessly via prefix/suffix products)
     *
     * Approach:
     * - Two-pass prefix and suffix product accumulation directly into the result array.
     *
     * Time Complexity: O(n)
     * Space Complexity: O(1) auxiliary space (excluding output array)
     */
    public static int[] findProduct(int[] arr) {
        // Step 1: Guard against null or empty input
        if (arr == null || arr.length == 0) return new int[0];
        int n = arr.length;
        int[] result = new int[n];

        // Step 2: Pass 1 - store prefix products (product of all elements to the left of i)
        int prefix = 1;
        for (int i = 0; i < n; i++) {
            result[i] = prefix;
            prefix *= arr[i];
        }

        // Step 3: Pass 2 - multiply by suffix products (product of all elements to the right of i)
        int suffix = 1;
        for (int i = n - 1; i >= 0; i--) {
            result[i] *= suffix;
            suffix *= arr[i];
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 5: Find Minimum Value in Array
    // ------------------------------------------------------------------------
    /**
     * Approach:
     * - Linear scan tracking the running minimum initialized to arr[0].
     *
     * Time Complexity: O(n) single pass
     * Space Complexity: O(1) auxiliary
     */
    public static int findMinimum(int[] arr) {
        // Step 1: Validate non-empty array
        if (arr == null || arr.length == 0) {
            throw new IllegalArgumentException("Array must not be empty");
        }
        // Step 2: Initialize min with first element and scan remaining elements
        int min = arr[0];
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] < min) min = arr[i];
        }
        // Step 3: Return minimum value found
        return min;
    }

    // ------------------------------------------------------------------------
    // Challenge 6: First Non-Repeating Integer in an Array
    // ------------------------------------------------------------------------
    /**
     * Approach:
     * - Count frequencies in a LinkedHashMap to preserve insertion order, then return the first key with count 1.
     *
     * Time Complexity: O(n) two-pass frequency lookup
     * Space Complexity: O(n) for frequency map
     */
    public static int findFirstUnique(int[] arr) {
        // Step 1: Guard against null or empty input
        if (arr == null || arr.length == 0) return -1;
        // Step 2: Build frequency map preserving insertion order
        Map<Integer, Integer> freq = new LinkedHashMap<>();
        for (int x : arr) {
            freq.put(x, freq.getOrDefault(x, 0) + 1);
        }
        // Step 3: Return first element with frequency == 1
        for (Map.Entry<Integer, Integer> entry : freq.entrySet()) {
            if (entry.getValue() == 1) {
                return entry.getKey();
            }
        }
        return -1; // All repeating
    }

    // ------------------------------------------------------------------------
    // Challenge 7: Find Second Maximum Value in an Array
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - What if array has duplicates of the max value? (Find strictly second distinct max)
     *
     * Approach:
     * - Single-pass scan maintaining both max and secondMax without sorting.
     *
     * Time Complexity: O(n) single scan
     * Space Complexity: O(1)
     */
    public static int findSecondMaximum(int[] arr) {
        // Step 1: Validate array has at least two elements
        if (arr == null || arr.length < 2) {
            throw new IllegalArgumentException("Array must have at least two elements");
        }
        // Step 2: Track largest and strictly second-largest values in one pass
        int max = Integer.MIN_VALUE;
        int secondMax = Integer.MIN_VALUE;
        for (int x : arr) {
            if (x > max) {
                secondMax = max;
                max = x;
            } else if (x > secondMax && x != max) {
                secondMax = x;
            }
        }
        // Step 3: Return secondMax
        return secondMax;
    }

    // ------------------------------------------------------------------------
    // Challenge 8: Right Rotate the Array by One Index (or K Indices)
    // ------------------------------------------------------------------------
    /**
     * Approach:
     * - Reversal Algorithm:
     *   1. Reverse entire array.
     *   2. Reverse first k elements.
     *   3. Reverse remaining n-k elements.
     *
     * Time Complexity: O(n)
     * Space Complexity: O(1) in-place!
     */
    public static void rotateArrayByK(int[] arr, int k) {
        // Step 1: Guard against trivial arrays and normalize k modulo n
        if (arr == null || arr.length <= 1) return;
        int n = arr.length;
        k = k % n;
        if (k < 0) k += n;
        // Step 2: Reverse the entire array
        reverse(arr, 0, n - 1);
        // Step 3: Reverse the first k elements, then the remaining n - k elements
        reverse(arr, 0, k - 1);
        reverse(arr, k, n - 1);
    }

    private static void reverse(int[] arr, int start, int end) {
        while (start < end) {
            int temp = arr[start];
            arr[start++] = arr[end];
            arr[end--] = temp;
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 9: Re-arrange Positive & Negative Values
    // ------------------------------------------------------------------------
    /**
     * Approach:
     * - In-place Lomuto-style partitioning: negatives on left, positives/zeros on right.
     *
     * Time Complexity: O(n)
     * Space Complexity: O(1) in-place
     */
    public static void reArrangePosNeg(int[] arr) {
        // Step 1: Guard against trivial arrays
        if (arr == null || arr.length <= 1) return;
        int j = 0; // Pointer for next negative placement
        // Step 2: Scan array and swap any negative element into partition boundary j
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] < 0) {
                if (i != j) {
                    int temp = arr[i];
                    arr[i] = arr[j];
                    arr[j] = temp;
                }
                j++;
            }
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 10: Rearrange Sorted Array in Max/Min Form
    // (arr[0]=max, arr[1]=min, arr[2]=2nd max, arr[3]=2nd min...)
    // ------------------------------------------------------------------------
    /**
     * Probing Questions / Assumptions:
     * - Can we achieve O(1) extra space on an integer array?
     * - YES! Using Modulo Arithmetic: arr[i] = arr[i] + (arr[target] % max_elem) * max_elem
     *
     * Approach:
     * - Encode both old and new values in-place using modulo base maxElem = arr[n - 1] + 1, then divide by maxElem.
     *
     * Time Complexity: O(n)
     * Space Complexity: O(1) auxiliary in-place encoding!
     */
    public static void maxMinRearrange(int[] arr) {
        // Step 1: Guard against trivial arrays and choose modulo base > max element
        if (arr == null || arr.length <= 1) return;
        int n = arr.length;
        int maxElem = arr[n - 1] + 1; // Used as modulo base
        int maxIdx = n - 1;
        int minIdx = 0;

        // Step 2: Encode target max/min values at even/odd indices while preserving originals via % maxElem
        for (int i = 0; i < n; i++) {
            if (i % 2 == 0) {
                arr[i] += (arr[maxIdx] % maxElem) * maxElem;
                maxIdx--;
            } else {
                arr[i] += (arr[minIdx] % maxElem) * maxElem;
                minIdx++;
            }
        }

        // Step 3: Decode final rearranged values by dividing out maxElem
        for (int i = 0; i < n; i++) {
            arr[i] /= maxElem;
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 11: Find the Sum of Maximum Sum Subarray (Kadane's Algorithm)
    // ------------------------------------------------------------------------
    /**
     * Approach:
     * - Kadane's Algorithm (1D Dynamic Programming):
     *   currentMax = max(arr[i], currentMax + arr[i])
     *   globalMax = max(globalMax, currentMax)
     *
     * Time Complexity: O(n) single pass
     * Space Complexity: O(1) auxiliary
     */
    public static int findMaxSubArray(int[] arr) {
        // Step 1: Guard against null or empty input
        if (arr == null || arr.length == 0) return 0;
        // Step 2: Initialize running and global max with first element
        int currentMax = arr[0];
        int globalMax = arr[0];
        // Step 3: Either extend previous subarray or start fresh at arr[i]
        for (int i = 1; i < arr.length; i++) {
            currentMax = Math.max(arr[i], currentMax + arr[i]);
            globalMax = Math.max(globalMax, currentMax);
        }
        return globalMax;
    }

    // ------------------------------------------------------------------------
    // Test Suite for Part 1
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING ARRAY CHALLENGES PART 1 TEST SUITE ");
        System.out.println("=================================================");

        // 2D Array Matrix
        int[][] mat = {{1, 2, 3}, {4, 5, 6}};
        int[] rowSums = get2DMatrixRowSums(mat);
        assert Arrays.equals(rowSums, new int[]{6, 15});

        // Challenge 1: Remove Even
        int[] oddRes = removeEven(new int[]{1, 2, 4, 5, 10, 6, 3});
        assert Arrays.equals(oddRes, new int[]{1, 5, 3});

        // Challenge 2: Merge Sorted
        int[] merged = mergeSortedArrays(new int[]{1, 3, 5}, new int[]{2, 4, 6});
        assert Arrays.equals(merged, new int[]{1, 2, 3, 4, 5, 6});

        // Challenge 3: Find Sum
        int[] twoSum = findSum(new int[]{1, 21, 3, 14, 5, 60, 7, 6}, 27);
        assert (twoSum[0] + twoSum[1] == 27);

        // Challenge 4: Product Except Self
        int[] prod = findProduct(new int[]{1, 2, 3, 4});
        assert Arrays.equals(prod, new int[]{24, 12, 8, 6});

        // Challenge 5: Find Min
        assert findMinimum(new int[]{9, 2, 3, 6}) == 2;

        // Challenge 6: First Unique
        assert findFirstUnique(new int[]{9, 2, 3, 2, 6, 6}) == 9;

        // Challenge 7: Second Max
        assert findSecondMaximum(new int[]{9, 2, 3, 6}) == 6;

        // Challenge 8: Rotate by K
        int[] rot = {1, 2, 3, 4, 5};
        rotateArrayByK(rot, 2);
        assert Arrays.equals(rot, new int[]{4, 5, 1, 2, 3});

        // Challenge 9: Re-arrange pos/neg
        int[] posNeg = {10, -1, 20, 4, 5, -9, -6};
        reArrangePosNeg(posNeg);
        // Verify all negatives are placed first
        int lastNeg = -1;
        for (int i = 0; i < posNeg.length; i++) {
            if (posNeg[i] < 0) lastNeg = i;
        }
        for (int i = 0; i <= lastNeg; i++) {
            assert posNeg[i] < 0;
        }

        // Challenge 10: Max/Min Form
        int[] sortedArr = {1, 2, 3, 4, 5, 6, 7};
        maxMinRearrange(sortedArr);
        assert Arrays.equals(sortedArr, new int[]{7, 1, 6, 2, 5, 3, 4});

        // Challenge 11: Kadane's Max Subarray
        assert findMaxSubArray(new int[]{-4, 2, -5, 1, 2, 3, 6, -5, 1}) == 12;

        System.out.println(" ARRAY CHALLENGES PART 1 (CHALLENGES 1-11) ALL PASSED!");
        System.out.println("=================================================");
    }
}
