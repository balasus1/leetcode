# Section 5: Stacks & Queues Mastery & Pattern Guide

Stacks (LIFO: Last-In-First-Out) and Queues (FIFO: First-In-First-Out) are fundamental abstract data types used extensively in parsing, graph traversals (DFS/BFS), monotonic sequences, buffering, and scheduling.

---

## Core Comparison: Stack vs Queue

| Feature | Stack (LIFO) | Queue (FIFO) |
| :--- | :--- | :--- |
| **Primary Operations** | `push(x)`, `pop()`, `peek()` | `offer(x)`, `poll()`, `peek()` |
| **Time Complexity** | $O(1)$ for all core operations | $O(1)$ for all core operations |
| **Implementation** | Resizable Array or Singly Linked List (Head) | Circular Array or Doubly Linked List / Tail pointer |
| **Primary Use Cases** | Function call stack, undo/redo, expression evaluation, DFS, monotonic stack | Task scheduling, breadth-first search (BFS), streaming buffers |

---

## Key Algorithmic Patterns & Cheat Sheet

1. **Monotonic Stack**:
   - Maintains elements in strictly increasing or decreasing order.
   - Finds the **Next Greater Element**, **Previous Greater Element**, **Largest Rectangle in Histogram** in $O(n)$ time.
2. **Min Stack / Max Stack in $O(1)$**:
   - **Approach 1 (Two Stacks)**: Main stack + auxiliary min stack.
   - **Approach 2 (Value Encoding)**: Store $2 \times val - minVal$ when a new minimum is encountered to achieve $O(1)$ extra space!
3. **Queue-Based BFS Generation**:
   - Generates binary representations, level orders, permutations in $O(n)$ time.
4. **Elimination / Reduction using Stack**:
   - **Celebrity Problem**: In $O(n)$ time, pop 2 candidates, test relation, discard one.
5. **Two Stacks in One Array**:
   - Grow Stack 1 from left ($0 \to \text{right}$) and Stack 2 from right ($N-1 \to \text{left}$) to optimize space utilization.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    Mono["Monotonic Stack (Next Greater / Histogram)"]
    Q["ArrayDeque FIFO (BFS Level Order)"]
    MinMax["MinStack / Sliding Window Monotonic Deque"]
```

---

## Problem-by-Problem Deep Dive

### Part 1: StackQueueImplementations (6 Implementations)

#### 1. Array-Based Stack (`ArrayStack`)
- **Approach**: Fixed-capacity LIFO stack backed by an `int[]` array with a `top` pointer initialized to `-1`.
- **Step-by-Step**:
  1. `push(val)`: Throw on `top == capacity - 1`; otherwise store `arr[++top] = val`.
  2. `pop()`: Throw if empty; otherwise return `arr[top--]`.
  3. `peek()`: Return `arr[top]` without modifying `top`.
- **Time & Space Complexity**: Time $O(1)$ per operation, Space $O(\text{capacity})$.

```mermaid
flowchart LR
    Push["push(val)"] --> Inc["top++ & arr[top] = val"]
    Pop["pop()"] --> Dec["return arr[top--]"]
```

#### 2. Circular Array-Based Queue (`ArrayQueue`)
- **Approach**: Fixed-capacity FIFO queue using modular arithmetic on `front` and `rear` indices plus an explicit `count` tracker.
- **Step-by-Step**:
  1. `offer(val)`: Check `count == capacity`, advance `rear = (rear + 1) % capacity`, write `arr[rear] = val`, increment `count`.
  2. `poll()`: Check empty, read `arr[front]`, advance `front = (front + 1) % capacity`, decrement `count`.
  3. `peek()`: Return `arr[front]`.
- **Time & Space Complexity**: Time $O(1)$ per operation, Space $O(\text{capacity})$.

```mermaid
flowchart LR
    Offer["offer(val)"] --> Rear["rear = (rear + 1) % cap, count++"]
    Poll["poll()"] --> Front["read arr[front], front = (front + 1) % cap, count--"]
