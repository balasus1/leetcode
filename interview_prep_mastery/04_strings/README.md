# Section 4: String Algorithms & Dynamic Programming Mastery

Strings in Java are immutable sequence objects backed by `byte[]` / `char[]`. String interview questions evaluate two pointers, sliding window frequency maps, trie lookups, and 2D dynamic programming matrices.

---

## String Patterns & Interview Cheat Sheet

| Pattern | Key Intuition | Time / Space | Representative Problems |
| :--- | :--- | :--- | :--- |
| **Two Pointers (Expanding from Center)** | Palindrome detection, odd vs even length centers | $O(n^2)$ / $O(1)$ | Longest Palindromic Substring, Count Palindromic Substrings |
| **Sliding Window (Frequency Map)** | Tracking unique characters, character replacement count | $O(n)$ / $O(1)$ to $O(K)$ | Fruits into Baskets, Longest K Distinct Chars, Same Letters after Replacement |
| **Dynamic Programming (2D Table)** | Matching subsequences, edits, transformations | $O(m \cdot n)$ / $O(m \cdot n)$ | Longest Common Subsequence, Longest Common Substring, Regex Matching |
| **Backtracking / DFS** | Generating combinations, abbreviations, word break, boggle | $O(2^n)$ or $O(4^L)$ | Generalized Abbreviations, Generate Balanced Parens, Boggle |
| **Parser / Stack** | XML / JSON / Nested Tag parsing | $O(n)$ / $O(n)$ | XML to Tree, Balanced Parentheses |

---

## Complete Problem Catalog

### Part 1: String Fundamentals & Palindromes
1. **Common String Methods**: In-place reversals, StringBuilder vs String, ASCII lookup.
2. **Reverse Words in a Sentence**: In-place word token reversal.
3. **Remove Duplicates from a String**: LinkedHashSet / Bitmask for $O(n)$ deduplication.
4. **Remove White Spaces**: In-place fast/slow pointer compaction.
5. **Find All Palindrome Substrings**: Center expansion collection.
6. **Longest Palindromic Substring**: Optimal $O(n^2)$ time and $O(1)$ auxiliary space.
7. **Longest Palindromic Subsequence**: 2D DP matrix $O(n^2)$.
8. **Count of Palindromic Substrings**: Center expansion count.
9. **Minimum Deletions to Make String Palindrome**: Length minus LPS ($n - \text{LPS}(s)$).
10. **Palindromic Partitioning (Min Cuts)**: Dynamic programming cut optimization.

### Part 2: Advanced DP, Sliding Window & Combinatorics
11. **Word Break Problem**: 1D DP memoization ($O(n^2)$ time).
12. **XML to Tree Parser**: Tag tokenizer using Stack and N-ary Tree Node.
13. **Regular Expression Matching (`.` and `*`)**: 2D Boolean DP.
14. **Longest Common Substring**: Continuous diagonal match DP.
15. **Longest Common Subsequence (LCS)**: 2D DP matching.
16. **Min Deletions & Insertions to Transform String A to B**: $O(m + n - 2 \cdot \text{LCS})$.
17. **Fruits into Baskets (Max 2 Distinct Characters)**: Sliding window with hash map.
18. **Longest Substring with max K Distinct Characters**: Dynamic sliding window.
19. **String Permutations by Changing Case**: BFS / Backtracking recursion.
20. **Balanced Parentheses Validator**: Stack matching.
21. **Unique Generalized Abbreviations**: Bit manipulation / Backtracking recursion.
22. **Longest Substring with Distinct Characters (No Duplicates)**: Sliding window with last seen indices.
23. **Longest Substring with Same Letters After Replacement**: Sliding window with max repeating frequency.
24. **Boggle (Word Search in 2D Character Board)**: Backtracking DFS + Visited matrix.
25. **Generate All Combinations of Balanced Parentheses**: Catalan number recursive backtracking.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Str["String Problem"] --> Win["Sliding Window + int[128] Freq Array"]
    Str --> Pal["Expand Around Center / Two Pointers"]
    Str --> Prefix["Trie / Rolling Hash / KMP LPS Array"]
