# Section 2: Array Mastery & Pattern Guide

Arrays are contiguous memory blocks offering $O(1)$ random access by index. Array questions test your mastery over two pointers, sliding window, prefix sums, binary search variants, in-place index manipulation, and cyclic sort.

---

## Key Array Patterns & Interview Cheat Sheet

| Pattern | When to Use | Typical Time / Space | Example Problems |
| :--- | :--- | :--- | :--- |
| **Two Pointers** (Opposite Ends) | Sorted array, searching pairs, palindromes, squaring sorted array | $O(n)$ / $O(1)$ | Two Sum II, 3Sum, Squaring Sorted Array, Container with Most Water |
| **Fast & Slow Pointers** | In-place removal, cycle detection, partitioning | $O(n)$ / $O(1)$ | Remove Even, Remove Duplicates, Move Zeros |
| **Sliding Window** (Fixed / Dynamic) | Contiguous subarrays, max/min sum of size $K$, distinct elements | $O(n)$ / $O(1)$ to $O(k)$ | Max in Sliding Window, Max Sum Subarray Size K, Smallest Subarray > S |
| **Prefix & Suffix Products / Sums** | Subarray sums, products without division | $O(n)$ / $O(n)$ or $O(1)$ | Product of Array Except Self, Subarray Sum Equals K |
| **Kadane's Algorithm** | Maximum contiguous subarray sum | $O(n)$ / $O(1)$ | Max Sum Subarray, Maximum Product Subarray |
| **Modified Binary Search** | Sorted or rotated arrays, boundary discovery | $O(\log n)$ / $O(1)$ | Search in Rotated Array, Low/High Index, Bitonic Maximum |
| **Cyclic Sort** | Numbers in range $[1 \dots n]$ or $[0 \dots n]$ | $O(n)$ / $O(1)$ | Find Missing Number, Find Duplicate, Cyclic Sort |
| **Interval Merging** | Overlapping ranges, scheduling, calendar conflicts | $O(n \log n)$ / $O(n)$ | Merge Overlapping Intervals, Insert Interval |

---

## Detailed Index of Challenges Covered in Java