```

#### 3. Queue Using Two Stacks (`QueueUsingStacks`)
- **Approach**: Lazy transfer between `inStack` (for enqueues) and `outStack` (for dequeues/peeks) so each element moves at most once from `inStack` to `outStack`.
- **Step-by-Step**:
  1. `offer(x)`: Always push `x` onto `inStack`.
  2. `shiftStacks()`: If `outStack` is empty, pop all elements from `inStack` and push onto `outStack` (reversing order to FIFO).
  3. `poll()` / `peek()`: Call `shiftStacks()`, then pop/peek `outStack`.
- **Time & Space Complexity**: Time $O(1)$ `offer`, Amortized $O(1)$ `poll`/`peek`; Space $O(n)$.

```mermaid
flowchart LR
    In["offer(x) -> inStack.push(x)"] --> Empty{"outStack empty on poll/peek?"}
    Empty -->|Yes| Shift["Pop all inStack -> push to outStack"]
    Empty -->|No| Out["outStack.pop() / peek()"]
    Shift --> Out
```

#### 4. Stack Using Queues (`StackUsingQueues`)
- **Approach**: Push-heavy single-queue design that rotates all existing elements behind each newly enqueued element.
- **Step-by-Step**:
  1. `push(x)`: Enqueue `x`, then poll and re-offer `size - 1` times so `x` moves to the front.
  2. `pop()` / `peek()`: Directly poll/peek from the front of the queue.
- **Time & Space Complexity**: Time $O(n)$ `push`, $O(1)$ `pop`/`peek`; Space $O(n)$.

```mermaid
flowchart LR
    Push["queue.offer(x)"] --> Rot["Rotate (size - 1) elements front -> rear"]
    Rot --> Front["Newest x is now at queue front for O(1) pop/peek"]
```

#### 5. Challenge 2: Two Stacks in One Array (`TwoStacks`)
- **Approach**: Grow Stack 1 from `0` rightward (`top1`) and Stack 2 from `capacity - 1` leftward (`top2`), colliding only when `top1 + 1 == top2`.
- **Step-by-Step**:
  1. `push1(val)` / `push2(val)`: Check `top1 < top2 - 1`, then write `arr[++top1]` or `arr[--top2]`.
  2. `pop1()` / `pop2()`: Check bounds (`top1 >= 0` or `top2 < capacity`) and return `arr[top1--]` or `arr[top2++]`.
- **Time & Space Complexity**: Time $O(1)$ per operation, Space $O(\text{capacity})$.

```mermaid
flowchart LR
    S1["Stack 1: index 0 -> right (top1++)"] --> Free{"top1 < top2 - 1?"}
    S2["Stack 2: index cap-1 -> left (top2--)"] --> Free
    Free -->|No| Full["Overflow"]
```

#### 6. Challenge 10: MinStack in $O(1)$ Time & $O(1)$ Extra Space (`MinStack`)
- **Approach**: Value encoding using `long` arithmetic. When pushing `val < min`, push `2L * val - min` as a sentinel and update `min = val`.
- **Step-by-Step**:
  1. `push(val)`: If empty, push `val` and set `min = val`. If `val < min`, push `2L * val - min` and set `min = val`. Else push `val`.
  2. `pop()`: Pop `top`; if `top < min`, restore previous minimum via `min = 2 * min - top`.
  3. `top()`: If `stack.peek() < min`, return `min`; otherwise return `stack.peek()`.
  4. `getMin()`: Return `min`.
- **Time & Space Complexity**: Time $O(1)$ all operations, Space $O(n)$ stack storage with $O(1)$ auxiliary space.

```mermaid
flowchart TD
    Push{"val < min?"} -->|Yes| Enc["Push (2*val - min), min = val"]
    Push -->|No| Norm["Push val"]
    Pop{"popped top < min?"} -->|Yes| Rest["Restore min = 2*min - top"]
```

---

### Part 2: StackQueueChallenges (7 Challenges)

#### 1. Challenge 1: Generate Binary Numbers from 1 to n (`findBin`)
- **Approach**: BFS level-order generation using a `Queue<String>` seeded with `"1"`.
- **Step-by-Step**:
  1. Enqueue `"1"`.
  2. Repeat `n` times: poll `curr`, store `result[i] = curr`, and enqueue `curr + "0"` and `curr + "1"`.
  3. Return `result`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart TD
    One["'1'"] --> Ten["'10'"]
    One --> Eleven["'11'"]
    Ten --> Hundred["'100'"]
    Ten --> HundredOne["'101'"]
```

#### 2. Challenge 3: Reversing First k Elements of a Queue (`reverseK`)
- **Approach**: Use an auxiliary `Stack` to reverse the first `k` elements, enqueue them back, then rotate the remaining `size - k` elements to the tail.
- **Step-by-Step**:
  1. Poll first `k` elements from `queue` and push onto `stack`.
  2. Pop all `k` elements from `stack` and `offer` them to `queue`.
  3. Poll and re-offer the remaining `queue.size() - k` elements.