```

---

## Problem-by-Problem Deep Dive

### Part 1: StringCoreAndPalindromes (9 Problems)

#### 1. Reverse Words in a Sentence (`reverseWords`)
- **Approach**: Trim outer whitespace, split on contiguous whitespace (`\s+`), and rebuild the sentence by iterating the word tokens from right to left.
- **Step-by-Step**:
  1. Return early if `s` is `null` or empty.
  2. `s.trim().split("\\s+")` extracts normalized word tokens.
  3. Append tokens from `words.length - 1` down to `0` into a `StringBuilder` separated by `" "`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Input["Input: '  hello world  '"] --> Trim["Trim & Split '\\s+' -> ['hello', 'world']"]
    Trim --> Rev["Iterate Right-to-Left"]
    Rev --> Out["Output: 'world hello'"]
```

#### 2. Remove Duplicates from a String (`removeDuplicates`)
- **Approach**: Maintain a `boolean[256]` ASCII seen-table and append each character to a `StringBuilder` only on its first appearance.
- **Step-by-Step**:
  1. Return `s` if `null` or length $\le 1$.
  2. Iterate characters in `s.toCharArray()`; if `!seen[c]`, mark `seen[c] = true` and append `c`.
  3. Return `sb.toString()`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(k)$ where $k \le 256$ for the ASCII table (plus $O(n)$ output).

```mermaid
flowchart LR
    C["Char c"] --> Check{"seen[c] == false?"}
    Check -->|Yes| Mark["seen[c] = true & append(c)"]
    Check -->|No| Skip["Skip duplicate"]
```

#### 3. Remove White Spaces (`removeWhiteSpaces`)
- **Approach**: Two-pointer compaction on a mutable `char[]` using a `readIdx` and a `writeIdx`.
- **Step-by-Step**:
  1. Convert `s` to `char[] chars` and initialize `writeIdx = 0`.
  2. Scan `readIdx` from `0` to `chars.length - 1`; copy `chars[readIdx]` to `chars[writeIdx++]` whenever `!Character.isWhitespace(chars[readIdx])`.
  3. Return `new String(chars, 0, writeIdx)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$ for the `char[]` copy ($O(1)$ auxiliary).

```mermaid
flowchart LR
    Read["readIdx scans char[]"] --> WS{"Is whitespace?"}
    WS -->|No| Copy["chars[writeIdx++] = chars[readIdx]"]
    WS -->|Yes| Adv["Advance readIdx only"]
```

#### 4. Find All Palindrome Substrings (`findAllPalindromeSubstrings`)
- **Approach**: Expand outward from every odd-length center `(i, i)` and even-length center `(i, i + 1)` and collect every valid palindrome substring.
- **Step-by-Step**:
  1. Loop `i` from `0` to `s.length() - 1`.
  2. Call `expandAndCollect(s, i, i, result)` for odd-length centers and `expandAndCollect(s, i, i + 1, result)` for even-length centers.
  3. Inside `expandAndCollect`, while `left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)`, add `s.substring(left, right + 1)`, decrement `left`, and increment `right`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(1)$ auxiliary (excluding output list).

```mermaid
flowchart TD
    Center["Index i"] --> Odd["Odd Center (i, i)"]
    Center --> Even["Even Center (i, i+1)"]
    Odd --> Exp["While s[left] == s[right]: add substring, left--, right++"]
    Even --> Exp
```

#### 5. Longest Palindromic Substring (`longestPalindromicSubstring`)
- **Approach**: Expand around all $2n - 1$ centers, compute the maximum palindrome length at each center, and update the `[start, end]` bounds when a longer palindrome is found.
- **Step-by-Step**:
  1. Initialize `start = 0, end = 0`.
  2. For each `i`, compute `len = Math.max(expandAroundCenter(s, i, i), expandAroundCenter(s, i, i + 1))`.
  3. If `len > end - start`, update `start = i - (len - 1) / 2` and `end = i + len / 2`.
  4. Return `s.substring(start, end + 1)`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(1)$ auxiliary.

```mermaid
flowchart LR
    I["Center i"] --> L1["len1 = expand(i, i)"]
    I --> L2["len2 = expand(i, i+1)"]
    L1 --> Max["len = max(len1, len2)"]
    L2 --> Max
    Max --> Upd{"len > end - start?"}
    Upd -->|Yes| Bounds["Update start & end"]
