# Section 9: Hash Tables & Hashing Patterns Mastery Guide

Hash Tables map keys to values using a hashing function $h(k) \pmod m$ to achieve $O(1)$ average time complexity for lookups, insertions, and deletions.

---

## HashMap Internals & Collision Resolution

1. **Separate Chaining**: Buckets store linked lists (or red-black trees when bucket length $> 8$ in Java 8+ `HashMap`).
2. **Open Addressing**: Linear probing, quadratic probing, or double hashing within a flat array.
3. **Load Factor & Rehashing**: Default load factor $\alpha = 0.75$. When `size > capacity * 0.75`, bucket array capacity doubles.

---

## HashMap vs HashSet vs Trie

| Feature | `HashMap<K, V>` | `HashSet<E>` | `Trie` |
| :--- | :--- | :--- | :--- |
| **Data Stored** | Key-Value mappings | Unique Keys only (backed by dummy-value HashMap) | Hierarchical prefix tree of characters |
| **Lookup Time** | $O(1)$ average, $O(L)$ worst for long keys | $O(1)$ average | $O(L)$ deterministic |
| **Prefix Matching** | No (requires full scan) | No | Yes ($O(P)$ prefix lookup) |
| **Ordering** | Unordered (or insertion order via `LinkedHashMap`) | Unordered | Lexicographical order natural |

---

## Complete Problem Catalog in Java

1. **Challenge 1: Array Subset Check**: Verify if array $B$ is a subset of array $A$ using HashSet in $O(N + M)$ time.
2. **Challenge 2: Disjoint Arrays**: Verify if two arrays share zero common elements.
3. **Challenge 3: Symmetric Pairs in an Array**: Find pairs $(a, b)$ and $(b, a)$ in $O(n)$ time using HashMap.
4. **Challenge 4: Trace Complete Path of a Journey**: Reconstruct itinerary from start to finish given unordered (from, to) tickets.
5. **Challenge 5: Find Two Pairs with Equal Sum ($a + b = c + d$)**: Map pairwise sums to pair indices in $O(n^2)$ time and space.
6. **Challenge 6: Subarray with Sum Equal to 0**: Prefix sum set tracking.
7. **Challenge 7: First Non-Repeating Integer**: Frequency map / single-pass lookup.
8. **Challenge 8: Remove Duplicates from Linked List using Hashing**: Single-pass $O(n)$ deduplication.
9. **Challenge 9: Union and Intersection of Lists using Hashing**: Linear time operations.
10. **Challenge 10: Two Numbers that Add up to $N$**: Hash set complement lookup.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Key["Key"] -->|"hashCode() -> Bucket"| Table["Open Addressing / Chained Buckets O(1) Avg"]
    Table -->|"Two Sum / Group Anagrams / LRU"| Fast["Eliminate O(n^2) Nested Scans"]
```

---

## Problem-by-Problem Deep Dive

### 1. Array Subset Check (`isSubset`)
- **Approach**: Insert all elements of `arr1` into a `HashSet` for $O(1)$ average membership lookups, then iterate through `arr2` and verify every element is present.
- **Step-by-Step**:
  1. Return `true` immediately if `arr2` is `null` or empty; return `false` if `arr1` is `null`.
  2. Insert every element of `arr1` into `set`.
  3. For each element `x` in `arr2`, if `!set.contains(x)`, return `false`; otherwise return `true` after the loop.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n)$ where $n = |\text{arr1}|, m = |\text{arr2}|$.

```mermaid
flowchart LR
    A["arr1: 9, 4, 7, 1, -2"] -->|"Insert all"| S["HashSet {9, 4, 7, 1, -2}"]
    B["arr2: 7, 1, -2"] -->|"contains(x)?"| S
    S -->|"All found"| R["Return true"]
