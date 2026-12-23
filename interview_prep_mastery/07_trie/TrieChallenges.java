package interview_prep_mastery._07_trie;

import java.util.*;

/**
 * ============================================================================
 * MODULE 07: TRIE - PREFIX TREE CHALLENGES
 * Topics:
 * - Trie Structure, Insertion, Search, Deletion
 * - Challenge 1: Total Number of Words in a Trie
 * - Challenge 2: Find All Words in a Trie
 * - Challenge 3: Sort Elements of an Array using a Trie
 * - Challenge 4: Word Formation from Given Dictionary
 * ============================================================================
 */
public class TrieChallenges {

    // TrieNode Definition
    public static class TrieNode {
        public TrieNode[] children = new TrieNode[26];
        public boolean isEndOfWord = false;

        public void markAsLeaf() {
            this.isEndOfWord = true;
        }

        public void unmarkAsLeaf() {
            this.isEndOfWord = false;
        }

        public boolean hasNoChildren() {
            for (TrieNode child : children) {
                if (child != null) return false;
            }
            return true;
        }
    }

    public static class Trie {
        public TrieNode root;

        public Trie() {
            this.root = new TrieNode();
        }

        // --------------------------------------------------------------------
        // Core: Insertion in a Trie
        // --------------------------------------------------------------------
        /**
         * Inserts a lowercase word into the Trie.
         *
         * Approach: Walk character-by-character from root, creating missing
         * child TrieNodes along the path, then mark the final node as terminal.
         * Time Complexity: O(L) where L is the word length
         * Space Complexity: O(L) in the worst case for newly allocated nodes
         */
        public void insert(String key) {
            if (key == null) return;
            // Step 1: Normalize key and start at root
            key = key.toLowerCase();
            TrieNode curr = root;

            // Step 2: Traverse or allocate child nodes for each character
            for (int i = 0; i < key.length(); i++) {
                int index = key.charAt(i) - 'a';
                if (curr.children[index] == null) {
                    curr.children[index] = new TrieNode();
                }
                curr = curr.children[index];
            }
            // Step 3: Mark the final node as the end of a valid word
            curr.markAsLeaf();
        }

        // --------------------------------------------------------------------
        // Core: Search in a Trie
        // --------------------------------------------------------------------
        /**
         * Searches for an exact word match in the Trie.
         *
         * Approach: Follow character edges from root; return true only if the
         * full path exists and the final node has isEndOfWord set.
         * Time Complexity: O(L) where L is the key length
         * Space Complexity: O(1)
         */
        public boolean search(String key) {
            if (key == null) return false;
            key = key.toLowerCase();
            TrieNode curr = root;

            // Step 1: Follow each character edge; fail early if missing
            for (int i = 0; i < key.length(); i++) {
                int index = key.charAt(i) - 'a';
                if (curr.children[index] == null) return false;
                curr = curr.children[index];
            }
            // Step 2: Confirm the terminal node marks a complete word
            return curr != null && curr.isEndOfWord;
        }

        /**
         * Checks whether any inserted word starts with the given prefix.
         *
         * Approach: Follow character edges from root without requiring the
         * terminal node to be marked as end-of-word.
         * Time Complexity: O(P) where P is the prefix length
         * Space Complexity: O(1)
         */
        public boolean startsWith(String prefix) {
            if (prefix == null) return false;
            prefix = prefix.toLowerCase();
            TrieNode curr = root;

            // Step 1: Verify every character in the prefix exists in sequence
            for (int i = 0; i < prefix.length(); i++) {
                int index = prefix.charAt(i) - 'a';
                if (curr.children[index] == null) return false;
                curr = curr.children[index];
            }
            return curr != null;
        }

        // --------------------------------------------------------------------
        // Core: Deletion in a Trie
        // --------------------------------------------------------------------
        /**
         * Deletes a word from the Trie while preserving shared prefixes.
         *
         * Approach: Recursively descend to the word's end node, unmark it, and
         * prune child pointers on unwind only if nodes have no other children/words.
         * Time Complexity: O(L) where L is the key length
         * Space Complexity: O(L) recursion stack
         */
        public boolean delete(String key) {
            if (key == null || root == null) return false;
            // Step 1: Recurse from root to unmark leaf and prune unused nodes bottom-up
            return deleteHelper(key.toLowerCase(), root, 0);
        }

        private boolean deleteHelper(String key, TrieNode curr, int length) {
            if (curr == null) return false;

            // Step 2: At end of key, unmark word and report if node can be pruned
            if (length == key.length()) {
                if (!curr.isEndOfWord) return false;
                curr.unmarkAsLeaf();
                return curr.hasNoChildren();
            }

            int index = key.charAt(length) - 'a';
            TrieNode child = curr.children[index];
            if (child == null) return false;

            boolean shouldDeleteChild = deleteHelper(key, child, length + 1);

            // Step 3: Remove child link if it is now redundant, and propagate upward
            if (shouldDeleteChild) {
                curr.children[index] = null;
                return !curr.isEndOfWord && curr.hasNoChildren();
            }
            return false;
        }