```

#### 6. Longest Palindromic Subsequence (`longestPalindromicSubsequence`)
- **Approach**: Bottom-up 2D Dynamic Programming where `dp[i][j]` holds the LPS length in `s[i..j]`.
- **Step-by-Step**:
  1. Base case: `dp[i][i] = 1` for all `0 <= i < n`.
  2. Iterate `len` from `2` to `n` and `i` from `0` to `n - len` with `j = i + len - 1`.
  3. If `s[i] == s[j]`, set `dp[i][j] = (len == 2) ? 2 : dp[i+1][j-1] + 2`; else `dp[i][j] = max(dp[i+1][j], dp[i][j-1])`.
  4. Return `dp[0][n - 1]`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(n^2)$.

```mermaid
flowchart TD
    Cmp{"s[i] == s[j]?"}
    Cmp -->|Yes| Match["dp[i][j] = dp[i+1][j-1] + 2 (or 2 if len==2)"]
    Cmp -->|No| Miss["dp[i][j] = max(dp[i+1][j], dp[i][j-1])"]
```

#### 7. Count of Palindromic Substrings (`countPalindromicSubstrings`)
- **Approach**: Expand around every odd center `(i, i)` and even center `(i, i + 1)`, incrementing the count for each matching character pair.
- **Step-by-Step**:
  1. Initialize `count = 0`.
  2. For each `i`, add `countAroundCenter(s, i, i)` and `countAroundCenter(s, i, i + 1)`.
  3. Each valid expansion step increments `count` by 1.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(1)$.

```mermaid
flowchart LR
    Idx["Index i"] --> C1["countAroundCenter(i, i)"]
    Idx --> C2["countAroundCenter(i, i+1)"]
    C1 --> Sum["Accumulate into total count"]
    C2 --> Sum
```

#### 8. Minimum Deletions to Make String Palindrome (`minDeletionsToMakePalindrome`)
- **Approach**: Any character not part of the Longest Palindromic Subsequence (LPS) must be deleted, so `minDeletions = s.length() - longestPalindromicSubsequence(s)`.
- **Step-by-Step**:
  1. Return `0` if `s` is `null` or `s.length() <= 1`.
  2. Compute `lps = longestPalindromicSubsequence(s)`.
  3. Return `s.length() - lps`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(n^2)$.

```mermaid
flowchart LR
    S["String s (length n)"] --> LPS["Compute LPS(s)"]
    LPS --> Diff["Min Deletions = n - LPS(s)"]
```

#### 9. Palindromic Partitioning — Minimum Cuts (`minCutPalindromicPartitioning`)
- **Approach**: Dynamic Programming combining a palindrome lookup table `isPal[j][i]` and a 1D array `cuts[i]` for the minimum cuts needed on prefix `s[0..i]`.
- **Step-by-Step**:
  1. For each end index `i` from `0` to `n - 1`, initialize `minCuts = i`.
  2. For each start index `j <= i`, if `s[i] == s[j]` and `(i - j <= 2 || isPal[j+1][i-1])`, mark `isPal[j][i] = true` and update `minCuts = (j == 0) ? 0 : min(minCuts, cuts[j-1] + 1)`.
  3. Store `cuts[i] = minCuts` and return `cuts[n - 1]`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(n^2)$.

```mermaid
flowchart TD
    I["Prefix ending at i"] --> J["Check split j <= i"]
    J --> Pal{"s[j..i] is palindrome?"}
    Pal -->|Yes| Cut["minCuts = (j==0) ? 0 : min(minCuts, cuts[j-1] + 1)"]
    Pal -->|No| Next["Next j"]
```

---

### Part 2: StringAdvancedAndDP (14 Problems)

#### 10. Word Break (`wordBreak`)
- **Approach**: 1D DP where `dp[i]` is `true` if `s[0..i)` can be segmented into dictionary words.
- **Step-by-Step**:
  1. Store `wordDict` in a `HashSet` and set `dp[0] = true`.
  2. For `i` from `1` to `s.length()`, check all `j < i`; if `dp[j]` is `true` and `dict.contains(s.substring(j, i))`, set `dp[i] = true` and `break`.
  3. Return `dp[s.length()]`.
- **Time & Space Complexity**: Time $O(n^2 \cdot L)$ where $L$ is substring/hash cost, Space $O(n + D)$.

```mermaid
flowchart LR
    DP0["dp[0] = true"] --> LoopI["For i = 1..n"]
    LoopI --> CheckJ["Any j < i with dp[j] && s[j..i) in dict?"]
    CheckJ -->|Yes| SetTrue["dp[i] = true"]
