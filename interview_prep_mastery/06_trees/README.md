# Section 6: Binary Trees & BST Mastery Guide

Trees are hierarchical, non-linear data structures. Binary Trees have at most 2 children per node, and Binary Search Trees (BST) maintain the invariant that for every node:
$$\text{All values in Left Subtree} < \text{Node Value} < \text{All values in Right Subtree}$$

---

## Tree Traversal Complexities & Cheat Sheet

| Traversal Type | Order | Primary Technique | Time / Space |
| :--- | :--- | :--- | :--- |
| **In-Order** | Left $\to$ Root $\to$ Right | Recursive / Stack (Iterative) / Iterator | $O(n)$ / $O(h)$ |
| **Pre-Order** | Root $\to$ Left $\to$ Right | Recursive / Stack / Serialization | $O(n)$ / $O(h)$ |
| **Post-Order** | Left $\to$ Right $\to$ Root | Bottom-up evaluation / Tree deletion / Zero sum | $O(n)$ / $O(h)$ |
| **Level-Order (BFS)**| Level by level (Top $\to$ Bottom) | Queue (FIFO) | $O(n)$ / $O(w)$ |
| **Boundary (Perimeter)**| Left boundary + Leaves + Right boundary | Directional DFS | $O(n)$ / $O(h)$ |
| **Morris Traversal** | Threaded Binary Tree | In-order pointer threading | $O(n)$ / $O(1)$ auxiliary! |

---

## Complete Problem Catalog in Java

1. **Binary Tree Implementation**: Core node representation with left/right/next pointers.
2. **Check if Two Binary Trees are Identical**: Structural and value equality via recursive DFS.
3. **Write an In-Order Iterator**: State-machine Iterator with $O(h)$ memory and $O(1)$ amortized `next()`.
4. **Iterative In-order Traversal**: Explicit stack traversal without recursion.
5. **In-order Successor in BST**: $O(h)$ search without parent pointers.
6. **In-order Successor with Parent Pointers**: Deepest leftmost child or first ancestor where current is in left subtree.
7. **Level Order Traversal**: BFS queue partitioning by level size.
8. **Validate Binary Search Tree**: Range boundary recursion $(min, max)$ avoiding integer bounds traps.
9. **Convert Binary Tree to Doubly Linked List**: In-order linking in $O(1)$ extra space.
10. **Print Tree Perimeter (Boundary Traversal)**: Root + Left Boundary + Leaf Nodes + Right Boundary (bottom-up).
11. **Connect Same Level Siblings**: `next` pointer level-by-level linking using BFS queue.
12. **Connect All Siblings**: Linking all tree nodes in sequential level-order traversal.
13. **Serialize & Deserialize Binary Tree**: Pre-order traversal with `#` null markers and queue reconstruction.
14. **Nth Highest Number in BST**: Reverse in-order traversal (Right $\to$ Root $\to$ Left).
15. **Mirror Binary Tree Nodes**: Swapping left and right child pointers at every level.
16. **Delete Zero Sum Sub-Trees**: Post-order subtree evaluation and detachment.
17. **Convert N-ary Tree to Binary Tree**: Left-Child Right-Sibling representation and inverse conversion.

---

## 🧠 Visual Mental Model

```mermaid
flowchart TD
    Root["Root Node"] --> Left["Left Subtree"]
    Root --> Right["Right Subtree"]
    Left --> DFS["DFS: Pre/In/Post-Order (Recursion Stack)"]
    Right --> BFS["BFS: Level-Order Queue"]
```

---

## Problem-by-Problem Deep Dive

### 1. Check if Two Binary Trees are Identical (`isIdentical`)
- **Approach**: Recursively compare both trees in lockstep using DFS. Two trees are identical if both roots are `null`, or both are non-null with equal values and identical left and right subtrees.
- **Step-by-Step**:
  1. If `root1 == null && root2 == null`, return `true`.
  2. If only one of `root1` or `root2` is `null`, return `false`.
  3. Return `(root1.val == root2.val) && isIdentical(root1.left, root2.left) && isIdentical(root1.right, root2.right)`.
- **Time & Space Complexity**: Time $O(\min(n_1, n_2))$ ($O(n)$ worst case), Space $O(\min(h_1, h_2))$ recursion stack ($O(h)$ worst case).

```mermaid
flowchart TD
    Start["Compare root1 and root2"] --> BothNull{"Both null?"}
    BothNull -->|Yes| True["Return true"]
    BothNull -->|No| OneNull{"Either null or vals differ?"}
    OneNull -->|Yes| False["Return false"]
    OneNull -->|No| Recurse["Recurse on (left1, left2) AND (right1, right2)"]
```

