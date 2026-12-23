package interview_prep_mastery._04_strings;

import java.util.*;

/**
 * ============================================================================
 * MODULE 04: STRINGS - PART 2: ADVANCED DP, SLIDING WINDOW & COMBINATORICS
 * ============================================================================
 */
public class StringAdvancedAndDP {

    // ------------------------------------------------------------------------
    // 1. Word Break Problem (1D DP)
    // ------------------------------------------------------------------------
    /**
     * Determines if s can be segmented into a space-separated sequence of dictionary words.
     *
     * Approach: 1D Dynamic Programming where dp[i] is true if prefix s[0..i) can be
     * segmented. For each i, check all split points j < i where dp[j] is true and
     * s[j..i) exists in the dictionary HashSet.
     *
     * Time Complexity: O(n^2 * L) where n is s.length() and L is substring/hash cost
     * Space Complexity: O(n + D) for the dp array and dictionary HashSet
     *
     * @param s input string
     * @param wordDict list of valid dictionary words
     * @return true if s can be segmented, false otherwise
     */
    public static boolean wordBreak(String s, List<String> wordDict) {
        if (s == null || s.isEmpty()) return true;
        // Step 1: Put dictionary words in a HashSet and initialize dp[0] = true
        Set<String> dict = new HashSet<>(wordDict);
        boolean[] dp = new boolean[s.length() + 1];
        dp[0] = true;

        // Step 2: Transition dp[i] = true if any dp[j] is true and s[j..i) is in dict
        for (int i = 1; i <= s.length(); i++) {
            for (int j = 0; j < i; j++) {
                if (dp[j] && dict.contains(s.substring(j, i))) {
                    dp[i] = true;
                    break;
                }
            }
        }
        // Step 3: Return whether the full string s[0..n) is segmentable
        return dp[s.length()];
    }

    // ------------------------------------------------------------------------
    // 2. XML to Tree Parser
    // ------------------------------------------------------------------------
    public static class XmlNode {
        public String tag;
        public String textContent;
        public List<XmlNode> children = new ArrayList<>();

        public XmlNode(String tag) {
            this.tag = tag;
        }
    }

    /**
     * Parses a well-formed XML string into an N-ary tree of XmlNode objects.
     *
     * Approach: Tokenize opening tags, closing tags, and text nodes sequentially
     * using a Stack to track the current open parent element.
     *
     * Time Complexity: O(n) where n is the length of the XML string
     * Space Complexity: O(n) for the stack and resulting tree nodes
     *
     * @param xml XML input string
     * @return root XmlNode of the parsed tree, or null if empty
     */
    public static XmlNode parseXmlToTree(String xml) {
        if (xml == null || xml.trim().isEmpty()) return null;
        Stack<XmlNode> stack = new Stack<>();
        XmlNode root = null;
        int i = 0;
        int n = xml.length();

        // Step 1: Scan through the XML string token by token
        while (i < n) {
            if (xml.charAt(i) == '<') {
                int closeTagIdx = xml.indexOf('>', i);
                if (closeTagIdx == -1) break;
                String tagContent = xml.substring(i + 1, closeTagIdx).trim();

                if (tagContent.startsWith("/")) {
                    // Step 2: Closing tag -> pop node; if stack becomes empty, it is the root
                    if (!stack.isEmpty()) {
                        XmlNode closed = stack.pop();
                        if (stack.isEmpty()) {
                            root = closed;
                        }
                    }
                } else {
                    // Step 3: Opening tag -> attach to parent on stack and push new node
                    XmlNode newNode = new XmlNode(tagContent);
                    if (!stack.isEmpty()) {
                        stack.peek().children.add(newNode);
                    }
                    stack.push(newNode);
                }
                i = closeTagIdx + 1;
            } else {
                // Step 4: Text content -> assign trimmed text to current top-of-stack node
                int nextTagIdx = xml.indexOf('<', i);
                if (nextTagIdx == -1) nextTagIdx = n;
                String text = xml.substring(i, nextTagIdx).trim();
                if (!text.isEmpty() && !stack.isEmpty()) {
                    stack.peek().textContent = text;
                }
                i = nextTagIdx;
            }
        }
        return root;
    }