```

#### 11. XML to Tree Parser (`parseXmlToTree`)
- **Approach**: Sequential tag and text tokenizer using a `Stack<XmlNode>` to maintain the current ancestor chain.
- **Step-by-Step**:
  1. Scan `xml` from `i = 0` to `n`.
  2. On `<...>`, if closing (`/...`), pop from stack (setting `root` when stack empties); if opening, attach new `XmlNode` to `stack.peek().children` and push it.
  3. Otherwise read text up to the next `<` and store trimmed text in `stack.peek().textContent`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart TD
    Token{"Next token"} -->|"<tag>"| Open["Create XmlNode, attach to stack.peek(), push"]
    Token -->|"</tag>"| Close["Pop XmlNode; if stack empty -> root"]
    Token -->|"text"| Text["Set stack.peek().textContent"]
```

#### 12. Regular Expression Matching (`isMatch`)
- **Approach**: 2D Boolean DP where `dp[i][j]` means `s[0..i-1]` matches `p[0..j-1]`, supporting `.` and `*`.
- **Step-by-Step**:
  1. Set `dp[0][0] = true` and initialize row `0` for `x*` patterns (`dp[0][j] = dp[0][j-2]`).
  2. If `pc == '.' || pc == sc`, `dp[i][j] = dp[i-1][j-1]`.
  3. If `pc == '*'`, `dp[i][j] = dp[i][j-2]` (zero occurrences) OR `dp[i-1][j]` if `p[j-2]` matches `sc` or `.` (one or more).
- **Time & Space Complexity**: Time $O(m \cdot n)$, Space $O(m \cdot n)$.

```mermaid
flowchart TD
    Char{"p[j-1]"} -->|"'.' or s[i-1]"| Diag["dp[i][j] = dp[i-1][j-1]"]
    Char -->|"'*'"| Zero["Zero match: dp[i][j-2]"]
    Zero --> OnePlus["If p[j-2] matches s[i-1]: OR dp[i-1][j]"]
```

#### 13. Longest Common Substring (`longestCommonSubstring`)
- **Approach**: 2D DP where `dp[i][j]` tracks the length of the common suffix ending at `s1[i-1]` and `s2[j-1]`.
- **Step-by-Step**:
  1. Iterate `i` from `1..m` and `j` from `1..n`.
  2. If `s1[i-1] == s2[j-1]`, `dp[i][j] = 1 + dp[i-1][j-1]` and update `maxLength`.
  3. Otherwise reset `dp[i][j] = 0`.
- **Time & Space Complexity**: Time $O(m \cdot n)$, Space $O(m \cdot n)$.

```mermaid
flowchart LR
    Eq{"s1[i-1] == s2[j-1]?"} -->|Yes| Ext["dp[i][j] = 1 + dp[i-1][j-1], update maxLength"]
    Eq -->|No| Reset["dp[i][j] = 0"]
```

#### 14. Longest Common Subsequence (`longestCommonSubsequence`)
- **Approach**: 2D DP where `dp[i][j]` stores the LCS length of prefixes `s1[0..i-1]` and `s2[0..j-1]`.
- **Step-by-Step**:
  1. Iterate `i` from `1..m` and `j` from `1..n`.
  2. If `s1[i-1] == s2[j-1]`, `dp[i][j] = 1 + dp[i-1][j-1]`.
  3. Otherwise `dp[i][j] = max(dp[i-1][j], dp[i][j-1])`.
- **Time & Space Complexity**: Time $O(m \cdot n)$, Space $O(m \cdot n)$.

```mermaid
flowchart LR
    Eq{"s1[i-1] == s2[j-1]?"} -->|Yes| Diag["dp[i][j] = 1 + dp[i-1][j-1]"]
    Eq -->|No| Skip["dp[i][j] = max(dp[i-1][j], dp[i][j-1])"]
```