```

### 2. Disjoint Arrays Check (`isDisjoint`)
- **Approach**: Populate a `HashSet` with elements from `arr1`, then scan `arr2` and short-circuit with `false` as soon as any shared element is found.
- **Step-by-Step**:
  1. If either array is `null`, return `true`.
  2. Add all elements of `arr1` into `set`.
  3. Scan `arr2`; if `set.contains(x)` is `true`, return `false`. If the scan finishes without hits, return `true`.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n)$.

```mermaid
flowchart LR
    A["arr1: 1, 2, 3, 4"] -->|"Build"| S["HashSet {1, 2, 3, 4}"]
    B["arr2: 4, 5, 6"] -->|"Check 4"| S
    S -->|"Collision on 4"| F["Return false (Not Disjoint)"]
```

### 3. Symmetric Pairs in an Array (`findSymmetricPairs`)
- **Approach**: Store `(first -> second)` mappings in a `HashMap`. For each pair `(a, b)`, check if `b` already maps to `a`; if so, `(b, a)` is a symmetric match.
- **Step-by-Step**:
  1. Guard against `null` or empty `pairs` and initialize `map`.
  2. For each `[first, second]`, check `map.containsKey(second) && map.get(second) == first`.
  3. If true, append `[second, first]` to `result`; otherwise `map.put(first, second)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart TD
    P1["Pair (3, 4)"] -->|"Not in map -> put(3, 4)"| M["Map {3:4, 5:9}"]
    P2["Pair (4, 3)"] -->|"map.get(3) == 4?"| M
    M -->|"Match!"| Out["Result += [3, 4]"]
```

### 4. Trace Complete Path of a Journey (`traceJourney`)
- **Approach**: Build a reverse map `(Destination -> Departure)` to locate the unique starting city (the departure city with in-degree 0), then walk the forward `tickets` chain to the end.
- **Step-by-Step**:
  1. Return empty list if `tickets` is `null` or empty.
  2. Populate `reverseMap` with `(entry.getValue(), entry.getKey())`.
  3. Scan `tickets.keySet()` for the city absent from `reverseMap` keys (`start`).
  4. Walk `curr = tickets.get(curr)` until `null`, appending each city to `journey`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Rev["Reverse Map: Boston->NY, Texas->Boston, Missouri->Texas"] -->|"Missing key"| Start["Start = NewYork"]
    Start -->|"tickets.get"| B["Boston"]
    B -->|"tickets.get"| T["Texas"]
    T -->|"tickets.get"| M["Missouri"]
```

### 5. Find Two Pairs with Equal Sum (`findEqualSumPairs`)
- **Approach**: Enumerate all $\binom{n}{2}$ index pairs `(i, j)` and map each `sum = arr[i] + arr[j]` to its first seen `Pair(i, j)`. When a sum repeats, verify all four indices are distinct.
- **Step-by-Step**:
  1. Return empty list if `arr == null` or `arr.length < 4`.
  2. Iterate `i` from `0` to `n - 1` and `j` from `i + 1` to `n - 1`.
  3. Compute `sum = arr[i] + arr[j]`. If `sumMap` already has `sum` with `prev` sharing no indices with `(i, j)`, return both pairs; otherwise store `new Pair(i, j)`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(n^2)$.

```mermaid
flowchart LR
    P1["Pair (3, 7) -> sum 10"] -->|"Store indices (0, 2)"| Map["sumMap[10] = (0, 2)"]
    P2["Pair (1, 9) -> sum 10"] -->|"Lookup 10 & distinct indices"| Map
    Map -->|"Disjoint!"| Ans["Return [3,7] and [1,9]"]
```

### 6. Subarray with Sum Equal to 0 (`findZeroSumSubarray`)
- **Approach**: Maintain a running prefix sum in a `HashSet`. A zero-sum subarray exists if any element is `0`, the running prefix sum becomes `0`, or the current prefix sum was previously seen.
- **Step-by-Step**:
  1. Return `false` if `arr` is `null` or empty; initialize `prefixSums` and `currentSum = 0`.
  2. For each `x` in `arr`, add `x` to `currentSum`.
  3. If `x == 0 || currentSum == 0 || prefixSums.contains(currentSum)`, return `true`; else add `currentSum` to `prefixSums`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    E1["x=6 -> sum=6"] --> E2["x=4 -> sum=10"]
    E2 --> E3["x=-7 -> sum=3"]
    E3 --> E4["x=3 -> sum=6"]
    E4 -->|"6 already in prefixSums"| Hit["Subarray [4, -7, 3] sums to 0 -> true"]