- **Time & Space Complexity**: Time $O(n)$, Space $O(k)$.

```mermaid
flowchart LR
    Front["First k elements"] --> Stack["Push to Stack -> Pop to Queue rear"]
    Stack --> Rem["Rotate remaining (n - k) elements front -> rear"]
```

#### 3. Challenge 5: Sort Values in a Stack (`sortStack`)
- **Approach**: Insertion sort using an auxiliary `tempStack` kept sorted with the largest element on top, then transfer back so the smallest is on top of `stack`.
- **Step-by-Step**:
  1. Pop `current` from `stack`.
  2. While `!tempStack.isEmpty() && tempStack.peek() > current`, move elements from `tempStack` back to `stack`.
  3. Push `current` onto `tempStack`; repeat until `stack` is empty.
  4. Transfer all elements from `tempStack` back to `stack`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(n)$.

```mermaid
flowchart TD
    Pop["Pop current from stack"] --> Shift{"tempStack.peek() > current?"}
    Shift -->|Yes| Back["stack.push(tempStack.pop())"]
    Back --> Shift
    Shift -->|No| Push["tempStack.push(current)"]
```

#### 4. Challenge 6: Evaluate Postfix Expressions (`evaluatePostfix`)
- **Approach**: Single left-to-right pass over whitespace-delimited tokens using an operand `Stack<Integer>`.
- **Step-by-Step**:
  1. Split `expression` by `\s+`.
  2. For each token: if number, push onto `stack`; if operator, pop `val2` then `val1`, compute `val1 op val2`, and push result.
  3. Return `stack.pop()`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Tok{"Token type"} -->|Operand| Push["stack.push(int)"]
    Tok -->|Operator| Calc["Pop val2, val1 -> push(val1 op val2)"]
```

#### 5. Challenge 7: Next Greater Element (`nextGreaterElement`)
- **Approach**: Traverse `arr` right-to-left while maintaining a monotonic decreasing `Stack` of candidate greater values.
- **Step-by-Step**:
  1. Loop `i` from `n - 1` down to `0`.
  2. Pop from `stack` while `!stack.isEmpty() && stack.peek() <= arr[i]`.
  3. Set `result[i] = stack.isEmpty() ? -1 : stack.peek()`, then push `arr[i]`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Idx["Traverse i = n-1..0"] --> Pop["Pop while stack.peek() <= arr[i]"]
    Pop --> Ans["result[i] = stack empty ? -1 : stack.peek()"]
    Ans --> Push["stack.push(arr[i])"]
```

#### 6. Challenge 8: Celebrity Problem (`findCelebrity`)
- **Approach**: Two-phase stack elimination + verification. Any comparison `party[a][b]` eliminates either `a` (if `1`) or `b` (if `0`), leaving one candidate to verify.
- **Step-by-Step**:
  1. Push all `0..numPeople-1` onto `stack`.
  2. While `stack.size() > 1`, pop `a, b`: if `party[a][b] == 1` push `b`, else push `a`.
  3. Verify the remaining `candidate` knows nobody (`party[candidate][i] == 0`) and everybody knows them (`party[i][candidate] == 1`).
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart TD
    Pair["Pop a, b"] --> Knows{"party[a][b] == 1?"}
    Knows -->|Yes| KeepB["Discard a, push b"]
    Knows -->|No| KeepA["Discard b, push a"]
    KeepB --> Verify["Verify last candidate row == 0 & col == 1"]
    KeepA --> Verify
```

#### 7. Challenge 9: Check for Balanced Parentheses (`isBalanced`)
- **Approach**: Push opening brackets `(`, `{`, `[` onto a `Stack<Character>`; on each closing bracket, verify the stack is non-empty and the top matches.
- **Step-by-Step**:
  1. Iterate over each character `c` in `exp`.
  2. Push openers; on closers, return `false` if stack is empty or `stack.pop()` does not match `c`.
  3. Return `stack.isEmpty()` at the end.
- **Time & Space Complexity**: Time $O(n)$, Space $O(n)$.

```mermaid
flowchart LR
    Char{"Character c"} -->|"Open '(', '{', '['"| Push["stack.push(c)"]
    Char -->|"Close ')', '}', ']'"| Match{"Matches stack.pop()?"}
    Match -->|No| False["Return false"]
    Match -->|Yes| Cont["Continue until stack.isEmpty()"]
```
