package arrays;

import java.util.*;

/**
 * Karat Coding Drill 01: Two Sum (with duplicate values, negative numbers, O(N) single pass).
 * Time: O(n), Space: O(n).
 */
public class TwoSumExercise {
    public static int[] findTwoSum(int[] nums, int target) {
        if (nums == null || nums.length < 2) {
            throw new IllegalArgumentException("Input array must have at least 2 elements");
        }
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < nums.length; i++) {
            int complement = target - nums[i];
            Integer matchIdx = seen.get(complement);
            if (matchIdx != null) {
                return new int[]{matchIdx, i};
            }
            seen.put(nums[i], i);
        }
        throw new IllegalArgumentException("No two sum solution for target=" + target);
    }

    public static void main(String[] args) {
        int[] r1 = findTwoSum(new int[]{2, 7, 11, 15}, 9);
        assert Arrays.equals(r1, new int[]{0, 1}) : "Failed basic case";

        int[] r2 = findTwoSum(new int[]{3, 3}, 6);
        assert Arrays.equals(r2, new int[]{0, 1}) : "Failed duplicate element case";

        int[] r3 = findTwoSum(new int[]{-4, 1, 9, -2}, -6);
        assert Arrays.equals(r3, new int[]{0, 3}) : "Failed negative case";

        System.out.println("[PASS] TwoSumExercise all assertions passed: " + Arrays.toString(r1));
    }
}
