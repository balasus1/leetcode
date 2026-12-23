# Section 8: Heaps & Priority Queues Mastery Guide

A **Heap** is a complete binary tree serialized in a 1D array where every parent node satisfies the **Heap-Order Property**:
- **Min-Heap**: $\text{Parent} \le \text{Children}$ (Root is global minimum).
- **Max-Heap**: $\text{Parent} \ge \text{Children}$ (Root is global maximum).

---

## Array Representation Index Invariants (0-Indexed)

For any node at index $i$:
- **Parent Index**: $\lfloor (i - 1) / 2 \rfloor$
- **Left Child Index**: $2i + 1$
- **Right Child Index**: $2i + 2$
- **Last Non-Leaf Node**: $\lfloor n/2 \rfloor - 1$

---

## Heap Operation Complexities & Cheat Sheet

| Operation | Description | Time Complexity | Auxiliary Space |
| :--- | :--- | :--- | :--- |
| **`peek()` / `findMin()` / `findMax()`** | Inspect root element | $O(1)$ | $O(1)$ |
| **`insert(val)` / `heapifyUp()`** | Sift up to restore heap invariant | $O(\log n)$ | $O(1)$ |
| **`poll()` / `extractMin()` / `heapifyDown()`** | Replace root with last element and sift down | $O(\log n)$ | $O(1)$ |
| **`buildHeap()` / Array Heapify** | Bottom-up heapify from last non-leaf node down to 0 | $O(n)$ ! | $O(1)$ in-place |
| **Convert Max-Heap to Min-Heap** | In-place min-heapify starting from $\lfloor n/2 \rfloor - 1$ down to 0 | $O(n)$ | $O(1)$ in-place |
| **Top K Largest Elements** | Size-$K$ Min-Heap | $O(n \log k)$ | $O(k)$ |
| **Top K Smallest Elements** | Size-$K$ Max-Heap | $O(n \log k)$ | $O(k)$ |

---

## Complete Problem Catalog in Java