    // ------------------------------------------------------------------------
    // 3. Regular Expression Matching ('.' and '*')
    // ------------------------------------------------------------------------
    /**
     * Implements regular expression matching with support for '.' and '*'.
     *
     * Approach: 2D Boolean DP where dp[i][j] indicates whether s[0..i-1] matches
     * p[0..j-1]. Handle '*' as either 0 occurrences (dp[i][j-2]) or 1+ occurrences
     * (dp[i-1][j] when preceding pattern char matches s[i-1]).
     *
     * Time Complexity: O(m * n) where m = s.length() and n = p.length()
     * Space Complexity: O(m * n) for the DP table
     *
     * @param s input string
     * @param p pattern string containing '.', '*', and lowercase letters
     * @return true if the entire string s matches pattern p
     */
    public static boolean isMatch(String s, String p) {
        if (s == null || p == null) return false;
        int m = s.length(), n = p.length();
        boolean[][] dp = new boolean[m + 1][n + 1];
        dp[0][0] = true;

        // Step 1: Initialize empty-string row for patterns like "a*" or "a*b*"
        for (int j = 1; j <= n; j++) {
            if (p.charAt(j - 1) == '*') {
                dp[0][j] = dp[0][j - 2];
            }
        }

        // Step 2: Fill DP table for all prefix pairs (i, j)
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                char sc = s.charAt(i - 1);
                char pc = p.charAt(j - 1);

                if (pc == '.' || pc == sc) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else if (pc == '*') {
                    // 0 occurrences of preceding char
                    dp[i][j] = dp[i][j - 2];
                    // 1 or more occurrences if preceding char matches sc or '.'
                    char prevPatternChar = p.charAt(j - 2);
                    if (prevPatternChar == '.' || prevPatternChar == sc) {
                        dp[i][j] = dp[i][j] || dp[i - 1][j];
                    }
                }
            }
        }
        // Step 3: Return full match result
        return dp[m][n];
    }

    // ------------------------------------------------------------------------
    // 4. Longest Common Substring & Subsequence
    // ------------------------------------------------------------------------
    /**
     * Finds the length of the longest contiguous common substring between s1 and s2.
     *
     * Approach: 2D DP where dp[i][j] stores the length of the common suffix of
     * s1[0..i-1] and s2[0..j-1]. Reset to 0 on mismatch and track global max.
     *
     * Time Complexity: O(m * n)
     * Space Complexity: O(m * n)
     *
     * @param s1 first string
     * @param s2 second string
     * @return length of the longest common substring
     */
    public static int longestCommonSubstring(String s1, String s2) {
        if (s1 == null || s2 == null) return 0;
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];
        int maxLength = 0;

        // Step 1: Extend diagonal streaks on match, reset to 0 on mismatch
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = 1 + dp[i - 1][j - 1];
                    maxLength = Math.max(maxLength, dp[i][j]);
                } else {
                    dp[i][j] = 0;
                }
            }
        }
        // Step 2: Return maximum contiguous match length seen
        return maxLength;
    }

    /**
     * Finds the length of the longest common subsequence (LCS) between s1 and s2.
     *
     * Approach: 2D DP where dp[i][j] is the LCS length of s1[0..i-1] and s2[0..j-1].
     * On match take 1 + dp[i-1][j-1]; on mismatch take max(dp[i-1][j], dp[i][j-1]).
     *
     * Time Complexity: O(m * n)
     * Space Complexity: O(m * n)
     *
     * @param s1 first string
     * @param s2 second string
     * @return length of the longest common subsequence
     */
    public static int longestCommonSubsequence(String s1, String s2) {
        if (s1 == null || s2 == null) return 0;
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];

        // Step 1: Populate DP matrix using match/skip transitions
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = 1 + dp[i - 1][j - 1];
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        // Step 2: Return LCS length at bottom-right cell
        return dp[m][n];
    }

    /**
     * Computes minimum deletions and insertions to transform s1 into s2.
     *
     * Approach: Compute LCS(s1, s2); deletions = s1.length() - LCS and
     * insertions = s2.length() - LCS.
     *
     * Time Complexity: O(m * n)
     * Space Complexity: O(m * n)
     *
     * @param s1 source string
     * @param s2 target string
     * @return int array {deletions, insertions}
     */
    public static int[] minDeletionsAndInsertions(String s1, String s2) {
        // Step 1: Compute Longest Common Subsequence length
        int lcs = longestCommonSubsequence(s1, s2);
        // Step 2: Derive minimum deletions from s1 and insertions into s2
        int deletions = s1.length() - lcs;
        int insertions = s2.length() - lcs;
        return new int[]{deletions, insertions};
    }

    // ------------------------------------------------------------------------
    // 5. Fruits into Baskets (Longest Substring with at most 2 Distinct Elements)
    // ------------------------------------------------------------------------
    /**
     * Finds the maximum number of fruits collectable in two baskets (at most 2 distinct types).
     *
     * Approach: Variable-size sliding window with a frequency HashMap. Expand right;
     * when distinct types exceed 2, shrink from left until map size <= 2.
     *
     * Time Complexity: O(n) where n = tree.length
     * Space Complexity: O(1) since the map holds at most 3 distinct entries
     *
     * @param tree array representing fruit types on trees
     * @return maximum length of a subarray with at most 2 distinct characters
     */
    public static int totalFruit(char[] tree) {
        if (tree == null || tree.length == 0) return 0;
        Map<Character, Integer> freqMap = new HashMap<>();
        int maxFruit = 0;
        int windowStart = 0;

        // Step 1: Expand window right and record fruit frequency
        for (int windowEnd = 0; windowEnd < tree.length; windowEnd++) {
            freqMap.put(tree[windowEnd], freqMap.getOrDefault(tree[windowEnd], 0) + 1);
            // Step 2: Shrink window from left while more than 2 fruit types exist
            while (freqMap.size() > 2) {
                char leftChar = tree[windowStart];
                freqMap.put(leftChar, freqMap.get(leftChar) - 1);
                if (freqMap.get(leftChar) == 0) {
                    freqMap.remove(leftChar);
                }
                windowStart++;
            }
            // Step 3: Update maximum valid window size
            maxFruit = Math.max(maxFruit, windowEnd - windowStart + 1);
        }
        return maxFruit;
    }

    // ------------------------------------------------------------------------
    // 6. Longest Substring with Maximum K Distinct Characters
    // ------------------------------------------------------------------------
    /**
     * Finds the length of the longest substring with at most k distinct characters.
     *
     * Approach: Sliding window with a character frequency map. Expand windowEnd
     * and shrink windowStart whenever distinct character count exceeds k.
     *
     * Time Complexity: O(n) where n = str.length()
     * Space Complexity: O(k) for storing at most k + 1 distinct characters in the map
     *
     * @param str input string
     * @param k maximum allowed distinct characters
     * @return length of the longest valid substring
     */
    public static int findLengthKDistinct(String str, int k) {
        if (str == null || str.isEmpty() || k <= 0) return 0;
        Map<Character, Integer> charFrequencyMap = new HashMap<>();
        int maxLength = 0;
        int windowStart = 0;

        // Step 1: Expand window right and increment character count
        for (int windowEnd = 0; windowEnd < str.length(); windowEnd++) {
            char rightChar = str.charAt(windowEnd);
            charFrequencyMap.put(rightChar, charFrequencyMap.getOrDefault(rightChar, 0) + 1);

            // Step 2: Shrink window from left until distinct count <= k
            while (charFrequencyMap.size() > k) {
                char leftChar = str.charAt(windowStart);
                charFrequencyMap.put(leftChar, charFrequencyMap.get(leftChar) - 1);
                if (charFrequencyMap.get(leftChar) == 0) {
                    charFrequencyMap.remove(leftChar);
                }
                windowStart++;
            }
            // Step 3: Update maximum window length
            maxLength = Math.max(maxLength, windowEnd - windowStart + 1);
        }
        return maxLength;
    }

    // ------------------------------------------------------------------------
    // 7. String Permutations by Changing Case
    // ------------------------------------------------------------------------
    /**
     * Generates all permutations of s by toggling letter cases.
     *
     * Approach: Iterative BFS expansion. Seed the list with s; for each letter
     * index i, clone all existing strings and toggle the case at index i.
     *
     * Time Complexity: O(n * 2^L) where n = s.length() and L is the number of letters
     * Space Complexity: O(n * 2^L) for storing all generated permutations
     *
     * @param s input alphanumeric string
     * @return list of all case permutations
     */
    public static List<String> letterCasePermutation(String s) {
        List<String> permutations = new ArrayList<>();
        if (s == null) return permutations;
        // Step 1: Seed result with the original string
        permutations.add(s);

        // Step 2: For each letter position, duplicate existing entries with toggled case
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetter(s.charAt(i))) {
                int n = permutations.size();
                for (int j = 0; j < n; j++) {
                    char[] chs = permutations.get(j).toCharArray();
                    if (Character.isUpperCase(chs[i])) {
                        chs[i] = Character.toLowerCase(chs[i]);
                    } else {
                        chs[i] = Character.toUpperCase(chs[i]);
                    }
                    permutations.add(String.valueOf(chs));
                }
            }
        }
        // Step 3: Return all permutations
        return permutations;
    }

    // ------------------------------------------------------------------------
    // 8. Unique Generalized Abbreviations
    // ------------------------------------------------------------------------
    /**
     * Generates all unique generalized abbreviations of a word.
     *
     * Approach: Backtracking DFS with two choices at each character index:
     * abbreviate it (increment pending count) or keep it (flush count + char).
     *
     * Time Complexity: O(n * 2^n) where n = word.length()
     * Space Complexity: O(n * 2^n) for recursion stack and output list
     *
     * @param word input word
     * @return list of all generalized abbreviations
     */
    public static List<String> generateAbbreviations(String word) {
        List<String> result = new ArrayList<>();
        // Step 1: Launch backtracking from index 0 with empty prefix and count 0
        abbreviationHelper(word, 0, "", 0, result);
        return result;
    }

    private static void abbreviationHelper(String word, int pos, String current, int count, List<String> result) {
        // Step 1: Base case - flush any trailing abbreviation count and record result
        if (pos == word.length()) {
            if (count > 0) current += count;
            result.add(current);
            return;
        }
        // Step 2: Branch 1 - Abbreviate current character (increment count)
        abbreviationHelper(word, pos + 1, current, count + 1, result);

        // Step 3: Branch 2 - Keep current character (flush count if > 0)
        abbreviationHelper(word, pos + 1, current + (count > 0 ? count : "") + word.charAt(pos), 0, result);
    }

    // ------------------------------------------------------------------------
    // 9. Longest Substring with Distinct Characters (All Unique)
    // ------------------------------------------------------------------------
    /**
     * Finds the length of the longest substring without repeating characters.
     *
     * Approach: Sliding window with a HashMap recording each character's last seen
     * index; jump windowStart past any duplicate inside the current window.
     *
     * Time Complexity: O(n) where n = s.length()
     * Space Complexity: O(min(n, A)) where A is the alphabet size
     *
     * @param s input string
     * @return length of the longest substring with all distinct characters
     */
    public static int lengthOfLongestSubstringDistinct(String s) {
        if (s == null || s.isEmpty()) return 0;
        Map<Character, Integer> lastSeen = new HashMap<>();
        int maxLen = 0;
        int windowStart = 0;

        // Step 1: Advance windowEnd and jump windowStart past prior duplicate if needed
        for (int windowEnd = 0; windowEnd < s.length(); windowEnd++) {
            char rightChar = s.charAt(windowEnd);
            if (lastSeen.containsKey(rightChar)) {
                windowStart = Math.max(windowStart, lastSeen.get(rightChar) + 1);
            }
            // Step 2: Record latest index of rightChar and update max length
            lastSeen.put(rightChar, windowEnd);
            maxLen = Math.max(maxLen, windowEnd - windowStart + 1);
        }
        return maxLen;
    }

    // ------------------------------------------------------------------------
    // 10. Longest Substring with Same Letters after Replacement
    // ------------------------------------------------------------------------
    /**
     * Finds the longest substring containing identical letters after at most k replacements.
     *
     * Approach: Sliding window tracking character frequencies in an int[26] array
     * and the highest single-character frequency (maxCount) seen. Shrink when
     * (windowLength - maxCount) > k.
     *
     * Time Complexity: O(n) where n = s.length()
     * Space Complexity: O(1) for the fixed 26-letter frequency array
     *
     * @param s uppercase input string
     * @param k maximum allowed character replacements
     * @return length of the longest valid substring
     */
    public static int characterReplacement(String s, int k) {
        if (s == null || s.isEmpty()) return 0;
        int[] count = new int[26];
        int maxCount = 0;
        int maxLen = 0;
        int windowStart = 0;

        // Step 1: Expand window right and update dominant character frequency
        for (int windowEnd = 0; windowEnd < s.length(); windowEnd++) {
            maxCount = Math.max(maxCount, ++count[s.charAt(windowEnd) - 'A']);
            // Step 2: Shrink window from left if replacements needed exceed k
            while ((windowEnd - windowStart + 1) - maxCount > k) {
                count[s.charAt(windowStart) - 'A']--;
                windowStart++;
            }
            // Step 3: Record maximum valid window length
            maxLen = Math.max(maxLen, windowEnd - windowStart + 1);
        }
        return maxLen;
    }

    // ------------------------------------------------------------------------
    // 11. Boggle (Word Search in 2D Board)
    // ------------------------------------------------------------------------
    /**
     * Searches for a word in a 2D character board using 4-directional movement.
     *
     * Approach: Backtracking DFS from every cell matching word[0], marking
     * visited cells during recursion and unmarking on backtrack.
     *
     * Time Complexity: O(R * C * 4^L) where R*C is board size and L = word.length()
     * Space Complexity: O(R * C + L) for the visited matrix and recursion stack
     *
     * @param board 2D character grid
     * @param word target word to find
     * @return true if word exists in the board, false otherwise
     */
    public static boolean existInBoggle(char[][] board, String word) {
        if (board == null || word == null || word.isEmpty()) return false;
        int rows = board.length, cols = board[0].length;
        boolean[][] visited = new boolean[rows][cols];

        // Step 1: Try starting a DFS from every cell on the board
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (boggleDfs(board, word, r, c, 0, visited)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean boggleDfs(char[][] board, String word, int r, int c, int idx, boolean[][] visited) {
        // Step 1: All characters matched
        if (idx == word.length()) return true;
        // Step 2: Prune out-of-bounds, visited, or mismatched cells
        if (r < 0 || r >= board.length || c < 0 || c >= board[0].length || visited[r][c] || board[r][c] != word.charAt(idx)) {
            return false;
        }

        // Step 3: Mark visited, explore 4 neighbors, then unmark (backtrack)
        visited[r][c] = true;
        boolean found = boggleDfs(board, word, r + 1, c, idx + 1, visited)
                || boggleDfs(board, word, r - 1, c, idx + 1, visited)
                || boggleDfs(board, word, r, c + 1, idx + 1, visited)
                || boggleDfs(board, word, r, c - 1, idx + 1, visited);
        visited[r][c] = false; // backtrack
        return found;
    }

    // ------------------------------------------------------------------------
    // 12. Generate All Combinations of Balanced Parentheses
    // ------------------------------------------------------------------------
    /**
     * Generates all combinations of n pairs of well-formed parentheses.
     *
     * Approach: Backtracking DFS maintaining counts of open and close parentheses.
     * Add '(' when open < n; add ')' when close < open.
     *
     * Time Complexity: O(4^n / sqrt(n)) (nth Catalan number of valid strings)
     * Space Complexity: O(n) recursion depth plus output list storage
     *
     * @param n number of parenthesis pairs
     * @return list of all valid balanced parenthesis combinations
     */
    public static List<String> generateParenthesis(int n) {
        List<String> result = new ArrayList<>();
        // Step 1: Start backtracking with empty StringBuilder and 0 open/close counts
        backtrackParens(result, new StringBuilder(), 0, 0, n);
        return result;
    }

    private static void backtrackParens(List<String> result, StringBuilder current, int open, int close, int max) {
        // Step 1: Base case - 2*max characters placed
        if (current.length() == max * 2) {
            result.add(current.toString());
            return;
        }
        // Step 2: Place '(' if we have not reached the maximum open count
        if (open < max) {
            current.append('(');
            backtrackParens(result, current, open + 1, close, max);
            current.deleteCharAt(current.length() - 1);
        }
        // Step 3: Place ')' only if there is an unmatched '('
        if (close < open) {
            current.append(')');
            backtrackParens(result, current, open, close + 1, max);
            current.deleteCharAt(current.length() - 1);
        }
    }

    // ------------------------------------------------------------------------
    // Test Suite for Part 2
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING STRING PART 2 TEST SUITE ");
        System.out.println("=================================================");

        // 1. Word Break
        assert wordBreak("leetcode", Arrays.asList("leet", "code"));
        assert !wordBreak("catsandog", Arrays.asList("cats", "dog", "sand", "and", "cat"));

        // 2. XML to Tree
        XmlNode xmlRoot = parseXmlToTree("<note><to>Tove</to><from>Jani</from></note>");
        assert xmlRoot != null && xmlRoot.tag.equals("note") && xmlRoot.children.size() == 2;

        // 3. Regex Matching
        assert isMatch("aa", "a*");
        assert isMatch("ab", ".*");
        assert !isMatch("mississippi", "mis*is*p*.");

        // 4. LCS & Transformations
        assert longestCommonSubstring("passport", "ppsspt") == 3; // "ssp"
        assert longestCommonSubsequence("abcde", "ace") == 3;
        int[] delIns = minDeletionsAndInsertions("heap", "pea");
        assert delIns[0] == 2 && delIns[1] == 1; // Delete 'h','p', Insert 'p'

        // 5. Fruits into Baskets
        assert totalFruit(new char[]{'A', 'B', 'C', 'A', 'C'}) == 3;

        // 6. Max K Distinct
        assert findLengthKDistinct("araaci", 2) == 4;

        // 7. Case Permutations
        assert letterCasePermutation("a1b2").size() == 4;

        // 8. Generalized Abbreviations
        assert generateAbbreviations("word").contains("1o1d");

        // 9. Longest Distinct Chars
        assert lengthOfLongestSubstringDistinct("abcabcbb") == 3;

        // 10. Same Letters Replacement
        assert characterReplacement("AABABBA", 1) == 4;

        // 11. Boggle Word Search
        char[][] boggle = {
                {'A', 'B', 'C', 'E'},
                {'S', 'F', 'C', 'S'},
                {'A', 'D', 'E', 'E'}
        };
        assert existInBoggle(boggle, "ABCCED");
        assert !existInBoggle(boggle, "ABCB");

        // 12. Balanced Parentheses
        assert generateParenthesis(3).size() == 5;

        System.out.println(" STRING PART 2 ALL TESTS PASSED!");
        System.out.println("=================================================");
    }
}