### Part 1: Core Array Operations & Challenges 1–11
1. **2D Array Operations**: Traversal, Row/Col Sums, Transpose, Matrix Rotation.
2. **Challenge 1: Remove Even Integers**: In-place filtering and stream-based methods.
3. **Challenge 2: Merge Two Sorted Arrays**: In-place backwards merging and auxiliary array technique.
4. **Challenge 3: Find Two Numbers that Add up to $n$**: Hash set ($O(n)$ time) vs Two-pointer on sorted array.
5. **Challenge 4: Product of Array Except Self**: Two-pass prefix & suffix products without division in $O(n)$ time & $O(1)$ auxiliary space.
6. **Challenge 5: Find Minimum Value in Array**: Linear scan & boundary validation.
7. **Challenge 6: First Non-Repeating Integer**: Frequency map / single-pass array counting.
8. **Challenge 7: Find Second Maximum Value**: Single pass tracking $O(n)$ without full sorting.
9. **Challenge 8: Right Rotate Array by One Index / K Indices**: Reversal algorithm ($O(n)$ time, $O(1)$ space).
10. **Challenge 9: Re-arrange Positive & Negative Values**: Partitioning two-pointer strategy.
11. **Challenge 10: Rearrange Sorted Array in Max/Min Form**: Modulo arithmetic encoding trick in $O(1)$ extra space.
12. **Challenge 11: Maximum Sum Subarray (Kadane's Algorithm)**: Dynamic programming state machine $O(n)$ time.

### Part 2: Search, Windows, Intervals & Sorting
13. **Binary Search on Sorted Array**: Standard iterative & recursive implementations avoiding integer overflow.
14. **Find Maximum in Sliding Window**: Monotonic Double-Ended Queue (Deque) in $O(n)$ time.
15. **Search a Rotated Array**: Modified binary search identifying sorted half.
16. **Find Smallest Common Number in 3 Sorted Arrays**: 3-pointer simultaneous traversal in $O(n_1 + n_2 + n_3)$.
17. **Find Low/High Index of an Element**: Lower bound / Upper bound binary search.
18. **Move All Zeros to Beginning / End**: In-place two pointer swap.
19. **Stock Buy Sell to Maximize Profit**: One pass minimum price tracking (Valley-Peak).
20. **Merge Overlapping Intervals**: Sorting by start time + linear interval expansion.
21. **QuickSort Algorithm**: Lomuto and Hoare partitioning with $O(n \log n)$ average time.

### Part 3: Advanced Sliding Window, Cyclic Sort & Subsets
22. **Cyclic Sort**: Place elements at their correct index $A[i] = A[A[i]-1]$ in $O(n)$ time.
23. **Maximum Sum Subarray of Size K**: Fixed-size sliding window.
24. **Smallest Subarray With a Greater Sum**: Dynamic expandable & contractible sliding window.
25. **Squaring a Sorted Array**: Two pointers from both ends ($O(n)$ time).
26. **Subsets (Power Set)**: Cascading / Backtracking $O(n \cdot 2^n)$.
27. **Subsets With Duplicates**: Handling duplicate elements by skipping identical adjacent elements.
28. **Order-Agnostic Binary Search**: Ascending vs descending autodetection.
29. **Bitonic Array Maximum**: Peak finding in mountain arrays via binary search.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Arr["Array Problem"] --> P1["Sliding Window (Subarray Sum / Window)"]
    Arr --> P2["Two Pointers (Sorted Pair / Partition)"]
    Arr --> P3["Prefix Sum + HashMap (Subarray == K)"]
    Arr --> P4["Cyclic Sort / Dutch Flag / Binary Search"]
```

---

## Problem-by-Problem Deep Dive

### 1. 2D Array Operations (`get2DMatrixRowSums`)
- **Approach**: Row-major traversal iterating over every row and summing its column elements into a `rowSums` array.
- **Step-by-Step**:
  1. Validate that the matrix is non-null and has at least one row and column.
  2. Allocate `rowSums` of length `rows`.
  3. For each row `r`, accumulate `matrix[r][c]` across all `c` and store in `rowSums[r]`.
- **Time & Space Complexity**: Time $O(R \cdot C)$, Space $O(1)$ auxiliary (excluding the output array of size $R$).

```mermaid
flowchart LR
    M1["Row r = 0..R-1"] --> M2["Sum cols c = 0..C-1"]
    M2 --> M3["Store rowSums[r]"]
```

---

### 2. Challenge 1: Remove Even Integers (`removeEven`)
- **Approach**: Two-pass filter that counts odd integers first to allocate an exact-sized array, then copies odd values while preserving relative order.
- **Step-by-Step**:
  1. Return empty array if `arr` is null.
  2. Count elements where `x % 2 != 0`.
  3. Allocate `result[oddCount]` and copy each odd element sequentially.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$ for the output array.

```mermaid
flowchart LR
    RE1["Pass 1: Count odd elements"] --> RE2["Allocate result[oddCount]"]
    RE2 --> RE3["Pass 2: Copy x % 2 != 0 in order"]
```

---

### 3. Challenge 2: Merge Two Sorted Arrays (`mergeSortedArrays`)
- **Approach**: Standard two-pointer merge comparing heads of `arr1` and `arr2` and appending the smaller element.
- **Step-by-Step**:
  1. Handle null inputs and allocate `merged[n + m]`.
  2. While `i < n` and `j < m`, copy the smaller of `arr1[i]` and `arr2[j]`.
  3. Drain any leftover elements from `arr1` or `arr2`.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n + m)$.

```mermaid
flowchart TD
    MS1["Compare arr1[i] vs arr2[j]"] --> MS2["arr1[i] <= arr2[j]: take arr1[i], i++"]
    MS1 --> MS3["arr1[i] > arr2[j]: take arr2[j], j++"]
    MS2 --> MS4["Drain remaining elements"]
    MS3 --> MS4
```

---

### 4. Challenge 3: Find Two Numbers that Add up to `target` (`findSum`)
- **Approach**: Single-pass `HashSet` complement lookup checking if `target - num` was already visited.
- **Step-by-Step**:
  1. Return empty array if `arr` has fewer than 2 elements.
  2. For each `num`, compute `complement = target - num`.
  3. If `seen` contains `complement`, return `{complement, num}`; otherwise add `num` to `seen`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    TS1["For each num"] --> TS2["complement = target - num"]
    TS2 --> TS3{"seen.contains(complement)?"}
    TS3 -- "Yes" --> TS4["Return pair"]
    TS3 -- "No" --> TS5["seen.add(num)"]
```

---

### 5. Challenge 4: Product of Array Except Self (`findProduct`)
- **Approach**: Two-pass prefix and suffix product accumulation without using division.
- **Step-by-Step**:
  1. Return empty array if `arr` is null or empty.
  2. Pass 1 (left-to-right): store running `prefix` product in `result[i]`, then multiply `prefix *= arr[i]`.
  3. Pass 2 (right-to-left): multiply `result[i] *= suffix`, then update `suffix *= arr[i]`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ auxiliary (excluding output array).

```mermaid
flowchart LR
    P1["Pass 1 (L->R): result[i] = prefix"] --> P2["Pass 2 (R->L): result[i] *= suffix"]
    P2 --> P3["Output: product except self"]
```

---

### 6. Challenge 5: Find Minimum Value in Array (`findMinimum`)
- **Approach**: Single linear scan tracking the running minimum initialized to `arr[0]`.
- **Step-by-Step**:
  1. Throw `IllegalArgumentException` if `arr` is null or empty.
  2. Initialize `min = arr[0]`.
  3. Compare each `arr[i]` (`i = 1..n-1`) and update `min` if smaller.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    MN1["min = arr[0]"] --> MN2["Scan i = 1..n-1"]
    MN2 --> MN3["if arr[i] < min: min = arr[i]"]
```

---

### 7. Challenge 6: First Non-Repeating Integer (`findFirstUnique`)
- **Approach**: `LinkedHashMap` frequency counter preserving insertion order, followed by a scan for the first entry with count `1`.
- **Step-by-Step**:
  1. Return `-1` if `arr` is null or empty.
  2. Populate `LinkedHashMap<Integer, Integer>` with element counts.
  3. Iterate entries in insertion order and return the first key with value `1`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    FU1["Count frequencies in LinkedHashMap"] --> FU2["Iterate entries in insertion order"]
    FU2 --> FU3["Return first key with count == 1"]
```

---

### 8. Challenge 7: Find Second Maximum Value (`findSecondMaximum`)
- **Approach**: Single-pass scan maintaining `max` and strictly distinct `secondMax`.
- **Step-by-Step**:
  1. Throw `IllegalArgumentException` if `arr.length < 2`.
  2. Initialize `max` and `secondMax` to `Integer.MIN_VALUE`.
  3. If `x > max`, shift `secondMax = max; max = x`. Else if `x > secondMax && x != max`, update `secondMax = x`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart TD
    SM1["Read x"] --> SM2{"x > max?"}
    SM2 -- "Yes" --> SM3["secondMax = max, max = x"]
    SM2 -- "No" --> SM4{"x > secondMax and x != max?"}
    SM4 -- "Yes" --> SM5["secondMax = x"]
```

---

### 9. Challenge 8: Right Rotate Array by K Indices (`rotateArrayByK`)
- **Approach**: Three-step in-place array reversal algorithm.
- **Step-by-Step**:
  1. Normalize `k = k % n` (and handle negative `k`).
  2. Reverse the entire array `[0, n - 1]`.
  3. Reverse `[0, k - 1]` and then `[k, n - 1]`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ in-place.

```mermaid
flowchart LR
    RK1["Reverse [0..n-1]"] --> RK2["Reverse [0..k-1]"]
    RK2 --> RK3["Reverse [k..n-1]"]
```

---

### 10. Challenge 9: Re-arrange Positive & Negative Values (`reArrangePosNeg`)
- **Approach**: In-place Lomuto-style partitioning moving negative values to the front boundary `j`.
- **Step-by-Step**:
  1. Initialize partition pointer `j = 0`.
  2. Scan `i = 0..n-1`; whenever `arr[i] < 0`, swap `arr[i]` with `arr[j]` and increment `j`.
  3. All negatives end up before index `j`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ in-place.

```mermaid
flowchart LR
    PN1["j = 0, scan i = 0..n-1"] --> PN2{"arr[i] < 0?"}
    PN2 -- "Yes" --> PN3["Swap arr[i] and arr[j], j++"]
    PN2 -- "No" --> PN4["Continue scan"]
```

---

### 11. Challenge 10: Rearrange Sorted Array in Max/Min Form (`maxMinRearrange`)
- **Approach**: Modulo arithmetic in-place encoding using `maxElem = arr[n - 1] + 1` to store both old and new values in each slot.
- **Step-by-Step**:
  1. Set `maxElem = arr[n - 1] + 1`, `maxIdx = n - 1`, `minIdx = 0`.
  2. For even `i`, add `(arr[maxIdx--] % maxElem) * maxElem`; for odd `i`, add `(arr[minIdx++] % maxElem) * maxElem`.
  3. Divide every element by `maxElem` to decode final values.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ auxiliary.

```mermaid
flowchart LR
    MM1["Set maxElem = arr[n-1] + 1"] --> MM2["Encode: arr[i] += (target % maxElem) * maxElem"]
    MM2 --> MM3["Decode: arr[i] /= maxElem"]
```

---

### 12. Challenge 11: Maximum Sum Subarray / Kadane's Algorithm (`findMaxSubArray`)
- **Approach**: 1D dynamic programming deciding at each index whether to extend the running subarray or restart at `arr[i]`.
- **Step-by-Step**:
  1. Initialize `currentMax = arr[0]` and `globalMax = arr[0]`.
  2. For `i = 1..n-1`, compute `currentMax = max(arr[i], currentMax + arr[i])`.
  3. Update `globalMax = max(globalMax, currentMax)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    KA1["currentMax = arr[0], globalMax = arr[0]"] --> KA2["currentMax = max(arr[i], currentMax + arr[i])"]
    KA2 --> KA3["globalMax = max(globalMax, currentMax)"]
```

---

### 13. Binary Search on Sorted Array (`binarySearch`)
- **Approach**: Iterative binary search halving `[low, high]` using overflow-safe midpoint calculation.
- **Step-by-Step**:
  1. Set `low = 0`, `high = arr.length - 1`.
  2. Compute `mid = low + (high - low) / 2`.
  3. Return `mid` on match; shift `low = mid + 1` if `arr[mid] < target`, else `high = mid - 1`.
- **Time & Space Complexity**: Time $O(\log n)$, Space $O(1)$.

```mermaid
flowchart TD
    BS1["mid = low + (high - low) / 2"] --> BS2{"arr[mid] vs target"}
    BS2 -- "==" --> BS3["Return mid"]
    BS2 -- "<" --> BS4["low = mid + 1"]
    BS2 -- ">" --> BS5["high = mid - 1"]
```

---

### 14. Find Maximum in Sliding Window (`maxSlidingWindow`)
- **Approach**: Monotonic decreasing `Deque` storing indices so the front always holds the maximum of the current window.
- **Step-by-Step**:
  1. Evict front indices outside `[i - k + 1, i]`.
  2. Pop back indices whose values are smaller than `nums[i]`.
  3. Push `i` to back; when `i >= k - 1`, record `nums[deque.peekFirst()]`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(k)$.

```mermaid
flowchart LR
    SW1["Evict expired front (< i - k + 1)"] --> SW2["Pop smaller back (< nums[i])"]
    SW2 --> SW3["Push i to back"]
    SW3 --> SW4["Front = window max"]
```

---

### 15. Search a Rotated Sorted Array (`searchRotatedArray`)
- **Approach**: Modified binary search leveraging the invariant that at least one half around `mid` is strictly sorted.
- **Step-by-Step**:
  1. Check if `arr[mid] == target`.
  2. If `arr[low] <= arr[mid]`, left half is sorted: check if `target` lies in `[arr[low], arr[mid])`.
  3. Otherwise right half is sorted: check if `target` lies in `(arr[mid], arr[high]]`.
- **Time & Space Complexity**: Time $O(\log n)$, Space $O(1)$.

```mermaid
flowchart TD
    SR1{"arr[low] <= arr[mid]?"} -- "Yes (Left Sorted)" --> SR2["Target in [low..mid)?"]
    SR1 -- "No (Right Sorted)" --> SR3["Target in (mid..high]?"]
```

---

### 16. Find Smallest Common Number in 3 Sorted Arrays (`findSmallestCommonNumber`)
- **Approach**: Three-pointer simultaneous traversal advancing whichever pointer(s) point to the minimum of the three current values.
- **Step-by-Step**:
  1. Initialize `i = 0, j = 0, k = 0`.
  2. If `a[i] == b[j] && b[j] == c[k]`, return `a[i]`.
  3. Compute `minVal = min(a[i], b[j], c[k])` and increment any pointer equal to `minVal`.
- **Time & Space Complexity**: Time $O(n_1 + n_2 + n_3)$, Space $O(1)$.

```mermaid
flowchart LR
    SC1["Compare a[i], b[j], c[k]"] --> SC2{"All equal?"}
    SC2 -- "Yes" --> SC3["Return common value"]
    SC2 -- "No" --> SC4["Advance pointer(s) at minVal"]
```

---

### 17. Find Low/High Index of an Element (`findLowIndex`, `findHighIndex`)
- **Approach**: Lower-bound and upper-bound binary searches that continue narrowing left or right even after finding a match.
- **Step-by-Step**:
  1. For `findLowIndex`: when `arr[mid] >= target`, record `mid` if equal and set `high = mid - 1`.
  2. For `findHighIndex`: when `arr[mid] <= target`, record `mid` if equal and set `low = mid + 1`.
  3. Return the recorded boundary index or `-1`.
- **Time & Space Complexity**: Time $O(\log n)$, Space $O(1)$.

```mermaid
flowchart LR
    LH1["arr[mid] == target"] --> LH2["Low: record mid, high = mid - 1"]
    LH1 --> LH3["High: record mid, low = mid + 1"]
```

---

### 18. Move All Zeros to Beginning (`moveZerosToBeginning`)
- **Approach**: Backward two-pointer compaction copying non-zero elements from right to left, then filling the prefix with zeros.
- **Step-by-Step**:
  1. Set `writeIdx = arr.length - 1`.
  2. Scan `readIdx` from `arr.length - 1` down to `0`; copy non-zero values to `arr[writeIdx--]`.
  3. Fill indices `0..writeIdx` with `0`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ in-place.

```mermaid
flowchart LR
    MZ1["Scan R->L: copy non-zeros to writeIdx--"] --> MZ2["Fill remaining [0..writeIdx] with 0"]
```

---

### 19. Stock Buy Sell to Maximize Profit (`maxStockProfit`)
- **Approach**: Single-pass Valley-Peak greedy scan tracking the minimum buy price seen so far and best profit.
- **Step-by-Step**:
  1. Initialize `minPrice = prices[0]`, `maxProfit = 0`.
  2. For each day `i`, update `maxProfit = max(maxProfit, prices[i] - minPrice)`.
  3. Update `minPrice = min(minPrice, prices[i])`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    SB1["Track minPrice"] --> SB2["maxProfit = max(maxProfit, price - minPrice)"]
    SB2 --> SB3["minPrice = min(minPrice, price)"]
```

---

### 20. Merge Overlapping Intervals (`mergeIntervals`)
- **Approach**: Sort intervals by `start`, then linearly merge overlapping intervals by extending `current.end`.
- **Step-by-Step**:
  1. Sort `intervals` by `a.start`.
  2. Initialize `current = intervals.get(0)`.
  3. If `next.start <= current.end`, set `current.end = max(current.end, next.end)`; else emit `current` and advance `current = next`.
- **Time & Space Complexity**: Time $O(n \log n)$, Space $O(n)$.

```mermaid
flowchart TD
    MI1["Sort by start"] --> MI2{"next.start <= current.end?"}
    MI2 -- "Yes" --> MI3["current.end = max(current.end, next.end)"]
    MI2 -- "No" --> MI4["Add current to output, current = next"]
```

---

### 21. QuickSort Algorithm (`quickSort`)
- **Approach**: Divide-and-conquer sorting using in-place Lomuto partitioning around `pivot = arr[high]`.
- **Step-by-Step**:
  1. Base case: stop when `low >= high`.
  2. Partition `[low, high]` around `arr[high]` and get `pIndex`.
  3. Recursively sort `[low, pIndex - 1]` and `[pIndex + 1, high]`.
- **Time & Space Complexity**: Time $O(n \log n)$ average / $O(n^2)$ worst, Space $O(\log n)$ call stack.

```mermaid
flowchart TD
    QS1["Select pivot = arr[high]"] --> QS2["Lomuto partition -> pIndex"]
    QS2 --> QS3["quickSort(low, pIndex - 1)"]
    QS2 --> QS4["quickSort(pIndex + 1, high)"]
```

---

### 22. Cyclic Sort (`cyclicSort`)
- **Approach**: In-place sort placing each number `x` in `[1..n]` at its target index `x - 1`.
- **Step-by-Step**:
  1. Start at `i = 0`.
  2. Compute `correctIndex = nums[i] - 1`; if `nums[i]` is in range and `nums[i] != nums[correctIndex]`, swap them.
  3. Otherwise increment `i++`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$ in-place.

```mermaid
flowchart TD
    CS1["correctIndex = nums[i] - 1"] --> CS2{"nums[i] != nums[correctIndex]?"}
    CS2 -- "Yes" --> CS3["Swap nums[i] and nums[correctIndex]"]
    CS2 -- "No" --> CS4["i++"]
```

---

### 23. Maximum Sum Subarray of Size K (`findMaxSumSubArrayOfSizeK`)
- **Approach**: Fixed-size sliding window maintaining the sum of `k` contiguous elements.
- **Step-by-Step**:
  1. Add `arr[windowEnd]` to `windowSum`.
  2. Once `windowEnd >= k - 1`, update `maxSum = max(maxSum, windowSum)`.
  3. Subtract `arr[windowStart++]` to slide the window forward.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    FK1["Add arr[windowEnd]"] --> FK2["windowEnd >= k - 1: update maxSum"]
    FK2 --> FK3["Subtract arr[windowStart++]"]
```

---

### 24. Smallest Subarray With a Greater Sum (`findMinSubArrayLen`)
- **Approach**: Dynamic sliding window expanding right until `windowSum >= S`, then contracting left to minimize length.
- **Step-by-Step**:
  1. Add `arr[windowEnd]` to `windowSum`.
  2. While `windowSum >= S`, update `minLength = min(minLength, windowEnd - windowStart + 1)` and subtract `arr[windowStart++]`.
  3. Return `minLength` (or `0` if never reached).
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    SS1["Expand windowEnd: sum += arr[windowEnd]"] --> SS2{"sum >= S?"}
    SS2 -- "Yes" --> SS3["Update minLength, shrink windowStart++"]
    SS3 --> SS2
```

---

### 25. Squaring a Sorted Array (`makeSquares`)
- **Approach**: Opposite-end two pointers comparing squared magnitudes and filling the result from back to front.
- **Step-by-Step**:
  1. Set `left = 0`, `right = n - 1`, `highestSquareIdx = n - 1`.
  2. Compare `arr[left]^2` vs `arr[right]^2`.
  3. Place the larger square at `squares[highestSquareIdx--]` and advance that pointer inward.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    SQ1["Compare arr[left]^2 vs arr[right]^2"] --> SQ2["Write larger square at highestSquareIdx--"]
    SQ2 --> SQ3["Move winning pointer inward"]
```

---

### 26. Subsets / Power Set (`findSubsets`)
- **Approach**: Iterative BFS/cascading expansion cloning all existing subsets and appending each new number.
- **Step-by-Step**:
  1. Initialize `subsets` with the empty list `[]`.
  2. For each `currentNumber` in `nums`, snapshot `n = subsets.size()`.
  3. Clone each of the `n` existing subsets, append `currentNumber`, and add to `subsets`.
- **Time & Space Complexity**: Time $O(n \cdot 2^n)$, Space $O(n \cdot 2^n)$.

```mermaid
flowchart LR
    PS1["Start: [[]]"] --> PS2["Add 1: [[], [1]]"]
    PS2 --> PS3["Add 3: [[], [1], [3], [1,3]]"]
```

---

### 27. Subsets With Duplicates (`findSubsetsWithDuplicates`)
- **Approach**: Sort `nums` first so duplicates are adjacent; when encountering a duplicate, only extend subsets created in the immediately preceding step.
- **Step-by-Step**:
  1. Sort `nums` and seed `subsets` with `[]`.
  2. If `i > 0 && nums[i] == nums[i - 1]`, set `startIndex = endIndex + 1`; else `startIndex = 0`.
  3. Update `endIndex = subsets.size() - 1` and clone/append `nums[i]` for `j` in `[startIndex, endIndex]`.
- **Time & Space Complexity**: Time $O(n \cdot 2^n)$, Space $O(n \cdot 2^n)$.

```mermaid
flowchart TD
    SD1["Sort nums"] --> SD2{"nums[i] == nums[i-1]?"}
    SD2 -- "Yes" --> SD3["startIndex = prevEndIndex + 1"]
    SD2 -- "No" --> SD4["startIndex = 0"]
    SD3 --> SD5["Extend subsets[startIndex..endIndex]"]
    SD4 --> SD5
```

---

### 28. Order-Agnostic Binary Search (`orderAgnosticBinarySearch`)
- **Approach**: Autodetect ascending vs descending order from `arr[start] <= arr[end]`, then branch comparisons accordingly.
- **Step-by-Step**:
  1. Compare `arr[0]` and `arr[n - 1]` to set `isAscending`.
  2. Compute `mid = start + (end - start) / 2`; return `mid` on match.
  3. Narrow `[start, end]` using ascending or descending inequality.
- **Time & Space Complexity**: Time $O(\log n)$, Space $O(1)$.

```mermaid
flowchart TD
    OA1["isAscending = arr[start] <= arr[end]"] --> OA2["Compare target vs arr[mid]"]
    OA2 -- "Ascending" --> OA3["target < arr[mid] -> end = mid - 1"]
    OA2 -- "Descending" --> OA4["target > arr[mid] -> end = mid - 1"]
```

---

### 29. Bitonic Array Maximum (`findMaxInBitonicArray`)
- **Approach**: Binary search comparing `arr[mid]` with `arr[mid + 1]` to locate the mountain peak.
- **Step-by-Step**:
  1. Initialize `start = 0`, `end = arr.length - 1`.
  2. While `start < end`, compute `mid`. If `arr[mid] > arr[mid + 1]`, peak is at `mid` or left (`end = mid`); else peak is right (`start = mid + 1`).
  3. Return `arr[start]` when `start == end`.
- **Time & Space Complexity**: Time $O(\log n)$, Space $O(1)$.

```mermaid
flowchart TD
    BA1["Compare arr[mid] vs arr[mid + 1]"] --> BA2{"arr[mid] > arr[mid + 1]?"}
    BA2 -- "Yes (Descending)" --> BA3["end = mid"]
    BA2 -- "No (Ascending)" --> BA4["start = mid + 1"]
    BA3 --> BA5["Converge at start == end (Peak)"]
    BA4 --> BA5
```