#### 15. Min Deletions & Insertions to Transform `s1` to `s2` (`minDeletionsAndInsertions`)
- **Approach**: Compute `lcs = longestCommonSubsequence(s1, s2)`; characters not in the LCS must be deleted from `s1` and missing characters inserted from `s2`.
- **Step-by-Step**:
  1. Compute `lcs = longestCommonSubsequence(s1, s2)`.
  2. `deletions = s1.length() - lcs` and `insertions = s2.length() - lcs`.
  3. Return `new int[]{deletions, insertions}`.
- **Time & Space Complexity**: Time $O(m \cdot n)$, Space $O(m \cdot n)$.

```mermaid
flowchart LR
    In["s1 (len m), s2 (len n)"] --> LCS["Compute LCS(s1, s2)"]
    LCS --> Del["Deletions = m - LCS"]
    LCS --> Ins["Insertions = n - LCS"]
```

#### 16. Fruits into Baskets (`totalFruit`)
- **Approach**: Sliding window with a frequency `HashMap` maintaining at most 2 distinct fruit types.
- **Step-by-Step**:
  1. Expand `windowEnd` and increment `freqMap` for `tree[windowEnd]`.
  2. While `freqMap.size() > 2`, decrement `tree[windowStart]`, remove if `0`, and advance `windowStart`.
  3. Update `maxFruit = max(maxFruit, windowEnd - windowStart + 1)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ (map holds at most 3 keys).

```mermaid
flowchart LR
    Exp["Add tree[windowEnd] to freqMap"] --> Check{"freqMap.size() > 2?"}
    Check -->|Yes| Shrink["Remove tree[windowStart], windowStart++"]
    Shrink --> Check
    Check -->|No| Max["Update maxFruit"]
```

#### 17. Longest Substring with Max K Distinct Characters (`findLengthKDistinct`)
- **Approach**: Variable-size sliding window with a `HashMap` tracking character counts, shrinking whenever distinct keys exceed `k`.
- **Step-by-Step**:
  1. Expand `windowEnd` and increment `charFrequencyMap` for `str.charAt(windowEnd)`.
  2. While `charFrequencyMap.size() > k`, decrement `leftChar`, remove on `0`, and increment `windowStart`.
  3. Update `maxLength = max(maxLength, windowEnd - windowStart + 1)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(k)$.

```mermaid
flowchart LR
    Add["Increment count of str[windowEnd]"] --> Over{"Distinct chars > k?"}
    Over -->|Yes| Pop["Decrement str[windowStart], windowStart++"]
    Pop --> Over
    Over -->|No| Ans["Update maxLength"]
```

#### 18. String Permutations by Changing Case (`letterCasePermutation`)
- **Approach**: Iterative BFS expansion starting from `[s]`; for each letter position, duplicate all existing strings with the opposite case at that index.
- **Step-by-Step**:
  1. Seed `permutations` with `s`.
  2. Loop `i` from `0` to `s.length() - 1`; if `Character.isLetter(s.charAt(i))`, clone each existing permutation and toggle case at `i`.
  3. Return `permutations`.
- **Time & Space Complexity**: Time $O(n \cdot 2^L)$, Space $O(n \cdot 2^L)$ where $L$ is the number of letters.

```mermaid
flowchart LR
    Seed["['a1b2']"] --> L1["Toggle index 0 -> ['a1b2', 'A1b2']"]
    L1 --> D1["Skip digit '1' at index 1"]
    D1 --> L2["Toggle index 2 -> 4 permutations"]
```

#### 19. Unique Generalized Abbreviations (`generateAbbreviations`)
- **Approach**: Backtracking DFS that branches at each character to either abbreviate it (increment `count`) or keep it (flush `count` + char).
- **Step-by-Step**:
  1. At `pos == word.length()`, flush any `count > 0` to `current` and add to `result`.
  2. Branch 1 (abbreviate): recurse with `pos + 1`, same `current`, `count + 1`.
  3. Branch 2 (keep): recurse with `pos + 1`, `current + (count > 0 ? count : "") + word.charAt(pos)`, `count = 0`.
- **Time & Space Complexity**: Time $O(n \cdot 2^n)$, Space $O(n \cdot 2^n)$.