---

### 2. In-Order Iterator for a Binary Tree (`BSTIterator`)
- **Approach**: Flatten recursive in-order traversal into a lazy state machine using an explicit stack holding at most $O(h)$ left-spine nodes.
- **Step-by-Step**:
  1. Constructor pushes the entire left spine from `root` onto `stack`.
  2. `hasNext()` returns `!stack.isEmpty()`.
  3. `next()` pops the top node, pushes the left spine of `curr.right` onto `stack`, and returns `curr.val`.
- **Time & Space Complexity**: Time $O(1)$ amortized per `next()` and $O(1)$ for `hasNext()`; Space $O(h)$ where $h$ is tree height.

```mermaid
sequenceDiagram
    participant Caller
    participant Iterator as BSTIterator
    participant Stack
    Caller->>Iterator: new BSTIterator(root)
    Iterator->>Stack: pushAllLeft(root)
    Caller->>Iterator: next()
    Iterator->>Stack: pop() -> curr
    Iterator->>Stack: pushAllLeft(curr.right)
    Iterator-->>Caller: return curr.val
```

---

### 3. Iterative In-Order Traversal (`inorderTraversalIterative`)
- **Approach**: Simulate the call stack explicitly with a `Stack<TreeNode>` and a `curr` pointer to visit nodes in Left $\to$ Root $\to$ Right order without recursion.
- **Step-by-Step**:
  1. Loop while `curr != null || !stack.isEmpty()`.
  2. Inner loop pushes `curr` and advances `curr = curr.left` until `null`.
  3. Pop `curr`, append `curr.val` to `result`, and set `curr = curr.right`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ for the stack.

```mermaid
flowchart LR
    A["curr != null"] -->|"Push curr, go left"| A
    A -->|"curr == null"| B["Pop node, record val"]
    B -->|"curr = node.right"| A
```

---

### 4. In-Order Successor in BST without Parent Pointers (`inorderSuccessorBST`)
- **Approach**: Exploit the BST ordering property from `root` down to `p`. Any node greater than `p` is a candidate successor; tighten the candidate by moving left.
- **Step-by-Step**:
  1. Initialize `successor = null` and `curr = root`.
  2. If `p.val < curr.val`, record `successor = curr` and move `curr = curr.left`.
  3. Otherwise (`p.val >= curr.val`), move `curr = curr.right`.
  4. Return `successor` when `curr` becomes `null`.
- **Time & Space Complexity**: Time $O(h)$, Space $O(1)$.

```mermaid
flowchart TD
    Root["Start at root (successor = null)"] --> Compare{"p.val < curr.val?"}
    Compare -->|Yes| GoLeft["successor = curr; curr = curr.left"]
    Compare -->|No| GoRight["curr = curr.right"]
    GoLeft --> Loop{"curr != null?"}
    GoRight --> Loop
    Loop -->|Yes| Compare
    Loop -->|No| Done["Return successor"]
```

---

### 5. In-Order Successor with Parent Pointers (`inorderSuccessorWithParent`)
- **Approach**: Handle two structural cases: either the successor is the minimum node in `node.right`, or we climb `parent` pointers until `curr` is the left child of its parent.
- **Step-by-Step**:
  1. If `node.right != null`, walk `curr = node.right` then `curr = curr.left` as far as possible and return `curr`.
  2. Otherwise, walk up `curr = p; p = p.parent` while `p != null && p.right == curr`.
  3. Return `p` (which is `null` if `node` is the maximum node in the tree).
- **Time & Space Complexity**: Time $O(h)$, Space $O(1)$.

```mermaid
flowchart TD
    Node["Given node"] --> HasRight{"node.right != null?"}
    HasRight -->|Yes| MinRight["Walk left in node.right to minimum"]
    HasRight -->|No| Climb["Climb parent while p.right == curr"]
    Climb --> RetP["Return parent p"]
```

---

### 6. Level Order Traversal (`levelOrder`)
- **Approach**: Standard Breadth-First Search (BFS) using a FIFO queue, snapshotting `queue.size()` at the start of each level to group nodes by depth.
- **Step-by-Step**:
  1. If `root == null`, return empty list; otherwise enqueue `root`.
  2. While queue is non-empty, read `levelSize = queue.size()`.
  3. Poll `levelSize` nodes into `currentLevel` and enqueue their non-null left and right children.