1. **Max-Heap Implementation**: `insert`, `poll`, `peek`, `heapifyUp`, `heapifyDown`.
2. **Min-Heap Implementation**: Array-based complete min-heap with dynamic resizing.
3. **Challenge 1: Convert a Max-Heap to a Min-Heap**: In-place $O(n)$ min-heapify algorithm.
4. **Challenge 2: Find the K Smallest Elements in an Array**: $O(n \log k)$ using Max-Heap of size $K$.
5. **Challenge 3: Find the K Largest Elements in an Array**: $O(n \log k)$ using Min-Heap of size $K$.
6. **Heap Interview Questions & Tradeoffs**: Heap Sort vs QuickSort vs MergeSort, Median of a Data Stream (Two Heaps).

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Stream["Unsorted Stream (N Elements)"] -->|"Top-K Largest: Maintain MinHeap of size K"| Heap["Binary Heap Array
parent = (i-1)/2, left = 2i+1, right = 2i+2"]
    Heap -->|"O(log K) Push/Pop"| TopK["Top-K / K-Way Merge / Median Two Heaps"]
```

---

## Problem-by-Problem Deep Dive

### 1. Min-Heap Implementation (`MinHeap`)
- **Approach**: Maintain a complete binary tree in a dynamically resizing `int[]` array where every parent is less than or equal to its children (`heap[parent] <= heap[child]`).
- **Step-by-Step**:
  1. `insert(val)`: Double array capacity if full, place `val` at `heap[size]`, call `heapifyUp(size)` swapping with `parent = (i - 1) / 2` while `heap[i] < heap[parent]`, and increment `size`.
  2. `poll()`: Save `heap[0]`, move `heap[size - 1]` to `heap[0]`, decrement `size`, and call `heapifyDown(0)` swapping with the smaller child while `heap[i] > heap[smallest]`.
  3. `peek()`: Return `heap[0]` in $O(1)$.
- **Time & Space Complexity**: Time $O(\log n)$ for `insert`/`poll`, $O(1)$ for `peek`/`size`/`isEmpty`; Space $O(n)$ for the backing array.

```mermaid
flowchart TD
    Insert["insert(val) at index size"] --> Up["heapifyUp: swap with (i-1)/2 while heap[i] < heap[parent]"]
    Poll["poll(): move heap[size-1] to root"] --> Down["heapifyDown: swap with smaller child while heap[i] > heap[smallest]"]
```

---

### 2. Max-Heap Implementation (`MaxHeap`)
- **Approach**: Mirror of `MinHeap` in a dynamically resizing `int[]` array where every parent is greater than or equal to its children (`heap[parent] >= heap[child]`), keeping the global maximum at index `0`.
- **Step-by-Step**:
  1. `insert(val)`: Grow array if full, append `val` at `size`, sift up while `heap[i] > heap[parent]`, and increment `size`.
  2. `poll()`: Save `heap[0]`, move `heap[size - 1]` to index `0`, decrement `size`, and sift down swapping with the larger child while `heap[i] < heap[largest]`.
  3. `peek()`: Return `heap[0]` in $O(1)$.
- **Time & Space Complexity**: Time $O(\log n)$ for `insert`/`poll`, $O(1)$ for `peek`/`size`; Space $O(n)$ for the backing array.

```mermaid
flowchart TD
    Insert["insert(val) at index size"] --> Up["heapifyUp: swap with (i-1)/2 while heap[i] > heap[parent]"]
    Poll["poll(): move heap[size-1] to root"] --> Down["heapifyDown: swap with larger child while heap[i] < heap[largest]"]
```

---

### 3. Challenge 1: Convert a Max-Heap to a Min-Heap (`convertMaxToMinHeap`)
- **Approach**: Ignore the existing max-heap ordering and apply Floyd's bottom-up `minHeapifyDown` starting from the last non-leaf node `(n / 2) - 1` down to index `0`.
- **Step-by-Step**:
  1. Guard against `null` or arrays of length $\le 1$.
  2. Loop `i` from `(n / 2) - 1` down to `0`.
  3. At each `i`, compare `arr[i]` with `left = 2i + 1` and `right = 2i + 2`; if a child is smaller, swap and recurse down that child's index.
- **Time & Space Complexity**: Time $O(n)$ (sum of heights across all nodes converges to linear), Space $O(\log n)$ recursion stack for `minHeapifyDown` ($O(1)$ auxiliary heap space).

```mermaid
flowchart LR
    Arr["Max-Heap: [9, 4, 7, 1, -2, 6, 5]"] -->|"i = 2..0: minHeapifyDown"| Min["Min-Heap: [-2, 1, 5, 4, 9, 6, 7]"]
```

---

### 4. Challenge 2: Find the K Smallest Elements (`findKSmallest`)
- **Approach**: Maintain a bounded **Max-Heap** of capacity `k`. Because the root of the Max-Heap is the largest of the `k` kept elements, evicting the root whenever `size > k` guarantees only the `k` smallest elements survive.
- **Step-by-Step**:
  1. Initialize `PriorityQueue<Integer>(Collections.reverseOrder())`.
  2. Offer each element `x` from `arr`; if `maxHeap.size() > k`, call `maxHeap.poll()`.
  3. Pop the `k` remaining elements into `result` from index `k - 1` down to `0`.
- **Time & Space Complexity**: Time $O(n \log k)$, Space $O(k)$ for the heap.

```mermaid
flowchart TD
    Stream["For each x in arr"] --> Offer["maxHeap.offer(x)"]
    Offer --> Check{"size > k?"}
    Check -->|Yes| Evict["maxHeap.poll() evicts largest"]
    Check -->|No| Next["Continue"]
    Evict --> Next
```

---

### 5. Challenge 3: Find the K Largest Elements (`findKLargest`)
- **Approach**: Maintain a bounded **Min-Heap** of capacity `k`. Because the root of the Min-Heap is the smallest of the `k` kept elements, evicting the root whenever `size > k` leaves only the `k` largest elements in the heap.
- **Step-by-Step**:
  1. Initialize a standard `PriorityQueue<Integer>()` (Min-Heap).
  2. Offer each element `x` from `arr`; if `minHeap.size() > k`, call `minHeap.poll()`.
  3. Pop the `k` remaining elements into `result`.
- **Time & Space Complexity**: Time $O(n \log k)$, Space $O(k)$ for the heap.

```mermaid
flowchart TD
    Stream["For each x in arr"] --> Offer["minHeap.offer(x)"]
    Offer --> Check{"size > k?"}
    Check -->|Yes| Evict["minHeap.poll() evicts smallest"]
    Check -->|No| Next["Continue"]
    Evict --> Next
```