        // --------------------------------------------------------------------
        // Challenge 1: Total Number of Words in a Trie
        // --------------------------------------------------------------------
        /**
         * Counts the total number of complete words stored in the Trie.
         *
         * Approach: DFS over all non-null TrieNodes, incrementing count whenever
         * a node has isEndOfWord == true.
         * Time Complexity: O(N_nodes * ALPHABET_SIZE) where ALPHABET_SIZE = 26
         * Space Complexity: O(L_max) recursion stack for the longest word
         */
        public int totalWords() {
            // Step 1: Count terminal nodes via DFS starting from root
            return countWordsHelper(root);
        }

        private int countWordsHelper(TrieNode node) {
            if (node == null) return 0;
            int count = node.isEndOfWord ? 1 : 0;
            for (TrieNode child : node.children) {
                if (child != null) {
                    count += countWordsHelper(child);
                }
            }
            return count;
        }

        // --------------------------------------------------------------------
        // Challenge 2: Find All Words in a Trie
        // --------------------------------------------------------------------
        /**
         * Collects all words stored in the Trie in lexicographical order.
         *
         * Approach: Pre-order DFS iterating children from index 0 ('a') to 25 ('z')
         * with a shared StringBuilder and backtracking after each branch.
         * Time Complexity: O(N_nodes * ALPHABET_SIZE)
         * Space Complexity: O(L_max) recursion + buffer (excluding output list)
         */
        public List<String> findAllWords() {
            // Step 1: Initialize result list and DFS with backtracking buffer
            List<String> result = new ArrayList<>();
            findAllWordsHelper(root, new StringBuilder(), result);
            return result;
        }

        private void findAllWordsHelper(TrieNode node, StringBuilder currentWord, List<String> result) {
            if (node == null) return;
            if (node.isEndOfWord) {
                result.add(currentWord.toString());
            }
            for (int i = 0; i < 26; i++) {
                if (node.children[i] != null) {
                    currentWord.append((char) ('a' + i));
                    findAllWordsHelper(node.children[i], currentWord, result);
                    currentWord.deleteCharAt(currentWord.length() - 1);
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 3: Sort the Elements of an Array Using a Trie
    // ------------------------------------------------------------------------
    /**
     * Sorts an array of lowercase strings lexicographically using a Trie.
     *
     * Approach: Insert all strings into a Trie, then run findAllWords() which
     * naturally visits branches in 'a'..'z' alphabetical order.
     * Time Complexity: O(N * L) where N is word count and L is average word length
     * Space Complexity: O(N * L) for the Trie nodes
     */
    public static List<String> sortArrayUsingTrie(String[] arr) {
        if (arr == null || arr.length == 0) return new ArrayList<>();
        // Step 1: Insert every string into the Trie
        Trie trie = new Trie();
        for (String word : arr) {
            trie.insert(word);
        }
        // Step 2: Traverse Trie in 'a'..'z' order to extract sorted words
        return trie.findAllWords();
    }

    // ------------------------------------------------------------------------
    // Challenge 4: Word Formation from a Given Dictionary using Trie
    // ------------------------------------------------------------------------
    /**
     * Checks if target word can be formed by concatenating two dictionary words.
     *
     * Approach: Index all dictionary words in a Trie, then test every split
     * index i in [1, target.length() - 1] to see if both prefix and suffix exist.
     * Time Complexity: O(DictSize * L_dict + L_target^2)
     * Space Complexity: O(DictSize * L_dict)
     */
    public static boolean isWordFormedFromTwo(String[] dict, String target) {
        if (dict == null || target == null || target.length() < 2) return false;
        // Step 1: Build a Trie from all dictionary words
        Trie trie = new Trie();
        for (String word : dict) {
            trie.insert(word);
        }

        // Step 2: Try every split point and check if both halves are in the Trie
        for (int i = 1; i < target.length(); i++) {
            String prefix = target.substring(0, i);
            String suffix = target.substring(i);
            if (trie.search(prefix) && trie.search(suffix)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------
    // Test Suite for Trie Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING TRIE CHALLENGES TEST SUITE ");
        System.out.println("=================================================");

        Trie trie = new Trie();
        trie.insert("the");
        trie.insert("a");
        trie.insert("there");
        trie.insert("answer");
        trie.insert("any");
        trie.insert("by");
        trie.insert("bye");
        trie.insert("their");

        // Search & StartsWith
        assert trie.search("the");
        assert trie.search("these") == false;
        assert trie.startsWith("th");

        // Challenge 1: Total Words
        assert trie.totalWords() == 8;

        // Challenge 2: Find All Words (Alphabetically sorted)
        List<String> allWords = trie.findAllWords();
        assert allWords.size() == 8;
        assert allWords.get(0).equals("a");

        // Deletion
        trie.delete("the");
        assert !trie.search("the");
        assert trie.search("there"); // "there" preserved!

        // Challenge 3: Sort Array using Trie
        String[] unsorted = {"zebra", "apple", "banana", "cat", "dog"};
        List<String> sorted = sortArrayUsingTrie(unsorted);
        assert sorted.equals(Arrays.asList("apple", "banana", "cat", "dog", "zebra"));

        // Challenge 4: Word Formation from two dictionary words
        String[] dictionary = {"news", "paper", "feed", "back", "sun", "flower"};
        assert isWordFormedFromTwo(dictionary, "newspaper");
        assert isWordFormedFromTwo(dictionary, "feedback");
        assert !isWordFormedFromTwo(dictionary, "sunshine");

        System.out.println(" TRIE CHALLENGES ALL PASSED!");
        System.out.println("=================================================");
    }
}