- **Time & Space Complexity**: Time $O(n)$, Space $O(w)$ where $w$ is the maximum tree width ($O(n)$ worst case).

```mermaid
flowchart LR
    Q["FIFO Queue"] -->|"Snapshot levelSize"| Loop["Poll levelSize nodes"]
    Loop -->|"Add val"| Level["currentLevel List"]
    Loop -->|"Offer left & right"| Q
```

---

### 7. Validate Binary Search Tree (`isValidBST`)
- **Approach**: Propagate strict open-interval bounds `(min, max)` top-down using nullable `Integer` bounds to avoid integer-overflow edge cases.
- **Step-by-Step**:
  1. Call `validateBST(root, null, null)`.
  2. At each node, if `(min != null && node.val <= min)` or `(max != null && node.val >= max)`, return `false`.
  3. Recurse left with `(min, node.val)` and right with `(node.val, max)`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ recursion stack.

```mermaid
flowchart TD
    Root["Node (min, max)"] --> Check{"min < val < max?"}
    Check -->|No| Invalid["Return false"]
    Check -->|Yes| Left["Left: (min, val)"]
    Check -->|Yes| Right["Right: (val, max)"]
```

---

### 8. Convert Binary Tree to Doubly Linked List (`convertToDLL`)
- **Approach**: Perform an in-order DFS while maintaining `prevDLL` and `headDLL` pointers, rewiring `node.left` as `prev` and `prevDLL.right` as `next` in place.
- **Step-by-Step**:
  1. Reset `prevDLL = null` and `headDLL = null`.
  2. Recurse on `node.left`.
  3. If `prevDLL == null`, set `headDLL = node`; else link `node.left = prevDLL` and `prevDLL.right = node`.
  4. Advance `prevDLL = node` and recurse on `node.right`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ recursion stack ($O(1)$ auxiliary heap space).

```mermaid
flowchart LR
    L["dllHelper(left)"] --> Link["If prevDLL == null: headDLL = node; else prevDLL <-> node"]
    Link --> Advance["prevDLL = node"]
    Advance --> R["dllHelper(right)"]
```

---

### 9. Print Tree Perimeter / Boundary Traversal (`treePerimeter`)
- **Approach**: Assemble the anti-clockwise boundary in four distinct passes so no node is duplicated: root, left boundary (excluding leaves), all leaves left-to-right, and right boundary bottom-up (excluding leaves).
- **Step-by-Step**:
  1. Add `root.val`.
  2. Walk `root.left` preferring `left` over `right`, adding non-leaf nodes.
  3. DFS `root.left` then `root.right` to collect all leaf nodes.
  4. Walk `root.right` preferring `right` over `left`, buffering non-leaf nodes and appending them in reverse.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ for recursion and the right-boundary reversal buffer.

```mermaid
flowchart LR
    P1["1. Root"] --> P2["2. Left Boundary (top-down, no leaves)"]
    P2 --> P3["3. All Leaves (left-to-right)"]
    P3 --> P4["4. Right Boundary (bottom-up, no leaves)"]
```

---

### 10. Connect Same Level Siblings (`connectSameLevelSiblings`)
- **Approach**: Run level-by-level BFS and maintain a `prev` pointer that resets to `null` at the start of every level, setting `prev.next = curr`.
- **Step-by-Step**:
  1. Enqueue `root`.
  2. For each level of size `levelSize`, reset `prev = null`.
  3. Poll `curr`, set `prev.next = curr` if `prev != null`, update `prev = curr`, and enqueue children.
- **Time & Space Complexity**: Time $O(n)$, Space $O(w)$ where $w$ is max tree width.

```mermaid
flowchart LR
    L1["Level 1: 10 -> null"]
    L2["Level 2: 5 -> 15 -> null"]
    L3["Level 3: 2 -> 7 -> 20 -> null"]
```

---

### 11. Connect All Siblings (`connectAllSiblings`)
- **Approach**: Run a single continuous BFS without resetting `prev` between levels so every node's `next` pointer chains directly to the next node in level-order traversal.
- **Step-by-Step**:
  1. Enqueue `root` and initialize `prev = null` once outside the loop.
  2. While queue is non-empty, poll `curr`, link `prev.next = curr` if `prev != null`, and set `prev = curr`.
  3. Enqueue `curr.left` and `curr.right` if non-null.
- **Time & Space Complexity**: Time $O(n)$, Space $O(w)$ where $w$ is max tree width.

