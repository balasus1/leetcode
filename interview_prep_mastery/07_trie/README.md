# Section 7: Trie (Prefix Tree) Mastery Guide

A **Trie** (derived from re**trie**val) is an efficient tree-like data structure used for storing and searching dynamic sets of strings, prefixes, autocomplete suggestions, IP routing tables, and dictionary validations.

---

## Trie vs Hash Table Comparison

| Feature | Trie (Prefix Tree) | Hash Table / HashSet |
| :--- | :--- | :--- |
| **Search Time** | $O(L)$ where $L$ is word length | $O(L)$ average (computing hash), $O(L \cdot N)$ worst case collision |
| **Prefix Search / Autocomplete**| $O(P)$ prefix lookup + $O(\text{results})$ | $O(N \cdot L)$ scan over all keys |
| **Alphabetical Sorting** | Natural lexicographical traversal ($O(N \cdot L)$) | Requires full sort $O(N \log N \cdot L)$ |
| **Space Complexity** | $O(\text{ALPHABET\_SIZE} \times N \times L)$ (shared prefixes save space) | $O(N \times L)$ (independent entries) |

---

## Complete Problem Catalog in Java

1. **Trie Node Structure & Core Operations**: `insert`, `search`, `startsWith`, and recursive `delete`.
2. **Challenge 1: Total Number of Words in a Trie**: Recursive / iterative counting of marked terminal nodes.
3. **Challenge 2: Find All Words in a Trie**: DFS preorder traversal collecting all complete words.
4. **Challenge 3: Sort an Array of Strings using a Trie**: Lexicographical trie insertion followed by in-order collection.
5. **Challenge 4: Word Formation from a Dictionary**: Check if a word can be formed by concatenating two other dictionary words.
6. **Trie Interview Probing Questions**: Memory optimization with HashMaps vs Fixed Array `children[26]`, Compressed Tries (Radix Tree), Ternary Search Trees.

---

## 🧠 Visual Mental Model

```mermaid
flowchart TD
    R["Root"] -->|c| C["c"]
    C -->|a| A["a"]
    A -->|t| T["cat (isEnd=true)"]
    A -->|r| R2["car (isEnd=true)"]
```

---

## Problem-by-Problem Deep Dive

### 1. Trie Core Operations (`insert`, `search`, `startsWith`, `delete`)
- **Approach**: Each `TrieNode` stores a fixed 26-element array `children[26]` for `'a'..'z'` and an `isEndOfWord` flag. `insert`, `search`, and `startsWith` walk character-by-character from `root`, while `delete` recurses to the end of the word, unmarks `isEndOfWord`, and prunes child links bottom-up only if the node has no other children or word endings.
- **Step-by-Step**:
  1. `insert(key)`: Lowercase `key`, allocate missing `TrieNode` for each `ch - 'a'`, and mark final node `isEndOfWord = true`.
  2. `search(key)` / `startsWith(prefix)`: Walk `ch - 'a'` edges; return `false` on any `null` edge. `search` requires `curr.isEndOfWord == true`, while `startsWith` returns `true` once the prefix path completes.
  3. `delete(key)`: Recurse to `length == key.length()`, unmark `isEndOfWord`, and return `curr.hasNoChildren()`. On unwind, null out child pointers only when safe.
- **Time & Space Complexity**: Time $O(L)$ per operation ($L$ = key/prefix length); Space $O(L)$ worst-case for `insert` (new nodes) and `delete` (recursion stack), $O(1)$ for `search` and `startsWith`.

```mermaid
flowchart TD
    Root["root"] -->|t| T["t"]
    T -->|h| H["h"]
    H -->|e| E["e (isEndOfWord=true)"]
    E -->|r| R["r"]
    R -->|e| E2["e (isEndOfWord=true)"]
    Delete["delete('the')"] -.->|"Unmark E, keep E->r->e"| E
```

---

