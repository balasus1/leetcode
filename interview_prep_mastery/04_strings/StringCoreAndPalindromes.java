package interview_prep_mastery._04_strings;

import java.util.*;

/**
 * ============================================================================
 * MODULE 04: STRINGS - PART 1: CORE OPERATIONS & PALINDROMES
 * Topics: Common Methods, Reverse Words, Remove Dups, Remove Spaces,
 * Palindrome Substrings, Longest Palindromic Substring/Subsequence,
 * Count Palindromes, Min Deletions for Palindrome, Palindromic Partitioning.
 * ============================================================================
 */
public class StringCoreAndPalindromes {

    // ------------------------------------------------------------------------
    // 1. Reverse Words in a Sentence
    // ------------------------------------------------------------------------
    /**
     * Reverses the order of words in a sentence while normalizing whitespace.
     *
     * Approach: Trim leading/trailing spaces, split on one or more whitespace
     * characters, and append words from right to left into a StringBuilder.
     *
     * Time Complexity: O(n) where n is the length of the input string
     * Space Complexity: O(n) for the split word array and output StringBuilder
     *
     * @param s input sentence
     * @return sentence with word order reversed
     */
    public static String reverseWords(String s) {
        if (s == null || s.isEmpty()) return s;
        // Step 1: Trim outer spaces and split by contiguous whitespace
        String[] words = s.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        // Step 2: Append words in reverse order separated by a single space
        for (int i = words.length - 1; i >= 0; i--) {
            sb.append(words[i]);
            if (i > 0) sb.append(" ");
        }
        // Step 3: Return the reconstructed sentence
        return sb.toString();
    }

    // ------------------------------------------------------------------------
    // 2. Remove Duplicates from a String
    // ------------------------------------------------------------------------
    /**
     * Removes duplicate characters from a string while preserving first-seen order.
     *
     * Approach: Track seen ASCII characters in a boolean[256] lookup table and
     * append each unseen character to a StringBuilder.
     *
     * Time Complexity: O(n) where n is the length of s
     * Space Complexity: O(k) where k <= 256 for the ASCII seen table (plus O(n) output)
     *
     * @param s input string
     * @return deduplicated string
     */
    public static String removeDuplicates(String s) {
        if (s == null || s.length() <= 1) return s;
        // Step 1: Initialize ASCII seen tracker and output buffer
        boolean[] seen = new boolean[256];
        StringBuilder sb = new StringBuilder();
        // Step 2: Append each character only on its first occurrence
        for (char c : s.toCharArray()) {
            if (!seen[c]) {
                seen[c] = true;
                sb.append(c);
            }
        }
        // Step 3: Return deduplicated string
        return sb.toString();
    }

    // ------------------------------------------------------------------------
    // 3. Remove White Spaces from a String (In-place on char[])
    // ------------------------------------------------------------------------
    /**
     * Removes all whitespace characters from a string using fast/slow pointers.
     *
     * Approach: Convert the string to a char[] and compact non-whitespace
     * characters to the front using a write index.
     *
     * Time Complexity: O(n) where n is the length of s
     * Space Complexity: O(n) for the char[] copy (O(1) auxiliary beyond char[])
     *
     * @param s input string
     * @return string with all whitespace removed
     */
    public static String removeWhiteSpaces(String s) {
        if (s == null) return null;
        // Step 1: Convert to mutable char array and initialize write pointer
        char[] chars = s.toCharArray();
        int writeIdx = 0;
        // Step 2: Copy non-whitespace characters forward
        for (int readIdx = 0; readIdx < chars.length; readIdx++) {
            if (!Character.isWhitespace(chars[readIdx])) {
                chars[writeIdx++] = chars[readIdx];
            }
        }
        // Step 3: Construct compacted string from [0, writeIdx)
        return new String(chars, 0, writeIdx);
    }

    // ------------------------------------------------------------------------
    // 4. Find All Palindrome Substrings
    // ------------------------------------------------------------------------
    /**
     * Finds all palindromic substrings in the given string.
     *
     * Approach: Expand outward from every possible odd-length center (i, i)
     * and even-length center (i, i + 1), collecting each valid palindrome.
     *
     * Time Complexity: O(n^2) in the worst case (e.g. all identical characters)
     * Space Complexity: O(1) auxiliary space excluding the output list
     *
     * @param s input string
     * @return list of all palindromic substrings
     */
    public static List<String> findAllPalindromeSubstrings(String s) {
        List<String> result = new ArrayList<>();
        if (s == null || s.isEmpty()) return result;
        // Step 1: Iterate over every index as a potential palindrome center
        for (int i = 0; i < s.length(); i++) {
            // Step 2: Expand for odd-length palindromes centered at i
            expandAndCollect(s, i, i, result);
            // Step 3: Expand for even-length palindromes centered between i and i + 1
            expandAndCollect(s, i, i + 1, result);
        }
        return result;
    }