```mermaid
flowchart TD
    Pos["pos, current, count"] --> Abbr["Abbreviate: (pos+1, current, count+1)"]
    Pos --> Keep["Keep: (pos+1, current + count + char, 0)"]
```

#### 20. Longest Substring with Distinct Characters (`lengthOfLongestSubstringDistinct`)
- **Approach**: Sliding window with a `lastSeen` `HashMap` that jumps `windowStart` directly past the previous occurrence of any repeated character.
- **Step-by-Step**:
  1. For each `windowEnd`, if `lastSeen` contains `rightChar`, update `windowStart = max(windowStart, lastSeen.get(rightChar) + 1)`.
  2. Update `lastSeen.put(rightChar, windowEnd)`.
  3. Update `maxLen = max(maxLen, windowEnd - windowStart + 1)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(\min(n, A))$ where $A$ is alphabet size.

```mermaid
flowchart LR
    Seen{"rightChar in lastSeen?"} -->|Yes| Jump["windowStart = max(windowStart, lastSeen[c] + 1)"]
    Seen -->|No| Keep["Keep windowStart"]
    Jump --> Upd["lastSeen[c] = windowEnd & update maxLen"]
    Keep --> Upd
```

#### 21. Longest Substring with Same Letters After Replacement (`characterReplacement`)
- **Approach**: Sliding window with an `int[26]` frequency array and `maxCount` tracking the most frequent character; shrink when `(windowLen - maxCount) > k`.
- **Step-by-Step**:
  1. Increment `count[s.charAt(windowEnd) - 'A']` and update `maxCount`.
  2. While `(windowEnd - windowStart + 1) - maxCount > k`, decrement `count[s.charAt(windowStart) - 'A']` and advance `windowStart`.
  3. Update `maxLen = max(maxLen, windowEnd - windowStart + 1)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ (fixed 26-element array).

```mermaid
flowchart LR
    Inc["++count[rightChar], update maxCount"] --> Repl{"(windowLen - maxCount) > k?"}
    Repl -->|Yes| Shrink["--count[leftChar], windowStart++"]
    Shrink --> Repl
    Repl -->|No| Max["Update maxLen"]
```

#### 22. Boggle — Word Search in 2D Board (`existInBoggle`)
- **Approach**: Backtracking DFS from every grid cell using a `visited` boolean matrix and 4-directional exploration.
- **Step-by-Step**:
  1. Loop over all `(r, c)` cells; return `true` if `boggleDfs(board, word, r, c, 0, visited)` succeeds.
  2. In `boggleDfs`, return `true` when `idx == word.length()`, or `false` on out-of-bounds, visited, or mismatch.
  3. Mark `visited[r][c] = true`, explore 4 neighbors for `idx + 1`, then restore `visited[r][c] = false`.
- **Time & Space Complexity**: Time $O(R \cdot C \cdot 4^L)$, Space $O(R \cdot C + L)$.

```mermaid
flowchart TD
    Cell["Cell (r, c), idx"] --> Match{"In bounds, unvisited, matches word[idx]?"}
    Match -->|No| Fail["Return false"]
    Match -->|Yes| Mark["Mark visited[r][c] = true"]
    Mark --> Four["DFS 4 neighbors (idx + 1)"]
    Four --> Unmark["Backtrack: visited[r][c] = false"]
```

#### 23. Generate All Combinations of Balanced Parentheses (`generateParenthesis`)
- **Approach**: Backtracking DFS tracking `open` and `close` counts, ensuring `open <= n` and `close <= open`.
- **Step-by-Step**:
  1. When `current.length() == max * 2`, add `current.toString()` to `result`.
  2. If `open < max`, append `'('`, recurse with `open + 1`, and delete last char.
  3. If `close < open`, append `')'`, recurse with `close + 1`, and delete last char.
- **Time & Space Complexity**: Time $O(4^n / \sqrt{n})$ (Catalan number), Space $O(n)$ recursion depth.

```mermaid
flowchart TD
    State["(open, close)"] --> AddOpen{"open < n?"}
    AddOpen -->|Yes| RecurOpen["Append '(' -> (open+1, close)"]
    State --> AddClose{"close < open?"}
    AddClose -->|Yes| RecurClose["Append ')' -> (open, close+1)"]
```