### 2. Challenge 1: Total Number of Words in a Trie (`totalWords`)
- **Approach**: Traverse every reachable node in the Trie using DFS and sum `1` for every node where `isEndOfWord` is `true`.
- **Step-by-Step**:
  1. Start DFS at `root` via `countWordsHelper(node)`.
  2. Initialize `count = node.isEndOfWord ? 1 : 0`.
  3. For each non-null child in `node.children`, add `countWordsHelper(child)` to `count`.
- **Time & Space Complexity**: Time $O(N_{\text{nodes}} \times 26)$, Space $O(L_{\max})$ recursion stack where $L_{\max}$ is the longest word length.

```mermaid
flowchart TD
    Node["Visit TrieNode"] --> EndCheck{"isEndOfWord?"}
    EndCheck -->|Yes| Add1["count = 1"]
    EndCheck -->|No| Add0["count = 0"]
    Add1 --> Loop["Sum countWordsHelper(child) for all non-null children"]
    Add0 --> Loop
```

---

### 3. Challenge 2: Find All Words in a Trie (`findAllWords`)
- **Approach**: Pre-order DFS iterating child indices `0` to `25` (`'a'` to `'z'`) with a mutable `StringBuilder` and backtracking, which naturally yields all words in sorted lexicographical order.
- **Step-by-Step**:
  1. Initialize `result` list and an empty `StringBuilder`.
  2. At each node, if `node.isEndOfWord`, append `currentWord.toString()` to `result`.
  3. For `i = 0..25`, if `node.children[i] != null`, append `(char)('a' + i)`, recurse, then delete the last character to backtrack.
- **Time & Space Complexity**: Time $O(N_{\text{nodes}} \times 26)$, Space $O(L_{\max})$ recursion stack and buffer (excluding output list).

```mermaid
flowchart LR
    Start["Append char 'a'+i"] --> Recurse["DFS(children[i])"]
    Recurse -->|"If isEndOfWord"| Emit["Add currentWord to result"]
    Recurse --> Backtrack["Delete last char from StringBuilder"]
```

---

### 4. Challenge 3: Sort an Array of Strings using a Trie (`sortArrayUsingTrie`)
- **Approach**: Insert every string into a fresh `Trie` and call `findAllWords()`, leveraging the Trie's `'a'..'z'` child ordering to emit strings in alphabetical order without comparison sorting.
- **Step-by-Step**:
  1. Guard against `null` or empty input arrays.
  2. Insert all strings from `arr` into a new `Trie`.
  3. Return `trie.findAllWords()`.
- **Time & Space Complexity**: Time $O(N \cdot L)$ where $N$ is the number of words and $L$ is average word length; Space $O(N \cdot L)$ for the Trie.

```mermaid
flowchart LR
    In["Unsorted: ['zebra', 'apple', 'cat']"] --> Insert["Insert all into Trie"]
    Insert --> DFS["findAllWords() ('a'..'z' DFS)"]
    DFS --> Out["Sorted: ['apple', 'cat', 'zebra']"]
```

---

### 5. Challenge 4: Word Formation from a Dictionary (`isWordFormedFromTwo`)
- **Approach**: Index all dictionary words in a `Trie`, then test every split index `i` in `[1, target.length() - 1]` to check whether both `target[0..i)` and `target[i..L)` exist in the dictionary.
- **Step-by-Step**:
  1. Return `false` if `dict == null`, `target == null`, or `target.length() < 2`.
  2. Insert every word in `dict` into a `Trie`.
  3. For each split `i` from `1` to `target.length() - 1`, check `trie.search(prefix) && trie.search(suffix)` and return `true` on the first match.
- **Time & Space Complexity**: Time $O(\text{DictSize} \cdot L_{\text{dict}} + L_{\text{target}}^2)$, Space $O(\text{DictSize} \cdot L_{\text{dict}})$ for the Trie.

```mermaid
flowchart TD
    Dict["Build Trie from dict"] --> Split["Split target at index i = 1..L-1"]
    Split --> Check{"search(prefix) AND search(suffix)?"}
    Check -->|Yes| Found["Return true"]
    Check -->|No| Next["Try next split index i+1"]
```
