# Section 3: Linked Lists Mastery & Pattern Guide

Linked lists are linear data structures where elements are non-contiguous in memory and nodes are linked via pointers (`next`, and optionally `prev`).

---

## Linked Lists vs Arrays Comparison

| Property | Array | Singly Linked List | Doubly Linked List |
| :--- | :--- | :--- | :--- |
| **Random Access** | $O(1)$ by index | $O(n)$ traversal | $O(n)$ traversal |
| **Insertion / Deletion at Head** | $O(n)$ (elements must shift) | $O(1)$ | $O(1)$ |
| **Insertion / Deletion at Tail** | $O(1)$ amortized (ArrayList) | $O(1)$ with tail pointer | $O(1)$ with tail pointer |
| **Insertion / Deletion in Middle**| $O(n)$ shift | $O(1)$ given reference to node | $O(1)$ given reference to node |
| **Memory Overhead** | Low (contiguous memory) | Medium (1 pointer per node) | High (2 pointers per node) |
| **Cache Locality** | Excellent (CPU prefetching) | Poor (scattered heap memory) | Poor (scattered heap memory) |

---

## Core Linked List Algorithmic Patterns

1. **Dummy Head Technique (Sentinel Node)**: Eliminates edge cases when inserting or deleting the head node.
2. **Fast & Slow Pointers (Floyd's Tortoise & Hare)**:
   - Cycle detection ($O(n)$ time, $O(1)$ space)
   - Finding middle node ($2\times$ speed vs $1\times$ speed)
   - Finding cycle start node
3. **In-Place Pointer Reversal**:
   - Iterative 3-pointer (`prev`, `curr`, `next`) reversal
   - Sub-list reversal between indices $L$ and $R$
   - K-group reversal
4. **Two Pointers with Fixed Offset (Nth Node from End)**:
   - Fast pointer advances $N$ steps ahead, then both move in lockstep.
5. **Priority Queue / Min-Heap for Multi-List Merging**:
   - Merge $K$ sorted lists in $O(N \log K)$ time where $N$ is total nodes.

---

## Complete Problem Catalog

### Singly Linked List Core & Challenges 1–10
- Singly Linked List Node and Core Operations
- Challenge 1: Insert at Head & Insert at End
- Challenge 2: Search in Singly Linked List
- Challenge 3: Delete by Value
- Challenge 4: Find Length (Iterative & Recursive)
- Challenge 5: Reverse a Linked List (In-Place)
- Challenge 6: Detect Loop (Floyd's Cycle Finding)
- Challenge 7: Find Middle Node of Linked List
- Challenge 8: Remove Duplicates (Hash Set & In-Place)
- Challenge 9: Union and Intersection of Two Linked Lists
- Challenge 10: Return Nth Node from End

### Doubly Linked List & Challenge 11
- Doubly Linked List (Head & Tail pointers)
- Challenge 11: Palindrome Verification in Doubly Linked List ($O(n)$ time, $O(1)$ space)

### Advanced Linked List Patterns
- Intersection Point of Two Linked Lists (Two-pointer length alignment)
- Rotate a Linked List by $K$ places
- Reverse Alternative $K$ Nodes in a Singly Linked List
- Add Two Integers Represented by Linked Lists (Handling carry)
- Reverse a Sub-list between positions $L$ and $R$
- Reverse every $K$-element Sub-list
- Merge $K$ Sorted Lists (Min-Heap)
- $K$-th Smallest Number in $M$ Sorted Lists

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Head["Dummy -> Head -> Node1 -> Node2 -> Tail"] --> FastSlow["Fast & Slow Pointers (Cycle / Middle)"]
    FastSlow --> Rev["3-Pointer In-Place Reverse (prev, curr, next)"]
    Rev --> LRU["HashMap + Doubly Linked List (O(1) LRU)"]
```

---

## Problem-by-Problem Deep Dive

### Singly Linked List Core & Challenges 1–10

#### Challenge 1: Insert at Head & Insert at End (`insertAtHead`, `insertAtEnd`)
- **Approach**: `insertAtHead` prepends a node in $O(1)$ by pointing `newNode.next` to `head`; `insertAtEnd` walks to the tail (`curr.next == null`) and appends `newNode`.
- **Step-by-Step**:
  1. For `insertAtHead`: set `newNode.next = head`, then `head = newNode`.
  2. For `insertAtEnd`: if `head == null`, set `head = newNode`; else walk `curr` until `curr.next == null` and set `curr.next = newNode`.
- **Time & Space Complexity**: `insertAtHead` is Time $O(1)$, Space $O(1)$; `insertAtEnd` is Time $O(n)$ (or $O(1)$ with tail pointer), Space $O(1)$.

```mermaid
flowchart LR
    IH1["insertAtHead: newNode.next = head"] --> IH2["head = newNode"]
    IE1["insertAtEnd: walk to curr.next == null"] --> IE2["curr.next = newNode"]
```

---

#### Challenge 2: Search in Singly Linked List (`searchNode`)
- **Approach**: Sequential linear traversal from `head` comparing `curr.data == value`.
- **Step-by-Step**:
  1. Start with `curr = head`.
  2. While `curr != null`, return `true` if `curr.data == value`; otherwise advance `curr = curr.next`.
  3. Return `false` if the end is reached.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    SN1["curr = head"] --> SN2{"curr.data == value?"}
    SN2 -- "Yes" --> SN3["Return true"]
    SN2 -- "No" --> SN4["curr = curr.next"]
```

---

#### Challenge 3: Delete by Value (`deleteByValue`)
- **Approach**: Track `prev` and `curr` pointers to unlink the first node matching `value`, handling the `head` match as a special case.
- **Step-by-Step**:
  1. If `head == null`, return `false`. If `head.data == value`, set `head = head.next` and return `true`.
  2. Walk `prev = head`, `curr = head.next` until `curr.data == value`.
  3. Bypass `curr` via `prev.next = curr.next` and return `true`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    DV1["prev -> curr -> next"] --> DV2{"curr.data == value?"}
    DV2 -- "Yes" --> DV3["prev.next = curr.next"]
    DV2 -- "No" --> DV4["prev = curr, curr = curr.next"]
```

---

#### Challenge 4: Find Length (`length`)
- **Approach**: Iterative pointer traversal incrementing a counter until `curr == null`.
- **Step-by-Step**:
  1. Initialize `count = 0`, `curr = head`.
  2. Increment `count` and advance `curr = curr.next` while `curr != null`.
  3. Return `count`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    LN1["count = 0, curr = head"] --> LN2["While curr != null: count++, curr = curr.next"]
    LN2 --> LN3["Return count"]
```

---

#### Challenge 5: Reverse a Linked List In-Place (`reverse`)
- **Approach**: 3-pointer iterative reversal (`prev`, `curr`, `nextNode`) flipping `next` pointers one node at a time.
- **Step-by-Step**:
  1. Initialize `prev = null`, `curr = head`.
  2. Save `nextNode = curr.next`, set `curr.next = prev`, advance `prev = curr` and `curr = nextNode`.
  3. Set `head = prev` when `curr == null`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    RV1["Save nextNode = curr.next"] --> RV2["Flip curr.next = prev"]
    RV2 --> RV3["Advance prev = curr, curr = nextNode"]
    RV3 --> RV4["head = prev"]
```

---

#### Challenge 6: Detect Loop (`detectLoop`)
- **Approach**: Floyd's Tortoise and Hare algorithm where `slow` advances 1 step and `fast` advances 2 steps.
- **Step-by-Step**:
  1. Start `slow = head`, `fast = head`.
  2. While `fast != null && fast.next != null`, move `slow = slow.next` and `fast = fast.next.next`.
  3. If `slow == fast`, a cycle exists (return `true`); if `fast` hits `null`, return `false`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart TD
    DL1["slow = head, fast = head"] --> DL2["slow += 1, fast += 2"]
    DL2 --> DL3{"slow == fast?"}
    DL3 -- "Yes" --> DL4["Cycle detected (true)"]
    DL3 -- "No (fast == null)" --> DL5["No cycle (false)"]
```

---

#### Challenge 7: Find Middle Node (`findMiddle`)
- **Approach**: Fast and slow pointers where `fast` moves twice as fast as `slow`, placing `slow` at the middle when `fast` finishes.
- **Step-by-Step**:
  1. Return `null` if `head == null`.
  2. Move `slow = slow.next` and `fast = fast.next.next` while `fast != null && fast.next != null`.
  3. Return `slow`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    FM1["slow = head, fast = head"] --> FM2["Loop while fast != null and fast.next != null"]
    FM2 --> FM3["slow at middle when fast reaches end"]
```

---

#### Challenge 8: Remove Duplicates (`removeDuplicates`)
- **Approach**: Traverse with a `HashSet` of seen values and unlink any node whose value is already present.
- **Step-by-Step**:
  1. Initialize `seen = new HashSet<>()`, `curr = head`, `prev = null`.
  2. If `seen.contains(curr.data)`, bypass `curr` via `prev.next = curr.next`.
  3. Otherwise add `curr.data` to `seen` and update `prev = curr`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart TD
    RD1["Visit curr"] --> RD2{"seen.contains(curr.data)?"}
    RD2 -- "Yes" --> RD3["prev.next = curr.next"]
    RD2 -- "No" --> RD4["seen.add(curr.data), prev = curr"]
```

---

#### Challenge 9: Union and Intersection of Two Linked Lists (`union`, `intersection`)
- **Approach**: Use `HashSet` / `LinkedHashSet` to deduplicate elements across both lists for `union` and filter common elements for `intersection`.
- **Step-by-Step**:
  1. For `union`: insert all values from `list1` and `list2` into a `LinkedHashSet`, then build the result list.
  2. For `intersection`: store `list1` values in a `HashSet`, scan `list2` to collect matches in a `LinkedHashSet`, then build the result list.
- **Time & Space Complexity**: Time $O(n + m)$, Space $O(n + m)$.

```mermaid
flowchart LR
    UI1["Union: Set(list1) + Set(list2)"] --> UI2["Emit unique values"]
    UI3["Intersection: Set(list1)"] --> UI4["Filter list2 values in Set(list1)"]
```

---

#### Challenge 10: Return Nth Node from End (`getNthFromEnd`)
- **Approach**: Two pointers separated by an exact gap of `n` nodes moving in lockstep.
- **Step-by-Step**:
  1. Advance `fast` `n` steps from `head` (return `null` if `fast` becomes `null` early).
  2. Start `slow = head` and advance both `slow` and `fast` 1 step at a time.
  3. When `fast == null`, `slow` is at the `n`-th node from the end.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    NE1["Advance fast n steps"] --> NE2["Move slow and fast together"]
    NE2 --> NE3["fast == null -> slow is Nth from end"]
```

---

### Doubly Linked List & Challenge 11

#### Doubly Linked List Core Operations (`insertAtHead`, `insertAtTail`, `deleteByValue`)
- **Approach**: Maintain `head`, `tail`, and bidirectional `prev`/`next` links so head/tail insertions run in $O(1)$ and arbitrary node deletion updates both neighbors.
- **Step-by-Step**:
  1. `insertAtHead` / `insertAtTail`: link `newNode` before `head` or after `tail` (initializing both when empty) and increment `size`.
  2. `deleteByValue`: locate `curr`, then relink `head`, `tail`, or `curr.prev.next` and `curr.next.prev` and decrement `size`.
- **Time & Space Complexity**: `insertAtHead` / `insertAtTail` Time $O(1)$, `deleteByValue` Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    DL1["Head <-> NodeA <-> NodeB <-> Tail"] --> DL2["Insert Head/Tail: O(1) via head/tail"]
    DL1 --> DL3["Delete: relink curr.prev and curr.next"]
```

---

#### Challenge 11: Palindrome Verification in Doubly Linked List (`isPalindrome`)
- **Approach**: Opposite-end two-pointer traversal leveraging `head` and `tail` pointers without extra space.
- **Step-by-Step**:
  1. Start `left = head` and `right = tail`.
  2. While `left != right && left.prev != right`, return `false` if `left.data != right.data`.
  3. Advance `left = left.next` and `right = right.prev`; return `true` if all pairs match.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    DP1["left = head -> and right = tail <-"] --> DP2{"left.data == right.data?"}
    DP2 -- "Yes" --> DP3["Move inward until meet/cross"]
    DP2 -- "No" --> DP4["Return false"]
```

---

### Advanced Linked List Patterns

#### 1. Intersection Point of Two Linked Lists (`getIntersectionNode`)
- **Approach**: Two-pointer length alignment where each pointer switches to the other list's head upon reaching `null`.
- **Step-by-Step**:
  1. Initialize `pA = headA`, `pB = headB`.
  2. While `pA != pB`, advance `pA = (pA == null) ? headB : pA.next` and `pB = (pB == null) ? headA : pB.next`.
  3. Both pointers traverse `L1 + L2` steps and meet at the intersection node (or `null`).
- **Time & Space Complexity**: Time $O(m + n)$, Space $O(1)$.

```mermaid
flowchart LR
    IP1["pA traverses A then B"] --> IP3["Meet at intersection or null"]
    IP2["pB traverses B then A"] --> IP3
```

---

#### 2. Rotate a Linked List by K Places (`rotateRight`)
- **Approach**: Compute `length`, form a temporary ring (`tail.next = head`), walk `length - (k % length)` steps to `newTail`, and break the ring.
- **Step-by-Step**:
  1. Find `length` and `tail`; normalize `k = k % length` (return `head` if `k == 0`).
  2. Set `tail.next = head` to make the list circular.
  3. Advance `newTail` `length - k` steps, set `newHead = newTail.next`, and set `newTail.next = null`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    RL1["Find length & tail"] --> RL2["Connect tail.next = head"]
    RL2 --> RL3["Walk (length - k) to newTail"]
    RL3 --> RL4["newHead = newTail.next, break ring"]
```

---

#### 3. Reverse Alternative K Nodes (`reverseAlternateKNodes`)
- **Approach**: Reverse the first `k` nodes, connect the reversed tail to the next segment, skip `k` nodes, and recurse on the remainder.
- **Step-by-Step**:
  1. Reverse `k` nodes using 3-pointer reversal (`prev` becomes new head of block).
  2. Link `head.next = curr` (connecting tail of reversed block to remaining list).
  3. Skip `k - 1` nodes via `curr = curr.next`, then set `curr.next = reverseAlternateKNodes(curr.next, k)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n / k)$ recursion stack.

```mermaid
flowchart LR
    AK1["Reverse k nodes"] --> AK2["Link reversed tail to next"]
    AK2 --> AK3["Skip k nodes"]
    AK3 --> AK4["Recurse on remainder"]
```

---

#### 4. Add Two Integers Represented by Linked Lists (`addTwoNumbers`)
- **Approach**: Digit-by-digit elementary addition with `carry` over reverse-ordered lists using a dummy head.
- **Step-by-Step**:
  1. Initialize `dummy`, `curr = dummy`, `carry = 0`.
  2. While `l1 != null || l2 != null || carry != 0`, sum available node values and `carry`.
  3. Append `new ListNode(sum % 10)` and update `carry = sum / 10`.
- **Time & Space Complexity**: Time $O(\max(N, M))$, Space $O(\max(N, M))$.

```mermaid
flowchart LR
    AT1["sum = carry + l1.val + l2.val"] --> AT2["Append digit (sum % 10)"]
    AT2 --> AT3["carry = sum / 10, advance lists"]
```

---

#### 5. Reverse a Sub-list Between L and R (`reverseBetween`)
- **Approach**: Dummy head + front-insertion reversal extracting `curr.next` and placing it right after `prev` for `right - left` iterations.
- **Step-by-Step**:
  1. Attach `dummy.next = head` and advance `prev` `left - 1` steps.
  2. Set `curr = prev.next`.
  3. Repeat `right - left` times: `next = curr.next; curr.next = next.next; next.next = prev.next; prev.next = next`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart LR
    RB1["Advance prev to (left - 1)"] --> RB2["Extract next = curr.next"]
    RB2 --> RB3["Insert next right after prev"]
```

---

#### 6. Reverse Every K-element Sub-list (`reverseKGroup`)
- **Approach**: Dummy head + lookahead check for `k` nodes; reverse each full group of `k` nodes in-place and relink group boundaries.
- **Step-by-Step**:
  1. Call `getKthNode(groupPrev, k)`; break if `null` (fewer than `k` nodes left).
  2. Reverse `[groupPrev.next, kth]` with `prev` initialized to `groupNext`.
  3. Update `groupPrev.next = kth` and advance `groupPrev` to the group's new tail.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart TD
    KG1["Check kth = getKthNode(groupPrev, k)"] --> KG2{"kth == null?"}
    KG2 -- "Yes" --> KG3["Stop (keep remainder as-is)"]
    KG2 -- "No" --> KG4["Reverse k nodes & relink groupPrev"]
```

---

#### 7. Merge K Sorted Lists (`mergeKLists`)
- **Approach**: $K$-way merge using a Min-Heap (`PriorityQueue`) seeded with the head of each non-empty list.
- **Step-by-Step**:
  1. Push the head of every non-null list into `minHeap`.
  2. Pop `smallest`, append to `curr.next`, and push `smallest.next` if non-null.
  3. Repeat until `minHeap` is empty and return `dummy.next`.
- **Time & Space Complexity**: Time $O(N \log K)$, Space $O(K)$.

```mermaid
flowchart LR
    MK1["Seed Min-Heap with K list heads"] --> MK2["Poll smallest node"]
    MK2 --> MK3["Append to output, offer smallest.next"]
```

---

#### 8. K-th Smallest Number in M Sorted Lists (`findKthSmallestInMSortedLists`)
- **Approach**: Min-Heap storing `(val, listIndex, elementIndex)` tuples across `M` sorted lists, popping `k` times.
- **Step-by-Step**:
  1. Push index `0` of each non-empty list into `minHeap`.
  2. Pop the smallest `NodeElement` and increment `count`; return `curr.val` when `count == k`.
  3. If `curr.elementIndex + 1` is within bounds, push the next element from `curr.listIndex`.
- **Time & Space Complexity**: Time $O(K \log M)$, Space $O(M)$.

```mermaid
flowchart LR
    KM1["Seed Min-Heap with first element of M lists"] --> KM2["Pop smallest, count++"]
    KM2 --> KM3{"count == k?"}
    KM3 -- "Yes" --> KM4["Return curr.val"]
    KM3 -- "No" --> KM5["Push next element from same list"]
```