    private static void expandAndCollect(String s, int left, int right, List<String> result) {
        // Step 1: Expand outward while bounds hold and outer characters match
        while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
            result.add(s.substring(left, right + 1));
            left--;
            right++;
        }
    }

    // ------------------------------------------------------------------------
    // 5. Longest Palindromic Substring
    // ------------------------------------------------------------------------
    /**
     * Finds the longest palindromic substring in s.
     *
     * Approach: Expand around all 2n - 1 centers (odd and even lengths) and
     * track the start and end indices of the longest palindrome found.
     *
     * Time Complexity: O(n^2)
     * Space Complexity: O(1) auxiliary space
     *
     * @param s input string
     * @return longest palindromic substring
     */
    public static String longestPalindromicSubstring(String s) {
        if (s == null || s.length() <= 1) return s;
        // Step 1: Track best [start, end] bounds found so far
        int start = 0, end = 0;
        for (int i = 0; i < s.length(); i++) {
            // Step 2: Measure odd and even expansions around index i
            int len1 = expandAroundCenter(s, i, i);
            int len2 = expandAroundCenter(s, i, i + 1);
            int len = Math.max(len1, len2);
            // Step 3: Update bounds when a longer palindrome is found
            if (len > end - start) {
                start = i - (len - 1) / 2;
                end = i + len / 2;
            }
        }
        return s.substring(start, end + 1);
    }

    private static int expandAroundCenter(String s, int left, int right) {
        // Step 1: Expand while characters match, then return final palindrome length
        while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
            left--;
            right++;
        }
        return right - left - 1;
    }

    // ------------------------------------------------------------------------
    // 6. Longest Palindromic Subsequence (DP)
    // ------------------------------------------------------------------------
    /**
     * Computes the length of the longest palindromic subsequence (LPS) in s.
     *
     * Approach: Bottom-up 2D Dynamic Programming where dp[i][j] stores the LPS
     * length in s[i..j]. Matching endpoints add 2 to dp[i+1][j-1]; otherwise
     * take max(dp[i+1][j], dp[i][j-1]).
     *
     * Time Complexity: O(n^2)
     * Space Complexity: O(n^2) for the DP table
     *
     * @param s input string
     * @return length of the longest palindromic subsequence
     */
    public static int longestPalindromicSubsequence(String s) {
        if (s == null || s.isEmpty()) return 0;
        int n = s.length();
        int[][] dp = new int[n][n];

        // Step 1: Base case - every single character is a palindrome of length 1
        for (int i = 0; i < n; i++) dp[i][i] = 1;

        // Step 2: Fill table by increasing substring length from 2 to n
        for (int len = 2; len <= n; len++) {
            for (int i = 0; i <= n - len; i++) {
                int j = i + len - 1;
                if (s.charAt(i) == s.charAt(j)) {
                    dp[i][j] = (len == 2) ? 2 : dp[i + 1][j - 1] + 2;
                } else {
                    dp[i][j] = Math.max(dp[i + 1][j], dp[i][j - 1]);
                }
            }
        }
        // Step 3: Return LPS length for the full string [0, n - 1]
        return dp[0][n - 1];
    }

    // ------------------------------------------------------------------------
    // 7. Count of Palindromic Substrings
    // ------------------------------------------------------------------------
    /**
     * Counts the total number of palindromic substrings in s.
     *
     * Approach: Expand around every odd center (i, i) and even center (i, i + 1),
     * incrementing the count for each valid expansion step.
     *
     * Time Complexity: O(n^2)
     * Space Complexity: O(1)
     *
     * @param s input string
     * @return total count of palindromic substrings
     */
    public static int countPalindromicSubstrings(String s) {
        if (s == null || s.isEmpty()) return 0;
        int count = 0;
        // Step 1: Sum palindromes centered at each index (odd and even)
        for (int i = 0; i < s.length(); i++) {
            count += countAroundCenter(s, i, i);     // Odd
            count += countAroundCenter(s, i, i + 1); // Even
        }
        return count;
    }

    private static int countAroundCenter(String s, int left, int right) {
        int count = 0;
        // Step 1: Expand outward and count each matching pair
        while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
            count++;
            left--;
            right++;
        }
        return count;
    }

    // ------------------------------------------------------------------------
    // 8. Minimum Deletions in a String to Make it a Palindrome
    // ------------------------------------------------------------------------
    /**
     * Computes the minimum number of character deletions required to make s a palindrome.
     *
     * Approach: Subtract the Longest Palindromic Subsequence (LPS) length from
     * the total string length: n - LPS(s).
     *
     * Time Complexity: O(n^2)
     * Space Complexity: O(n^2)
     *
     * @param s input string
     * @return minimum deletions needed
     */
    public static int minDeletionsToMakePalindrome(String s) {
        // Step 1: Handle trivial strings of length <= 1
        if (s == null || s.length() <= 1) return 0;
        // Step 2: Characters not in the LPS must be deleted
        return s.length() - longestPalindromicSubsequence(s);
    }

    // ------------------------------------------------------------------------
    // 9. Palindromic Partitioning (Minimum Cuts)
    // ------------------------------------------------------------------------
    /**
     * Finds the minimum cuts needed to partition s such that every part is a palindrome.
     *
     * Approach: Dynamic Programming using isPal[j][i] to cache whether s[j..i] is
     * a palindrome and cuts[i] to store the minimum cuts for prefix s[0..i].
     *
     * Time Complexity: O(n^2)
     * Space Complexity: O(n^2) for isPal table and O(n) for cuts array
     *
     * @param s input string
     * @return minimum number of cuts
     */
    public static int minCutPalindromicPartitioning(String s) {
        if (s == null || s.length() <= 1) return 0;
        int n = s.length();
        boolean[][] isPal = new boolean[n][n];
        int[] cuts = new int[n];

        // Step 1: Compute minimum cuts for each prefix ending at index i
        for (int i = 0; i < n; i++) {
            int minCuts = i; // Max cuts is i (each char is individual cut)
            // Step 2: Check all split points j <= i where s[j..i] is a palindrome
            for (int j = 0; j <= i; j++) {
                if (s.charAt(i) == s.charAt(j) && (i - j <= 2 || isPal[j + 1][i - 1])) {
                    isPal[j][i] = true;
                    minCuts = (j == 0) ? 0 : Math.min(minCuts, cuts[j - 1] + 1);
                }
            }
            // Step 3: Record optimal cuts for prefix s[0..i]
            cuts[i] = minCuts;
        }
        return cuts[n - 1];
    }

    // ------------------------------------------------------------------------
    // Test Suite for Part 1
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING STRING PART 1 (PALINDROMES) TEST SUITE ");
        System.out.println("=================================================");

        // 1. Reverse Words
        assert reverseWords("the sky is blue").equals("blue is sky the");
        assert reverseWords("  hello world  ").equals("world hello");

        // 2. Remove Duplicates
        assert removeDuplicates("tree traversal").equals("tre avsl");

        // 3. Remove White Spaces
        assert removeWhiteSpaces("a b  c   d").equals("abcd");

        // 4. Find All Palindrome Substrings
        List<String> palindromes = findAllPalindromeSubstrings("aba");
        assert palindromes.contains("a") && palindromes.contains("b") && palindromes.contains("aba");

        // 5. Longest Palindromic Substring
        assert longestPalindromicSubstring("babad").equals("bab") || longestPalindromicSubstring("babad").equals("aba");
        assert longestPalindromicSubstring("cbbd").equals("bb");

        // 6. Longest Palindromic Subsequence
        assert longestPalindromicSubsequence("bbbab") == 4; // "bbbb"

        // 7. Count Palindromic Substrings
        assert countPalindromicSubstrings("aaa") == 6; // 'a', 'a', 'a', 'aa', 'aa', 'aaa'

        // 8. Min Deletions for Palindrome
        assert minDeletionsToMakePalindrome("agbcba") == 1; // Delete 'g'

        // 9. Palindromic Partitioning Min Cuts
        assert minCutPalindromicPartitioning("aab") == 1; // "aa" | "b"

        System.out.println(" STRING PART 1 ALL TESTS PASSED!");
        System.out.println("=================================================");
    }
}