```

### 7. First Non-Repeating Integer (`firstUnique`)
- **Approach**: Count element frequencies using a `LinkedHashMap` to preserve insertion order, then return the first key with a count of `1`.
- **Step-by-Step**:
  1. Return `-1` if `arr` is `null` or empty.
  2. Populate `counts` (`LinkedHashMap<Integer, Integer>`) with `counts.getOrDefault(x, 0) + 1`.
  3. Iterate `counts.entrySet()` in insertion order and return the first key where `entry.getValue() == 1`, or `-1` if none.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Arr["Input: 9, 2, 3, 2, 6, 6"] -->|"Count preserving order"| LHM["LinkedHashMap: 9->1, 2->2, 3->1, 6->2"]
    LHM -->|"First entry with value 1"| Res["Return 9"]
```

### 8. Remove Duplicates from Linked List (`removeDuplicates`)
- **Approach**: Traverse the linked list with `curr` and `prev` pointers while tracking seen node values in a `HashSet`. Bypass any node whose value is already in `seen`.
- **Step-by-Step**:
  1. Return `null` if `head == null`; initialize `seen`, `curr = head`, and `prev = null`.
  2. While `curr != null`, if `seen.contains(curr.val)`, set `prev.next = curr.next`.
  3. Otherwise add `curr.val` to `seen` and advance `prev = curr`; always advance `curr = curr.next`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    N1["Node(1)"] --> N2["Node(2) [seen]"]
    N2 -->|"Unlink duplicate Node(2)"| N3["Node(3)"]
    N3 --> Null["null"]
```

### 9. Union of Two Lists (`unionLists`)
- **Approach**: Insert all elements of `l1` followed by `l2` into a `LinkedHashSet` to deduplicate in $O(1)$ average time per element while preserving first-seen order.
- **Step-by-Step**:
  1. Initialize `set = new LinkedHashSet<>(l1)`.
  2. Call `set.addAll(l2)` so new elements are appended and duplicates are ignored.
  3. Return `new ArrayList<>(set)`.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n + m)$.

```mermaid
flowchart LR
    L1["l1: [1, 2, 3]"] -->|"addAll"| LHS["LinkedHashSet {1, 2, 3, 4, 5}"]
    L2["l2: [3, 4, 5]"] -->|"addAll (3 skipped)"| LHS
    LHS --> Out["ArrayList [1, 2, 3, 4, 5]"]
```

### 10. Intersection of Two Lists (`intersectLists`)
- **Approach**: Store `l1` in a `HashSet` for $O(1)$ lookups, then iterate `l2` and collect matching elements in a `LinkedHashSet` to avoid duplicate outputs.
- **Step-by-Step**:
  1. Build `set1 = new HashSet<>(l1)` and `result = new LinkedHashSet<>()`.
  2. For each `x` in `l2`, if `set1.contains(x)`, add `x` to `result`.
  3. Return `new ArrayList<>(result)`.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n + \min(n, m))$.

```mermaid
flowchart LR
    L1["l1: [1, 2, 3]"] -->|"Build"| S1["HashSet {1, 2, 3}"]
    L2["l2: [2, 3, 4]"] -->|"Filter via set1"| Res["LinkedHashSet {2, 3}"]
    Res --> Out["ArrayList [2, 3]"]
```

### 11. Two Numbers That Add Up to Target (`twoSumHashing`)
- **Approach**: Single-pass `HashMap` complement lookup. For each `arr[i]`, check if `target - arr[i]` has already been seen; if not, record `arr[i] -> i`.
- **Step-by-Step**:
  1. Return `new int[0]` if `arr == null || arr.length < 2`.
  2. Loop `i` from `0` to `arr.length - 1` and compute `complement = target - arr[i]`.
  3. If `map.containsKey(complement)`, return `{complement, arr[i]}`; otherwise `map.put(arr[i], i)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    A["i=0: val=2, need=7"] -->|"Miss -> put(2, 0)"| M["Map {2: 0}"]
    B["i=1: val=7, need=2"] -->|"Hit! 2 in Map"| Ans["Return [2, 7]"]
```