```mermaid
flowchart LR
    N10["10"] --> N5["5"] --> N15["15"] --> N2["2"] --> N7["7"] --> N20["20"]
```

---

### 12. Serialize & Deserialize Binary Tree (`serialize` / `deserialize`)
- **Approach**: Use pre-order DFS with `#` sentinel markers for `null` children so the tree structure is uniquely captured in a flat comma-delimited string.
- **Step-by-Step**:
  1. `serialize`: Emit `node.val + ","` or `"#,"` if `null`, then recurse left and right.
  2. `deserialize`: Split by `","` into a `Queue<String>` and poll tokens recursively in pre-order to rebuild `node`, `node.left`, and `node.right`.
- **Time & Space Complexity**: Time $O(n)$ for both operations; Space $O(n)$ for the serialized string/queue plus $O(h)$ recursion stack.

```mermaid
flowchart LR
    Tree["Binary Tree"] -->|"Pre-order DFS + '#' nulls"| Str["'10,5,2,#,#,7,#,#,15,#,20,#,#'"]
    Str -->|"Token Queue + Pre-order Rebuild"| Rebuilt["Restored Binary Tree"]
```

---

### 13. Nth Highest Number in BST (`findNthHighestInBST`)
- **Approach**: Perform reverse in-order traversal (Right $\to$ Root $\to$ Left) to visit BST nodes in strictly descending order, stopping early once `nthCount == n`.
- **Step-by-Step**:
  1. Reset `nthCount = 0` and `nthResult = -1`.
  2. Recurse on `node.right`.
  3. Increment `nthCount`; if `nthCount == n`, capture `nthResult = node.val` and return.
  4. Otherwise recurse on `node.left`.
- **Time & Space Complexity**: Time $O(h + n)$, Space $O(h)$ recursion stack.

```mermaid
flowchart TD
    R["1. Visit Right Subtree"] --> C["2. Increment nthCount"]
    C --> Hit{"nthCount == n?"}
    Hit -->|Yes| Found["Record nthResult & stop"]
    Hit -->|No| L["3. Visit Left Subtree"]
```

---

### 14. Mirror Binary Tree Nodes (`mirrorBinaryTree`)
- **Approach**: Post-order (bottom-up) DFS that recursively mirrors both subtrees and swaps each node's `left` and `right` child references.
- **Step-by-Step**:
  1. Base case: if `root == null`, return `null`.
  2. Compute `left = mirrorBinaryTree(root.left)` and `right = mirrorBinaryTree(root.right)`.
  3. Assign `root.left = right` and `root.right = left`, then return `root`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ recursion stack.

```mermaid
flowchart TD
    Before["Node: left -> L, right -> R"] --> Swap["Mirror subtrees, then swap pointers"]
    Swap --> After["Node: left -> R', right -> L'"]
```

---

### 15. Delete Zero Sum Sub-Trees (`deleteZeroSumSubtree`)
- **Approach**: Bottom-up post-order evaluation computes the sum of every subtree; whenever a child subtree sums to `0`, detach it (`node.left = null` or `node.right = null`) before returning the parent's sum.
- **Step-by-Step**:
  1. Recursively compute `leftSum` and `rightSum`.
  2. If `leftSum == 0 && node.left != null`, set `node.left = null`.
  3. If `rightSum == 0 && node.right != null`, set `node.right = null`.
  4. Return `node.val + remaining child sums`; at root, return `null` if total sum is `0`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ recursion stack.

```mermaid
flowchart TD
    Sub["Subtree Sum == 0?"] -->|Yes| Prune["Detach child pointer (set to null)"]
    Sub -->|No| Keep["Keep child and add sum to parent"]
```

---

### 16. Convert N-ary Tree to Binary Tree (`convertNaryToBinary`)
- **Approach**: Classic Left-Child Right-Sibling (LCRS) encoding: each N-ary node's first child becomes its binary `left` child, and all remaining siblings chain along binary `right` pointers.
- **Step-by-Step**:
  1. Create `bNode = new TreeNode(root.val)`.
  2. If `root.children` is non-empty, set `bNode.left = convertNaryToBinary(root.children.get(0))`.
  3. Chain `curr.right = convertNaryToBinary(root.children.get(i))` for `i = 1 .. children.size() - 1`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(h)$ recursion stack where $h$ is the N-ary tree height.

```mermaid
flowchart TD
    N1["Binary Node (1)"] -->|left| N2["First Child (2)"]
    N2 -->|right| N3["Sibling (3)"]
    N3 -->|right| N4["Sibling (4)"]
```
